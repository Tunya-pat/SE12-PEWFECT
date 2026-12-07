import { ChangeDetectorRef, Component, EventEmitter, inject, Input, OnChanges, OnDestroy, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Booking, BookingView, PAYMENT_STATUS_LABEL, PAYMENT_TYPE_LABEL, PaymentType, PriceQuote, Promotion, PromotionRule } from '../shared/booking.model';
import { apiErrorMessage } from '../../../core/api/api-error';
import { BookingStore } from '../shared/booking.store';
import { MAX_POINTS_PER_BOOKING, POINTS_PER_BAHT, POINTS_STEP } from '../../../mock/pricing.mock';
import { ThDatePipe } from '../../../shared/pipes/th-date.pipe';

const MAX_SLIP_SIZE = 5 * 1024 * 1024;
const SLIP_TYPES = ['image/jpeg', 'image/png'];
const QUICK_POINTS = [200, 500, 1000];

type PointsMsg = { tone: 'ok' | 'err'; text: string } | null;

@Component({
  selector: 'app-pay-slip',
  standalone: true,
  imports: [CommonModule, FormsModule, ThDatePipe],
  templateUrl: './pay-slip.component.html',
  styleUrls: ['../shared/bookings.css']
})
export class PaySlipComponent implements OnChanges, OnDestroy {
  @Input() bookingId = '';
  @Output() bookingChange = new EventEmitter<string>();
  @Output() navigate = new EventEmitter<BookingView>();
  @Output() notify = new EventEmitter<string>();

  readonly store = inject(BookingStore);
  private readonly cdr = inject(ChangeDetectorRef);
  readonly statusLabel = PAYMENT_STATUS_LABEL;
  readonly typeLabel = PAYMENT_TYPE_LABEL;
  readonly quickPoints = QUICK_POINTS;
  readonly pointsPerBaht = POINTS_PER_BAHT;
  readonly maxPerBooking = MAX_POINTS_PER_BOOKING;
  readonly pointsStep = POINTS_STEP;

  /** โปรโมชั่นที่เลือก ('NONE' = ไม่ใช้) และแต้มที่ใช้ — เป็นค่าร่าง จะบันทึกจริงตอนส่งสลิป */
  promoCode = 'NONE';
  pointsInput: number | null = null;
  pointsApplied = 0;
  pointsMsg: PointsMsg = null;

  payType: PaymentType = 'DEPOSIT';
  submitting = false;
  submitError = '';
  slipFile: File | null = null;
  slipPreview = '';
  slipError = '';
  paidDate = '';
  paidTime = '';
  note = '';
  dragOver = false;
  copied = false;
  /** id ของรายการที่เพิ่งส่งสลิปสำเร็จ ใช้แสดงกล่อง "รอตรวจสอบ" */
  submittedId = '';

  get booking(): Booking | undefined {
    return this.store.find(this.bookingId) ?? this.store.payable[0];
  }

  /** ยังเปลี่ยนโปรโมชั่น/แต้มได้ไหม (ได้เฉพาะรายการที่ยังไม่มียอดรอตรวจหรือยืนยันแล้ว) */
  get editable(): boolean {
    return !!this.booking && this.store.isPayable(this.booking);
  }

  get selectedRule(): PromotionRule | undefined {
    return this.store.promotions.find(r => r.code === this.promoCode);
  }

  get selectedPromo(): Promotion | undefined {
    const b = this.booking, rule = this.selectedRule;
    if (!b) return undefined;
    if (!this.editable) return b.promo;
    return rule && !this.store.promoBlockReason(rule, b) ? this.store.toPromotion(rule, b) : undefined;
  }

  /** ยอดที่คำนวณจากค่าที่เลือกอยู่ตอนนี้ */
  get q(): PriceQuote | null {
    const b = this.booking;
    if (!b) return null;
    return this.editable ? this.store.quote(b, this.selectedPromo, this.pointsApplied) : this.store.quote(b, b.promo, b.pointsUsed);
  }

  /** ยอดที่ต้องโอนจริง — ใช้ตัวเลขจาก backend (ระบบตรวจสลิปเทียบกับยอดนี้) */
  get amountDue(): number {
    return this.booking ? this.store.amountDue(this.booking, this.payType) : 0;
  }

  /** งวดที่ backend อนุญาตให้ชำระตอนนี้ */
  get allowedTypes(): PaymentType[] {
    return this.booking?.server?.allowedTypes ?? ['DEPOSIT', 'FULL'];
  }

  /** ยอดจากโปรโมชั่น/แต้มที่เลือกในหน้านี้ ไม่ตรงกับยอดที่ระบบคำนวณ (ระบบโปรโมชั่น S6 ยังไม่เชื่อมต่อ) */
  get quoteDiffers(): boolean {
    const b = this.booking, q = this.q;
    return !!b?.server && !!q && q.net !== b.server.net;
  }

  get pointsAvailable(): number {
    return this.booking ? this.store.pointsAvailableFor(this.booking) : 0;
  }

  get maxPoints(): number {
    return this.booking ? this.store.maxPoints(this.booking, this.selectedPromo?.discount ?? 0) : 0;
  }

  ngOnChanges(): void {
    this.payType = this.allowedTypes[0] ?? 'DEPOSIT';
    this.submitError = '';
    this.resetForm();
    this.resetDiscounts();
  }

  promoLabel(rule: PromotionRule, b: Booking): string {
    const blocked = this.store.promoBlockReason(rule, b);
    if (blocked) return `${rule.code} — ${rule.title} (ใช้ไม่ได้: ${blocked})`;
    const d = this.store.promoDiscount(rule, b.basePrice);
    return `${rule.code} — ${rule.title} (${rule.kind === 'PERCENT' ? `ลด ${rule.value}% • ` : 'ลดทันที '}-฿${d.toLocaleString()})`;
  }

