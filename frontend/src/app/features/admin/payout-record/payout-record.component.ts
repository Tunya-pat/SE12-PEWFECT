import { ChangeDetectorRef, Component, EventEmitter, inject, Input, OnChanges, OnInit, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { FinanceStore, nowIso } from '../../finance-shared/finance.store';
import { FinanceApi, PayoutDetail, PayoutRow } from '../../finance-shared/finance.api';
import { FREQUENCY_TEXT, PAYOUT_STATUS_TEXT } from '../../finance-shared/finance.model';
import { ThDatePipe } from '../../../shared/pipes/th-date.pipe';
import { periodLabel } from '../../finance-shared/format';
import { apiErrorMessage } from '../../../core/api/api-error';

const MAX_SIZE = 5 * 1024 * 1024;
const ALLOWED = ['image/jpeg', 'image/png', 'application/pdf'];

@Component({
  selector: 'app-payout-record',
  standalone: true,
  imports: [CommonModule, FormsModule, ThDatePipe],
  templateUrl: './payout-record.component.html',
  styleUrls: ['../../finance-shared/admin.css']
})
export class PayoutRecordComponent implements OnInit, OnChanges {
  @Input() payoutId = '';
  @Output() payoutChange = new EventEmitter<string>();
  @Output() notify = new EventEmitter<string>();
  @Output() openHistory = new EventEmitter<string>();

  readonly store = inject(FinanceStore);
  private readonly api = inject(FinanceApi);
  /** แอปเป็น zoneless — หลังงาน async ต้องสั่งวาดหน้าจอใหม่เอง */
  private readonly cdr = inject(ChangeDetectorRef);
  readonly statusText = PAYOUT_STATUS_TEXT;
  readonly freqText = FREQUENCY_TEXT;
  readonly label = periodLabel;

  selectedId = '';
  detail: PayoutDetail | null = null;
  detailLoading = false;
  date = nowIso().slice(0, 10);
  time = nowIso().slice(11, 16);
  reference = '';
  proof: File | null = null;
  fileError = '';
  error = '';
  saving = false;
  /** เปิดหน้าต่างยืนยันก่อนบันทึก */
  confirming = false;

  async ngOnInit(): Promise<void> {
    await this.store.refreshPayouts();
    if (!this.selectedId) this.selectedId = this.recordable[0]?.payoutId ?? '';
    await this.loadDetail();
  }

  ngOnChanges(): void {
    this.selectedId = this.payoutId || this.recordable[0]?.payoutId || '';
    this.resetForm();
    this.loadDetail();
  }

  private async loadDetail(): Promise<void> {
    const id = this.selectedId;
    if (!id) { this.detail = null; this.cdr.markForCheck(); return; }
    if (this.detail?.summary.payoutId === id) return;
    this.detailLoading = true;
    this.cdr.markForCheck();
    try {
      const d = await this.api.payout(id);
      if (id === this.selectedId) this.detail = d;
    } catch (e) {
      this.error = apiErrorMessage(e, 'โหลดรายละเอียดรายการจ่ายเงินไม่สำเร็จ');
    } finally {
      this.detailLoading = false;
      this.cdr.markForCheck();
    }
  }

  /** รายการที่บันทึกการโอนได้: เตรียมรายการแล้ว หรือโอนไม่สำเร็จ (โอนใหม่) */
  get recordable(): PayoutRow[] {
    return this.store.payouts.filter(o => o.status === 'PREPARED' || o.status === 'FAILED')
      .sort((a, b) => a.periodStart.localeCompare(b.periodStart));
  }

  /** ตัวเลือกใน dropdown: รายการที่บันทึกได้ + รายการที่เปิดมาจากหน้าอื่น */
  get options(): PayoutRow[] {
    const cur = this.payout;
    return cur && !this.recordable.includes(cur) ? [cur, ...this.recordable] : this.recordable;
  }

  get payout(): PayoutRow | undefined {
    return this.store.payouts.find(o => o.payoutId === this.selectedId);
  }

  get canRecord(): boolean {
    return !!this.detail?.canRecordTransfer && this.detail.summary.payoutId === this.selectedId;
  }

  shopHistory(o: PayoutRow): PayoutRow[] {
    return this.store.payouts.filter(x => x.shopId === o.shopId && x.paidAt && x.payoutId !== o.payoutId)
      .sort((a, b) => b.paidAt!.localeCompare(a.paidAt!));
  }

  select(id: string): void {
    this.selectedId = id;
    this.payoutChange.emit(id);
    this.resetForm();
    this.loadDetail();
  }

  tone(o: PayoutRow): string {
    return { PENDING: 'warn', PREPARED: 'warn', PAID: 'ok', FAILED: 'err' }[o.status];
  }

  onFile(input: HTMLInputElement): void {
    const file = input.files?.[0];
    this.fileError = '';
    if (!file) return;
    if (!ALLOWED.includes(file.type)) this.fileError = 'รองรับเฉพาะไฟล์ JPG, PNG หรือ PDF';
    else if (file.size > MAX_SIZE) this.fileError = 'ไฟล์มีขนาดเกิน 5 MB';
    else this.proof = file;
    if (this.fileError) { this.proof = null; input.value = ''; }
  }

  /** ตรวจฟอร์มก่อน ผ่านแล้วค่อยเปิดหน้าต่างยืนยัน */
  requestConfirm(): void {
    this.error = this.validate();
    if (!this.error) this.confirming = true;
  }

  private validate(): string {
    if (!this.payout || !this.canRecord) return 'รายการนี้บันทึกการโอนไม่ได้';
    if (!this.date || !this.time || !this.reference.trim()) return 'กรุณากรอกวันที่ เวลา และเลขที่อ้างอิงการโอนให้ครบ';
    if (`${this.date}T${this.time}` > nowIso()) return 'วันเวลาที่โอนต้องไม่เป็นเวลาในอนาคต';
    if (!this.proof) return 'กรุณาแนบหลักฐานการโอนเงิน';
    return '';
  }

  /** เปิดไฟล์หลักฐานการโอน (โหลดผ่าน HttpClient เพื่อแนบ header ผู้ใช้) */
  async openProof(url: string): Promise<void> {
    try {
      const blob = await this.api.blob(url);
      window.open(URL.createObjectURL(blob), '_blank');
    } catch (e) {
      this.notify.emit(apiErrorMessage(e, 'เปิดหลักฐานการโอนไม่สำเร็จ'));
    }
  }

  async submit(): Promise<void> {
    const o = this.payout;
    this.error = this.validate();
    if (!o || this.error || this.saving) { this.confirming = false; return; }
    this.saving = true;
    try {
      this.detail = await this.api.recordTransfer(o.payoutId, {
        reference: this.reference.trim(), proof: this.proof!, paidAt: `${this.date}T${this.time}:00`
      });
      this.notify.emit(`บันทึกการจ่ายเงินยอด ฿${o.netAmount.toLocaleString()} ให้ร้าน ${o.shopName} เรียบร้อยแล้ว`);
      this.resetForm();
      await this.store.refreshPayouts();
    } catch (e) {
      this.error = apiErrorMessage(e, 'บันทึกการโอนไม่สำเร็จ');
    } finally {
      this.saving = false;
      this.confirming = false;
      this.cdr.markForCheck();
    }
  }

  private resetForm(): void {
    this.reference = this.fileError = this.error = '';
    this.proof = null;
    this.confirming = false;
    this.date = nowIso().slice(0, 10);
    this.time = nowIso().slice(11, 16);
  }
}
