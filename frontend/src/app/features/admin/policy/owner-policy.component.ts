import { ChangeDetectorRef, Component, EventEmitter, HostListener, inject, Input, OnInit, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { FinanceStore, nowIso } from '../../finance-shared/finance.store';
import {
  FREQUENCY_TEXT, monthDayText, PayoutFrequency, PlatformFeePolicy, scheduleDetail, ScheduleShape, WEEKDAY_TEXT
} from '../../finance-shared/finance.model';
import { apiErrorMessage } from '../../../core/api/api-error';
import { ThDatePipe } from '../../../shared/pipes/th-date.pipe';

export type PolicyTab = 'fee' | 'schedule' | 'history';

/** แถวในตารางประวัตินโยบาย (รวมนโยบายค่าธรรมเนียมและรอบจ่ายเงิน) */
interface HistoryRow {
  type: 'FEE' | 'SCHEDULE';
  effective: string;
  sortKey: string;
  detail: string;
  mono: boolean;
  /** คำอธิบายต่อท้าย (ภาษาไทย ไม่ใช้ฟอนต์ mono) */
  extra?: string;
  note?: string;
  by: string;
  state: 'ACTIVE' | 'SCHEDULED' | 'ENDED' | 'CANCELLED';
}

/** สิ่งที่รอยืนยันในหน้าต่างยืนยัน */
interface Pending { kind: 'fee' | 'schedule'; title: string; message: string; }

const STATE_TEXT: Record<HistoryRow['state'], { text: string; tone: string }> = {
  ACTIVE: { text: 'ใช้งานอยู่', tone: 'ok' },
  SCHEDULED: { text: 'รอมีผล', tone: 'warn' },
  ENDED: { text: 'สิ้นสุดแล้ว', tone: 'sand' },
  CANCELLED: { text: 'ยกเลิกแล้ว', tone: 'sand' }
};

/** หน้านโยบายการเงินของเจ้าของแพลตฟอร์ม: 3 แท็บ (ค่าธรรมเนียม / รอบจ่ายเงิน / ประวัติ) */
@Component({
  selector: 'app-owner-policy',
  standalone: true,
  imports: [CommonModule, FormsModule, ThDatePipe],
  templateUrl: './owner-policy.component.html',
  styleUrls: ['../../finance-shared/admin.css']
})
export class OwnerPolicyComponent implements OnInit {
  @Input() tab: PolicyTab = 'fee';
  @Output() tabChange = new EventEmitter<PolicyTab>();
  @Output() notify = new EventEmitter<string>();

  readonly store = inject(FinanceStore);
  /** แอปเป็น zoneless — หลังงาน async ต้องสั่งวาดหน้าจอใหม่เอง */
  private readonly cdr = inject(ChangeDetectorRef);
  readonly freqText = FREQUENCY_TEXT;
  readonly frequencies: PayoutFrequency[] = ['DAILY', 'WEEKLY', 'MONTHLY'];
  readonly freqHint: Record<PayoutFrequency, string> = {
    DAILY: 'โอนทุกวันตามเวลาที่กำหนด', WEEKLY: 'เลือกวันในสัปดาห์ได้เอง', MONTHLY: 'เลือกวันที่ของเดือนได้เอง'
  };
  readonly weekdays = WEEKDAY_TEXT.map((text, value) => ({ value, text }));
  readonly monthDays = [1, 5, 15, 25, -1].map(value => ({ value, text: monthDayText(value) }));
  readonly stateText = STATE_TEXT;
  readonly today = nowIso().slice(0, 10);

  // ----- ฟอร์มค่าธรรมเนียม -----
  feeRate = this.store.activePolicy.feeRate;
  effectiveDate = this.today;
  feeNote = '';
  feeError = '';
  feeSaved = false;

  // ----- ฟอร์มรอบจ่ายเงิน -----
  frequency: PayoutFrequency = 'WEEKLY';
  weekday = 5;
  monthDay = 1;
  payoutTime = '14:00';
  scheduleNote = '';
  scheduleError = '';
  scheduleSaved = false;

  // ----- ประวัติ -----
  typeFilter: 'ALL' | 'FEE' | 'SCHEDULE' = 'ALL';
  statusFilter: 'ALL' | 'ACTIVE' | 'ENDED' = 'ALL';

  pending: Pending | null = null;
  /** กำลังส่งข้อมูลไป backend */
  saving = false;

  /** เติมค่าในฟอร์มจากนโยบายปัจจุบัน เมื่อโหลดจาก backend เสร็จ */
  async ngOnInit(): Promise<void> {
    await this.store.whenReady();
    this.resetFee();
    this.resetSchedule();
    this.cdr.markForCheck();
  }

  select(tab: PolicyTab): void {
    this.tabChange.emit(tab);
  }

  // ---------- ค่าธรรมเนียม ----------

  get rateValid(): boolean {
    const r = Number(this.feeRate);
    return this.feeRate !== null && Number.isFinite(r) && r >= 0 && r <= 30;
  }

  get outOfStandard(): boolean {
    return this.rateValid && (this.feeRate < 5 || this.feeRate > 12);
  }

  get preview(): { fee: number; shop: number } {
    const fee = this.rateValid ? Math.round(1000 * Number(this.feeRate) / 100 * 100) / 100 : 0;
    return { fee, shop: 1000 - fee };
  }

  /** นโยบายค่าธรรมเนียมที่ตั้งไว้แต่ยังไม่ถึงวันมีผล */
  get scheduledFee(): PlatformFeePolicy | undefined {
    return this.store.policies.find(p => this.store.policyState(p) === 'SCHEDULED');
  }

  resetFee(): void {
    this.feeRate = this.store.activePolicy.feeRate;
    this.effectiveDate = this.today;
    this.feeNote = '';
    this.feeError = '';
    this.feeSaved = false;
  }

  requestFee(): void {
    this.feeSaved = false;
    if (!this.rateValid) { this.feeError = 'กรุณาระบุอัตราค่าธรรมเนียมระหว่าง 0% ถึง 30%'; return; }
    if (!this.effectiveDate || this.effectiveDate < this.today) { this.feeError = 'วันที่มีผลบังคับใช้ต้องเป็นวันนี้หรือวันในอนาคต'; return; }
    if (Number(this.feeRate) === this.store.activePolicy.feeRate && this.effectiveDate === this.today) {
      this.feeError = 'อัตราค่าธรรมเนียมเท่ากับที่ใช้อยู่แล้ว'; return;
    }
    this.feeError = '';
    const date = new Date(this.effectiveDate + 'T00:00:00').toLocaleDateString('th-TH', { day: 'numeric', month: 'short', year: 'numeric' });
    this.pending = {
      kind: 'fee', title: 'ยืนยันการบันทึกนโยบายค่าธรรมเนียม',
      message: `ต้องการปรับอัตราค่าธรรมเนียมเป็น ${Number(this.feeRate)}% โดยมีผลวันที่ ${date} ใช่หรือไม่? (ประวัติเดิมจะถูกเก็บรักษาไว้ และไม่กระทบรายการจ่ายเงินที่เตรียมไว้แล้ว)`
    };
  }

  // ---------- รอบจ่ายเงิน ----------

  get draft(): ScheduleShape {
    const payoutDay = this.frequency === 'WEEKLY' ? Number(this.weekday) : this.frequency === 'MONTHLY' ? Number(this.monthDay) : null;
    return { frequency: this.frequency, payoutDay, payoutTime: this.payoutTime };
  }

  get draftText(): string {
    return `${this.freqText[this.frequency]} • ${scheduleDetail(this.draft)}`;
  }

  get draftNext(): string {
    return this.payoutTime ? this.store.nextPayoutDate(this.draft) : '';
  }

  get activeScheduleText(): string {
    return scheduleDetail(this.store.activeSchedule);
  }

  resetSchedule(): void {
    const s = this.store.activeSchedule;
    this.frequency = s.frequency;
    this.weekday = s.frequency === 'WEEKLY' ? s.payoutDay ?? 5 : 5;
    this.monthDay = s.frequency === 'MONTHLY' ? s.payoutDay ?? 1 : 1;
    this.payoutTime = s.payoutTime;
    this.scheduleNote = '';
    this.scheduleError = '';
    this.scheduleSaved = false;
  }

  requestSchedule(): void {
    this.scheduleSaved = false;
    if (!/^\d{2}:\d{2}$/.test(this.payoutTime || '')) { this.scheduleError = 'กรุณาระบุเวลาที่ทำการโอนเงิน'; return; }
    const s = this.store.activeSchedule, d = this.draft;
    if (s.frequency === d.frequency && (s.payoutDay ?? null) === d.payoutDay && s.payoutTime === d.payoutTime) {
      this.scheduleError = 'รอบจ่ายเงินนี้ตรงกับที่ใช้อยู่แล้ว'; return;
    }
    this.scheduleError = '';
    this.pending = {
      kind: 'schedule', title: 'ยืนยันการเปลี่ยนรอบจ่ายเงินกลาง',
      message: `ต้องการกำหนดรอบจ่ายเงินกลางสำหรับทุกร้านค้าเป็น "${this.draftText}" ใช่หรือไม่?`
    };
  }

  // ---------- ยืนยัน ----------

  async confirm(): Promise<void> {
    const p = this.pending;
    if (!p || this.saving) return;
    this.saving = true;
    try {
      if (p.kind === 'fee') {
        const rate = Number(this.feeRate);
        await this.store.saveFeePolicy({ feeRate: rate, effectiveDate: this.effectiveDate, note: this.feeNote.trim() });
        this.feeNote = '';
        this.feeSaved = true;
        this.notify.emit(this.effectiveDate > this.today
          ? `บันทึกนโยบายใหม่แล้ว ค่าธรรมเนียม ${rate}% จะมีผลตั้งแต่ ${this.effectiveDate}`
          : `บันทึกนโยบายค่าธรรมเนียมใหม่เรียบร้อยแล้ว: ${rate}%`);
      } else {
        const text = this.draftText;
        await this.store.saveSchedule({ ...this.draft, note: this.scheduleNote.trim() });
        this.scheduleNote = '';
        this.scheduleSaved = true;
        this.notify.emit(`บันทึกรอบจ่ายเงินกลางเรียบร้อยแล้ว: ${text}`);
      }
    } catch (e) {
      const message = apiErrorMessage(e, 'บันทึกไม่สำเร็จ กรุณาลองใหม่อีกครั้ง');
      if (p.kind === 'fee') this.feeError = message; else this.scheduleError = message;
    } finally {
      this.saving = false;
      this.pending = null;
      this.cdr.markForCheck();
    }
  }

  @HostListener('document:keydown.escape')
  cancel(): void {
    if (!this.saving) this.pending = null;
  }

  // ---------- ประวัติ ----------

  get allHistory(): HistoryRow[] {
    const fees: HistoryRow[] = this.store.policies.map(p => {
      const prev = this.store.policies
        .filter(o => o !== p && o.state !== 'CANCELLED' && o.effectiveDate <= p.effectiveDate && o.createdAt < p.createdAt)
        .sort((a, b) => b.effectiveDate.localeCompare(a.effectiveDate) || b.createdAt.localeCompare(a.createdAt))[0];
      const change = prev && prev.feeRate !== p.feeRate ? `(${p.feeRate < prev.feeRate ? 'ลด' : 'เพิ่ม'}จาก ${prev.feeRate}%)` : undefined;
      return {
        type: 'FEE', effective: p.effectiveDate, sortKey: p.effectiveDate + p.createdAt, detail: `${p.feeRate}%`, extra: change,
        mono: true, note: p.note, by: this.store.userName(p.updatedBy), state: this.store.policyState(p)
      };
    });
    const schedules: HistoryRow[] = this.store.schedules.map(s => ({
      type: 'SCHEDULE', effective: s.createdAt.slice(0, 10), sortKey: s.createdAt.slice(0, 10) + s.createdAt,
      detail: `${this.freqText[s.frequency]} (${scheduleDetail(s)})`, mono: false, note: s.note, by: this.store.userName(s.updatedBy),
      state: s.isActive ? 'ACTIVE' : 'ENDED'
    }));
    return [...fees, ...schedules].sort((a, b) => b.sortKey.localeCompare(a.sortKey));
  }

  get history(): HistoryRow[] {
    return this.allHistory.filter(r =>
      (this.typeFilter === 'ALL' || r.type === this.typeFilter) &&
      (this.statusFilter === 'ALL' || r.state === this.statusFilter));
  }

  resetFilters(): void {
    this.typeFilter = 'ALL';
    this.statusFilter = 'ALL';
  }
}