  changePromo(code: string): void {
    this.promoCode = code;
    // ยอดหลังหักโปรเปลี่ยน → แต้มที่ใช้ไว้อาจเกินยอด ให้ลดลงเหลือเท่าที่ใช้ได้
    if (this.pointsApplied > this.maxPoints) {
      this.pointsApplied = this.pointsInput = this.maxPoints;
      this.pointsMsg = { tone: 'ok', text: `ปรับแต้มที่ใช้เหลือ ${this.maxPoints.toLocaleString()} แต้ม ให้ไม่เกินยอดหลังหักโปรโมชั่น` };
    }
  }

  quickPointsUse(points: number): void {
    this.pointsInput = points;
    this.applyPoints();
  }

  applyPoints(): void {
    const pts = this.pointsInput ?? 0;
    const error = this.pointsError(pts);
    if (error) {
      this.pointsMsg = { tone: 'err', text: error };
      return; // คงค่าที่ใช้ไว้ก่อนหน้า
    }
    this.pointsApplied = pts;
    this.pointsMsg = pts
      ? { tone: 'ok', text: `ใช้ ${pts.toLocaleString()} แต้ม ลดราคา ฿${(pts / POINTS_PER_BAHT).toLocaleString()} เรียบร้อยแล้ว` }
      : null;
  }

  private pointsError(pts: number): string {
    if (!Number.isInteger(pts) || pts < 0) return 'กรุณาระบุจำนวนแต้มเป็นจำนวนเต็มบวก';
    if (pts % POINTS_STEP) return `ใช้แต้มได้ทีละ ${POINTS_STEP} แต้ม (เช่น 500, 510)`;
    if (pts > this.pointsAvailable) return `แต้มสะสมไม่เพียงพอ (คุณมีแต้มคงเหลือ ${this.pointsAvailable.toLocaleString()} แต้ม)`;
    if (pts > MAX_POINTS_PER_BOOKING) return `ใช้ได้สูงสุด ${MAX_POINTS_PER_BOOKING.toLocaleString()} แต้มต่อการจอง`;
    if (pts > this.maxPoints) return `ใช้ได้สูงสุด ${this.maxPoints.toLocaleString()} แต้มสำหรับยอดนี้`;
    return '';
  }

  chooseBooking(id: string): void {
    this.submittedId = '';
    this.bookingChange.emit(id);
  }

  copyAccount(): void {
    navigator.clipboard?.writeText(this.store.bank.account.replace(/-/g, '')).catch(() => {});
    this.copied = true;
    setTimeout(() => { this.copied = false; this.cdr.markForCheck(); }, 2000);
  }

  onFileInput(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.setFile(input.files?.[0] ?? null);
    input.value = '';
  }

  onDrop(event: DragEvent): void {
    event.preventDefault();
    this.dragOver = false;
    this.setFile(event.dataTransfer?.files?.[0] ?? null);
  }

  setFile(file: File | null): void {
    this.slipError = '';
    this.clearPreview();
    this.slipFile = null;
    if (!file) return;
    if (!SLIP_TYPES.includes(file.type)) {
      this.slipError = 'รองรับเฉพาะไฟล์ JPG, JPEG และ PNG เท่านั้น';
      return;
    }
    if (file.size > MAX_SLIP_SIZE) {
      this.slipError = 'ไฟล์มีขนาดเกิน 5 MB';
      return;
    }
    this.slipFile = file;
    this.slipPreview = URL.createObjectURL(file);
  }

  async submit(): Promise<void> {
    const b = this.booking;
    if (!b || !this.store.isPayable(b) || this.submitting) return;
    if (!this.slipFile) {
      this.slipError = 'กรุณาอัปโหลดไฟล์สลิปก่อนกดยืนยัน';
      return;
    }
    const paidAt = this.paidDate ? `${this.paidDate}T${this.paidTime || '00:00'}:00` : undefined;
    if (paidAt && paidAt.slice(0, 16) > new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 16)) {
      this.submitError = 'วันเวลาที่โอนต้องไม่เป็นเวลาในอนาคต';
      return;
    }
    this.submitting = true;
    this.submitError = '';
    try {
      await this.store.submitSlip(b, { type: this.payType, slip: this.slipFile, paidAt, note: this.note.trim() || undefined });
      this.store.applyDiscounts(this.store.find(b.id) ?? b, this.selectedPromo, this.pointsApplied);
      this.resetForm();
      this.submittedId = b.id;
      this.notify.emit(`ส่งสลิปสำหรับ #${b.id} แล้ว — รอทีมงานตรวจสอบ`);
    } catch (e) {
      this.submitError = apiErrorMessage(e, 'ส่งสลิปไม่สำเร็จ กรุณาลองใหม่อีกครั้ง');
    } finally {
      this.submitting = false;
      this.cdr.markForCheck();
    }
  }

  ngOnDestroy(): void {
    this.clearPreview();
  }

  /** โหลดค่าที่การจองบันทึกไว้ (เช่น โปรที่เลือกตอนจอง) เป็นค่าเริ่มต้น */
  private resetDiscounts(): void {
    const b = this.booking;
    this.promoCode = b?.promo?.code ?? 'NONE';
    this.pointsApplied = b?.pointsUsed ?? 0;
    this.pointsInput = this.pointsApplied || null;
    this.pointsMsg = null;
  }

  private resetForm(): void {
    this.clearPreview();
    this.slipFile = null;
    this.slipError = '';
    this.paidDate = '';
    this.paidTime = '';
    this.note = '';
  }

  private clearPreview(): void {
    if (this.slipPreview) URL.revokeObjectURL(this.slipPreview);
    this.slipPreview = '';
  }
}
