import { ChangeDetectorRef, Component, EventEmitter, inject, Input, OnChanges, OnDestroy, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Booking, BookingView, PAYMENT_STATUS_LABEL, PAYMENT_TYPE_LABEL, PaymentType } from '../shared/booking.model';
import { apiErrorMessage } from '../../../core/api/api-error';
import { BookingStore } from '../shared/booking.store';
import { ThDatePipe } from '../../../shared/pipes/th-date.pipe';
import { BookingPromotion, discountText, PromoBookingView, PromotionApi } from '../../promotion-shared/promotion.api';

const MAX_SLIP_SIZE = 5 * 1024 * 1024;
const SLIP_TYPES = ['image/jpeg', 'image/png'];
const QUICK_POINTS = [200, 500, 1000];

type Msg = { tone: 'ok' | 'err'; text: string } | null;

/** ยอดตามโปรโมชั่น/แต้มที่เลือกอยู่ในหน้านี้ (ตัวอย่างก่อนกดใช้ — ยอดจริงคำนวณที่ backend) */
interface DraftQuote {
  base: number;
  promoDiscount: number;
  pointsUsed: number;
  pointsDiscount: number;
  net: number;
  deposit: number;
  earnPoints: number;
}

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
  private readonly promoApi = inject(PromotionApi);
  private readonly cdr = inject(ChangeDetectorRef);
  readonly statusLabel = PAYMENT_STATUS_LABEL;
  readonly typeLabel = PAYMENT_TYPE_LABEL;
  readonly discountText = discountText;

  // ----- โปรโมชั่นและแต้มสะสม (จาก backend: /api/promotions/bookings/{id}) -----
  promoView: PromoBookingView | null = null;
  promoLoading = false;
  promoError = '';
  /** โปรโมชั่นที่กรอกโค้ดแล้วใช้ได้ แต่ไม่อยู่ในรายการที่ร้านแสดง */
  private extraPromos: BookingPromotion[] = [];
  /** ค่าร่างที่เลือกในหน้านี้ ('' = ไม่ใช้โปรโมชั่น) — มีผลเมื่อกด "ใช้ส่วนลดนี้" */
  draftPromoId = '';
  draftPoints = 0;
  pointsInput: number | null = null;
  pointsMsg: Msg = null;
  codeInput = '';
  codeMsg: Msg = null;
  checkingCode = false;
  applying = false;
  applyMsg: Msg = null;
  private promoRequest = 0;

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

  /** เปลี่ยนโปรโมชั่น/แต้มได้ไหม (backend ล็อกเมื่อส่งสลิปแล้วหรือการจองไม่ได้รอชำระ) */
  get editable(): boolean {
    return !!this.booking && !!this.promoView && !this.promoView.locked && this.store.isPayable(this.booking);
  }

  get promos(): BookingPromotion[] {
    const list = this.promoView?.availablePromos ?? [];
    return [...list, ...this.extraPromos.filter(x => !list.some(p => p.promotionId === x.promotionId))];
  }

  get draftPromo(): BookingPromotion | undefined {
    return this.promos.find(p => p.promotionId === this.draftPromoId);
  }

  /** โปรโมชั่นที่บันทึกกับการจองแล้ว */
  get appliedPromo(): BookingPromotion | undefined {
    const id = this.promoView?.applied.promotionId;
    return id ? this.promos.find(p => p.promotionId === id) : undefined;
  }

  get rule() { return this.promoView?.loyaltyRule ?? null; }

  /** แต้มที่ใช้ได้กับการจองนี้ = คงเหลือ + แต้มที่ผูกกับการจองนี้อยู่แล้ว */
  get pointsAvailable(): number {
    return (this.promoView?.pointsBalance ?? 0) + (this.promoView?.applied.pointsRedeemed ?? 0);
  }

  /** แต้มสูงสุดที่ใช้ได้: ไม่เกินแต้มที่มี เพดานต่อการจอง และยอดหลังหักโปรโมชั่น */
  get maxPoints(): number {
    const r = this.rule, b = this.booking;
    if (!r || !b) return 0;
    const afterPromo = b.basePrice - (this.draftPromo?.discountAmount ?? 0);
    return Math.max(0, Math.min(this.pointsAvailable, r.maxRedeemPoints, Math.floor(afterPromo / Number(r.pointValue) + 1e-9)));
  }

  get quickPoints(): number[] {
    const r = this.rule;
    return r ? QUICK_POINTS.filter(p => p >= r.minRedeemPoints) : [];
  }

  /** ยอดจากค่าที่เลือกอยู่ (ถ้าล็อกแล้ว = ค่าที่บันทึกไว้) */
  get q(): DraftQuote | null {
    const b = this.booking, v = this.promoView;
    if (!b) return null;
    if (!v || !this.editable) {
      const a = v?.applied;
      const net = this.store.net(b);
      return {
        base: b.basePrice, promoDiscount: Number(a?.promoDiscount ?? 0), pointsUsed: a?.pointsRedeemed ?? 0,
        pointsDiscount: Number(a?.pointsDiscount ?? 0), net, deposit: this.store.deposit(b), earnPoints: a?.pointsToEarn ?? 0
      };
    }
    const promoDiscount = Number(this.draftPromo?.discountAmount ?? 0);
    const afterPromo = b.basePrice - promoDiscount;
    const pointsDiscount = Math.min(this.round2(this.draftPoints * Number(this.rule?.pointValue ?? 0)), afterPromo);
    const net = this.round2(afterPromo - pointsDiscount);
    const r = this.rule;
    return {
      base: b.basePrice, promoDiscount, pointsUsed: this.draftPoints, pointsDiscount, net, deposit: Math.ceil(net / 2),
      earnPoints: r ? Math.floor(net / r.spendingAmount) * r.pointsEarned : 0
    };
  }

  /** เลือกโปรโมชั่น/แต้มต่างจากที่บันทึกไว้ (ยังไม่ได้กด "ใช้ส่วนลดนี้") */
  get dirty(): boolean {
    const a = this.promoView?.applied;
    return this.editable && !!a && (this.draftPromoId !== (a.promotionId ?? '') || this.draftPoints !== a.pointsRedeemed);
  }

  /** ยอดที่ต้องโอนจริง — ใช้ตัวเลขจาก backend (ระบบตรวจสลิปเทียบกับยอดนี้) */
  get amountDue(): number {
    return this.booking ? this.store.amountDue(this.booking, this.payType) : 0;
  }

  /** งวดที่ backend อนุญาตให้ชำระตอนนี้ */
  get allowedTypes(): PaymentType[] {
    return this.booking?.server?.allowedTypes ?? ['DEPOSIT', 'FULL'];
  }

  ngOnChanges(): void {
    this.payType = this.allowedTypes[0] ?? 'DEPOSIT';
    this.submitError = '';
    this.resetForm();
    void this.loadPromo();
  }

  /** โหลดโปรโมชั่นที่ใช้ได้ แต้มคงเหลือ และส่วนลดที่บันทึกไว้ของการจองนี้ */
  async loadPromo(): Promise<void> {
    const b = this.booking;
    const request = ++this.promoRequest;
    this.promoView = null;
    this.extraPromos = [];
    this.promoError = '';
    this.applyMsg = this.codeMsg = this.pointsMsg = null;
    this.codeInput = '';
    if (!b) return;
    this.promoLoading = true;
    try {
      const view = await this.promoApi.bookingPromo(b.id);
      if (request !== this.promoRequest) return;
      this.promoView = view;
      this.resetDraft();
    } catch (e) {
      if (request === this.promoRequest) this.promoError = apiErrorMessage(e, 'โหลดโปรโมชั่นและแต้มสะสมไม่สำเร็จ');
    } finally {
      if (request === this.promoRequest) this.promoLoading = false;
      this.cdr.markForCheck();
    }
  }

  promoLabel(p: BookingPromotion): string {
    if (!p.eligible) return `${p.code} — ${p.promotionName} (ใช้ไม่ได้: ${p.ineligibleReason ?? 'ไม่ตรงเงื่อนไข'})`;
    return `${p.code} — ${p.promotionName} (${discountText(p)} • -฿${Number(p.discountAmount).toLocaleString()})`;
  }

  changePromo(id: string): void {
    this.draftPromoId = id;
    this.applyMsg = null;
    // ยอดหลังหักโปรเปลี่ยน → แต้มที่เลือกไว้อาจเกินยอด ให้ลดลงเหลือเท่าที่ใช้ได้
    if (this.draftPoints > this.maxPoints) {
      this.draftPoints = this.maxPoints >= (this.rule?.minRedeemPoints ?? 0) ? this.maxPoints : 0;
      this.pointsInput = this.draftPoints || null;
      this.pointsMsg = { tone: 'ok', text: `ปรับแต้มที่ใช้เหลือ ${this.draftPoints.toLocaleString()} แต้ม ให้ไม่เกินยอดหลังหักโปรโมชั่น` };
    }
  }

  /** ตรวจโค้ดที่ลูกค้ากรอกกับ backend แล้วเลือกให้ถ้าใช้ได้ */
  async checkCode(): Promise<void> {
    const b = this.booking, code = this.codeInput.trim();
    if (!b || !code || this.checkingCode) return;
    this.checkingCode = true;
    try {
      const res = await this.promoApi.validateCode(b.id, code);
      if (res.valid && res.promo) {
        if (!this.promos.some(p => p.promotionId === res.promo!.promotionId)) this.extraPromos = [...this.extraPromos, res.promo];
        this.changePromo(res.promo.promotionId);
        this.codeMsg = { tone: 'ok', text: res.message };
        this.codeInput = '';
      } else {
        this.codeMsg = { tone: 'err', text: res.message };
      }
    } catch (e) {
      this.codeMsg = { tone: 'err', text: apiErrorMessage(e, 'ตรวจโค้ดไม่สำเร็จ') };
    } finally {
      this.checkingCode = false;
      this.cdr.markForCheck();
    }
  }

  quickPointsUse(points: number): void {
    this.pointsInput = points || null;
    this.applyPoints();
  }

  applyPoints(): void {
    const pts = this.pointsInput ?? 0;
    const error = this.pointsError(pts);
    if (error) {
      this.pointsMsg = { tone: 'err', text: error };
      return; // คงค่าที่เลือกไว้ก่อนหน้า
    }
    this.draftPoints = pts;
    this.applyMsg = null;
    this.pointsMsg = pts
      ? { tone: 'ok', text: `เลือกใช้ ${pts.toLocaleString()} แต้ม (ลด ฿${this.round2(pts * Number(this.rule?.pointValue ?? 0)).toLocaleString()}) — กด “ใช้ส่วนลดนี้” เพื่อบันทึก` }
      : null;
  }

  private pointsError(pts: number): string {
    const r = this.rule;
    if (!Number.isInteger(pts) || pts < 0) return 'กรุณาระบุจำนวนแต้มเป็นจำนวนเต็มบวก';
    if (!pts) return '';
    if (!r) return 'ยังไม่มีกติกาแต้มสะสมที่เปิดใช้งาน จึงใช้แต้มไม่ได้';
    if (pts < r.minRedeemPoints) return `ต้องใช้แต้มอย่างน้อย ${r.minRedeemPoints.toLocaleString()} แต้ม`;
    if (pts > this.pointsAvailable) return `แต้มสะสมไม่เพียงพอ (คุณมีแต้มคงเหลือ ${this.pointsAvailable.toLocaleString()} แต้ม)`;
    if (pts > r.maxRedeemPoints) return `ใช้ได้สูงสุด ${r.maxRedeemPoints.toLocaleString()} แต้มต่อการจอง`;
    if (pts > this.maxPoints) return `ใช้ได้สูงสุด ${this.maxPoints.toLocaleString()} แต้มสำหรับยอดนี้`;
    return '';
  }

  /** บันทึกโปรโมชั่นและแต้มที่เลือกกับการจอง — backend คำนวณยอดใหม่ และกันแต้มไว้ให้การจองนี้ */
  async applyDiscount(): Promise<void> {
    const b = this.booking;
    if (!b || !this.editable || this.applying) return;
    this.applying = true;
    this.applyMsg = null;
    try {
      this.promoView = await this.promoApi.applyDiscount(b.id, this.draftPromoId || null, this.draftPoints);
      this.resetDraft();
      await this.store.load();
      this.payType = this.allowedTypes.includes(this.payType) ? this.payType : this.allowedTypes[0] ?? 'DEPOSIT';
      this.applyMsg = { tone: 'ok', text: `บันทึกส่วนลดแล้ว — ยอดสุทธิใหม่ ฿${this.store.net(this.store.find(b.id) ?? b).toLocaleString()}` };
    } catch (e) {
      this.applyMsg = { tone: 'err', text: apiErrorMessage(e, 'บันทึกส่วนลดไม่สำเร็จ') };
    } finally {
      this.applying = false;
      this.cdr.markForCheck();
    }
  }

  /** ยกเลิกค่าที่เลือก กลับไปใช้ค่าที่บันทึกไว้ */
  resetDraft(): void {
    const a = this.promoView?.applied;
    this.draftPromoId = a?.promotionId ?? '';
    this.draftPoints = a?.pointsRedeemed ?? 0;
    this.pointsInput = this.draftPoints || null;
    this.pointsMsg = null;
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
    if (this.dirty) {
      this.submitError = 'คุณเปลี่ยนโปรโมชั่นหรือแต้มแต่ยังไม่ได้บันทึก — กด “ใช้ส่วนลดนี้” หรือ “ยกเลิกการเปลี่ยน” ก่อนส่งสลิป';
      return;
    }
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
      this.resetForm();
      void this.loadPromo(); // ส่งสลิปแล้ว ส่วนลดถูกล็อก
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

  private resetForm(): void {
    this.clearPreview();
    this.slipFile = null;
    this.slipError = '';
    this.paidDate = '';
    this.paidTime = '';
    this.note = '';
  }

  private round2(n: number): number {
    return Math.round(n * 100) / 100;
  }

  private clearPreview(): void {
    if (this.slipPreview) URL.revokeObjectURL(this.slipPreview);
    this.slipPreview = '';
  }
}
