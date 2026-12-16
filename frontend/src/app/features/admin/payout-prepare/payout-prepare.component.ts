import { ChangeDetectorRef, Component, EventEmitter, inject, OnInit, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { addDays, FinanceStore, nowIso, Period, round2 } from '../../finance-shared/finance.store';

/** ช่วงยาวสุดที่ backend รับ (PayoutCalculator.MAX_PERIOD_DAYS) */
const MAX_PERIOD_DAYS = 31;
import { CandidatesResponse, FinanceApi, PayoutDetail, PayoutRow } from '../../finance-shared/finance.api';
import { scheduleDetail, FREQUENCY_TEXT, PAYOUT_STATUS_TEXT, PaymentType, PayoutStatus } from '../../finance-shared/finance.model';
import { ThDatePipe } from '../../../shared/pipes/th-date.pipe';
import { periodLabel } from '../../finance-shared/format';
import { apiErrorMessage } from '../../../core/api/api-error';

interface Line { bookingId: string; paymentType: PaymentType; amount: number; fee: number; net: number; }

interface ShopRow {
  shopId: string;
  name: string;
  bank: string;
  status: PayoutStatus;
  rate: number;
  gross: number;
  fee: number;
  net: number;
  count: number;
  /** undefined = ยังไม่ได้โหลดรายการย่อย */
  lines?: Line[];
  payout?: PayoutRow;
  bankAccountReady: boolean;
}

@Component({
  selector: 'app-payout-prepare',
  standalone: true,
  imports: [CommonModule, ThDatePipe],
  templateUrl: './payout-prepare.component.html',
  styleUrls: ['../../finance-shared/admin.css']
})
export class PayoutPrepareComponent implements OnInit {
  @Output() notify = new EventEmitter<string>();
  /** ส่ง payoutId ไปหน้าบันทึกการจ่ายเงิน */
  @Output() record = new EventEmitter<string>();

  readonly store = inject(FinanceStore);
  private readonly api = inject(FinanceApi);
  /** แอปเป็น zoneless — หลังงาน async ต้องสั่งวาดหน้าจอใหม่เอง */
  private readonly cdr = inject(ChangeDetectorRef);
  readonly freqText = FREQUENCY_TEXT;
  readonly scheduleDetail = scheduleDetail;
  readonly statusText = PAYOUT_STATUS_TEXT;
  readonly label = periodLabel;

  expanded = new Set<string>();
  /** shopId ของร้านที่ติกเลือกไว้ — ว่าง = เตรียมทุกร้าน */
  selected = new Set<string>();

  loading = true;
  error = '';
  preparing = false;
  candidates: CandidatesResponse | null = null;
  /** รายการย่อยของรอบที่เตรียมแล้ว (โหลดเมื่อกดดู) */
  private details = new Map<string, PayoutDetail>();

  ngOnInit(): void {
    this.load();
  }

  /** ช่วงที่ดึงยอดรอโอน: 31 วันล่าสุดจนถึงวันนี้ (สูงสุดที่ backend รับ และวันสิ้นสุดไม่เกินวันนี้) */
  get period(): Period {
    const today = nowIso().slice(0, 10);
    return { start: addDays(today, -(MAX_PERIOD_DAYS - 1)), end: today };
  }

  async load(): Promise<void> {
    const period = this.period;
    this.loading = true;
    this.error = '';
    this.cdr.markForCheck();
    try {
      const [candidates] = await Promise.all([this.api.candidates(period.start, period.end), this.store.refreshPayouts()]);
      this.candidates = candidates;
      // ตัดร้านที่ไม่อยู่ในรายการรอเตรียมแล้วออกจากที่เลือกไว้
      const still = new Set(this.selectableIds);
      this.selected.forEach(id => { if (!still.has(id)) this.selected.delete(id); });
      if (this.store.payoutsError()) this.error = this.store.payoutsError();
    } catch (e) {
      this.candidates = null;
      this.error = apiErrorMessage(e, 'โหลดยอดที่รอจ่ายไม่สำเร็จ');
    } finally {
      this.loading = false;
      this.cdr.markForCheck();
    }
  }

  get rows(): ShopRow[] {
    const pending: ShopRow[] = (this.candidates?.shops ?? []).map(c => ({
      shopId: c.shopId, name: c.shopName, bank: this.bankText(c.shopId), status: 'PENDING' as PayoutStatus,
      rate: Number(this.candidates!.feeRate), gross: Number(c.grossAmount), fee: Number(c.feeAmount), net: Number(c.netAmount),
      count: c.paymentCount, bankAccountReady: c.bankAccountReady,
      lines: c.payments.map(p => ({ bookingId: p.bookingId, paymentType: p.paymentType, amount: Number(p.amount), fee: Number(p.feeAmount), net: Number(p.netAmount) }))
    }));
    // รายการที่เตรียมแล้วแต่ยังโอนไม่สำเร็จ (ทุกช่วง) — ที่โอนแล้วดูได้ในแท็บประวัติ
    const prepared: ShopRow[] = this.store.payouts.filter(o => o.status === 'PREPARED' || o.status === 'FAILED').map(o => ({
      shopId: o.shopId, name: o.shopName, bank: this.bankText(o.shopId), status: o.status, rate: o.feeRateSnapshot,
      gross: o.grossAmount, fee: o.feeAmount, net: o.netAmount, count: o.itemCount, payout: o, bankAccountReady: true,
      lines: this.details.get(o.payoutId)?.items.map(i => ({ bookingId: i.bookingId, paymentType: i.paymentType,
        amount: Number(i.amountIncluded), fee: Number(i.feeAmount), net: Number(i.netAmount) }))
    }));
    return [...pending, ...prepared];
  }

  /** key ของแถว: ร้านเดียวกันอาจมีทั้งยอดรอเตรียมและรอบที่เตรียมแล้ว */
  key(r: ShopRow): string { return r.payout?.payoutId ?? `pending-${r.shopId}`; }

  /** rows สร้างอ็อบเจกต์ใหม่ทุกครั้ง — ต้องมี trackBy ไม่งั้นแถว (และช่องติก) ถูกสร้างใหม่ทุกรอบการวาด ทำให้คลิกติกไม่ติด */
  readonly trackRow = (_: number, r: ShopRow) => this.key(r);

  private bankText(shopId: string): string {
    const s = this.store.shop(shopId);
    return s.bank ? `${s.bank} ${s.accountMasked}` : '';
  }

  get totals() {
    const rows = this.rows;
    return {
      shops: new Set(rows.map(r => r.shopId)).size,
      bookings: rows.reduce((s, r) => s + r.count, 0),
      gross: round2(rows.reduce((s, r) => s + r.gross, 0)),
      fee: round2(rows.reduce((s, r) => s + r.fee, 0)),
      net: round2(rows.reduce((s, r) => s + r.net, 0))
    };
  }

  get pendingCount(): number { return this.rows.filter(r => r.status === 'PENDING').length; }

  /** ติกได้เฉพาะร้านที่รอเตรียมและมีบัญชีรับเงินแล้ว */
  canSelect(r: ShopRow): boolean { return r.status === 'PENDING' && r.bankAccountReady; }

  /** ข้อความเมื่อชี้ที่ช่องติก บอกเหตุผลที่ติกไม่ได้ */
  selectHint(r: ShopRow): string {
    if (r.status !== 'PENDING') return 'ร้านนี้เตรียมรายการแล้ว';
    if (!r.bankAccountReady) return 'ร้านนี้ยังไม่มีบัญชีรับเงิน';
    return 'เลือกร้านนี้เพื่อเตรียมรายการ';
  }

  get selectableIds(): string[] { return this.rows.filter(r => this.canSelect(r)).map(r => r.shopId); }

  get allSelected(): boolean {
    const ids = this.selectableIds;
    return ids.length > 0 && ids.every(id => this.selected.has(id));
  }

  toggleSelect(r: ShopRow, checked: boolean): void {
    if (checked) this.selected.add(r.shopId); else this.selected.delete(r.shopId);
  }

  toggleSelectAll(checked: boolean): void {
    this.selected.clear();
    if (checked) this.selectableIds.forEach(id => this.selected.add(id));
  }

  tone(s: PayoutStatus): string {
    return { PENDING: 'warn', PREPARED: 'brand', PAID: 'ok', FAILED: 'err' }[s];
  }

  async toggle(r: ShopRow): Promise<void> {
    const k = this.key(r);
    if (this.expanded.has(k)) { this.expanded.delete(k); return; }
    this.expanded.add(k);
    if (r.payout && !this.details.has(r.payout.payoutId)) {
      try {
        this.details.set(r.payout.payoutId, await this.api.payout(r.payout.payoutId));
      } catch (e) {
        this.notify.emit(apiErrorMessage(e, 'โหลดรายการย่อยไม่สำเร็จ'));
      }
      this.cdr.markForCheck();
    }
  }

  async prepareAll(): Promise<void> {
    if (this.preparing) return;
    const period = this.period;
    this.preparing = true;
    try {
      const shopIds = this.selected.size ? [...this.selected] : undefined;
      const res = await this.api.prepare(period.start, period.end, shopIds);
      this.selected.clear();
      const n = res.created.length;
      const skipped = res.skipped.map(s => `${this.store.shop(s.shopId).name}: ${s.reason}`).join(' • ');
      this.notify.emit((n
        ? `เตรียมรายการจ่ายเงินให้ ${n} ร้านเรียบร้อยแล้ว (ค่าธรรมเนียม ${this.candidates?.feeRate ?? ''}% ถูกบันทึกเป็น snapshot) พร้อมบันทึกการโอน`
        : 'ไม่มีร้านค้าที่เตรียมรายการได้ในรอบนี้') + (skipped ? ` — ข้ามไว้ก่อน: ${skipped}` : ''));
      await this.load();
    } catch (e) {
      this.notify.emit(apiErrorMessage(e, 'เตรียมรายการจ่ายเงินไม่สำเร็จ'));
    } finally {
      this.preparing = false;
      this.cdr.markForCheck();
    }
  }
}
