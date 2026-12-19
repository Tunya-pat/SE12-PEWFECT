import { inject, Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Booking, Payment, PaymentStatus, PaymentType, ServerPaymentSummary } from './booking.model';
import { apiErrorMessage, localIso } from '../../../core/api/api-error';
import { MOCK_USERS, userName } from '../../../mock/mock-user';

export interface SlipSubmission {
  type: PaymentType;
  slip: File;
  paidAt?: string;
  note?: string;
}

// ----- รูปแบบข้อมูลจาก backend: GET /api/bookings/mine/payments -----

interface ProofDto {
  proofId: string; attemptNo: number; slipUrl: string; submittedAt: string; transferredAt?: string; note?: string;
  reviewStatus: 'NOT_REQUIRED' | 'PENDING' | 'APPROVED' | 'REJECTED'; rejectionReason?: string; reviewedAt?: string;
  verificationStatus?: string; verifiedAt?: string; failureReason?: string;
}
interface PaymentDto {
  paymentId: string; paymentType: PaymentType; amount: number;
  status: 'PENDING' | 'PENDING_REVIEW' | 'CONFIRMED' | 'REJECTED'; confirmedAt?: string; createdAt: string; proofs: ProofDto[];
}
interface SummaryDto {
  netAmount: number; depositAmount: number; paidAmount: number; outstandingAmount: number;
  stage: ServerPaymentSummary['stage']; allowedTypes: PaymentType[]; canSubmit: boolean; cannotSubmitReason?: string;
  bookingStatus: string; payments: PaymentDto[];
}
interface CustomerBookingDto {
  bookingId: string; shopId: string; shopName: string; serviceName: string; petName: string; petBreed: string;
  appointmentAt: string; totalPrice: number; discountAmount: number; payment: SummaryDto;
}

/** สลิปแต่ละครั้งของทุกงวด → รายการ "การส่งสลิป" ที่หน้าลูกค้าใช้ */
function toSubmissions(payments: PaymentDto[]): Payment[] {
  return payments.flatMap(p => p.proofs.map((proof, i): Payment => {
    const latest = i === p.proofs.length - 1;
    const status: Payment['status'] =
      proof.reviewStatus === 'REJECTED' || (latest && p.status === 'REJECTED') ? 'REJECTED'
      : latest && p.status === 'CONFIRMED' ? 'CONFIRMED'
      : 'PENDING';
    return {
      id: proof.proofId, paymentId: p.paymentId, attemptNo: proof.attemptNo, type: p.paymentType, amount: Number(p.amount), status,
      channel: 'โอนผ่านธนาคาร / PromptPay', slipName: `สลิปครั้งที่ ${proof.attemptNo}`, slipUrl: proof.slipUrl,
      paidAt: proof.transferredAt, submittedAt: localIso(proof.submittedAt)!, note: proof.note,
      rejectReason: status === 'REJECTED' ? proof.rejectionReason || proof.failureReason || undefined : undefined,
      reviewedAt: localIso(status === 'CONFIRMED' ? p.confirmedAt ?? proof.reviewedAt : proof.reviewedAt ?? proof.verifiedAt)
    };
  })).sort((a, b) => a.submittedAt.localeCompare(b.submittedAt));
}

/** สถานะที่ลูกค้าเห็น (ย่อจากงวดการชำระของ backend) */
function customerStatus(s: SummaryDto, submissions: Payment[]): PaymentStatus {
  if (s.stage === 'FULLY_PAID') return 'CONFIRMED';
  if (s.payments.some(p => p.status === 'PENDING' || p.status === 'PENDING_REVIEW')) return 'PENDING';
  const last = submissions[submissions.length - 1];
  if (last?.status === 'REJECTED') return 'REJECTED';
  // ยืนยันมัดจำแล้ว เหลือยอดคงเหลือ → ถือว่างวดล่าสุดยืนยันแล้ว (ยังส่งสลิปยอดคงเหลือได้)
  if (s.stage === 'AWAITING_BALANCE') return 'CONFIRMED';
  return 'WAIT_PAY';
}

function bookingStatusText(d: CustomerBookingDto): string {
  if (d.payment.bookingStatus === 'CANCELLED') return 'ยกเลิกแล้ว';
  if (d.payment.stage === 'FULLY_PAID') return 'ยืนยันคิวแล้ว • ชำระครบ';
  if (d.payment.stage === 'AWAITING_BALANCE') return 'ยืนยันคิวแล้ว • รอชำระส่วนที่เหลือ';
  return 'รอชำระเงินเพื่อยืนยันคิว';
}

/**
 * แหล่งข้อมูลการจองของลูกค้าที่ทุกหน้าย่อยใช้ร่วมกัน
 * การจองและยอดที่ต้องชำระมาจาก backend (GET /api/bookings/mine/payments)
 * ยอดสุทธิหักโปรโมชั่นและแต้มสะสม (S6) แล้วคำนวณที่ backend — เลือกโปรโมชั่น/แต้มผ่าน PromotionApi
 */
@Injectable({ providedIn: 'root' })
export class BookingStore {
  private readonly http = inject(HttpClient);

  readonly customerName = userName(MOCK_USERS.customer);
  readonly bank = {
    name: 'ธนาคารกสิกรไทย (KBank)',
    account: '123-4-56789-0',
    owner: 'บจก. พอว์เฟคท์ เพ็ท แคร์ (Pawfect)'
  };

  private readonly _bookings = signal<Booking[]>([]);
  readonly loading = signal(false);
  readonly loaded = signal(false);
  readonly error = signal('');

  get bookings(): Booking[] { return this._bookings(); }

  /** โหลดการจองของลูกค้าที่ login อยู่พร้อมสถานะการชำระเงิน */
  async load(): Promise<void> {
    this.loading.set(true);
    try {
      const list = await firstValueFrom(this.http.get<CustomerBookingDto[]>('/api/bookings/mine/payments'));
      this._bookings.set(list.map(d => this.toBooking(d)));
      this.error.set('');
      this.loaded.set(true);
    } catch (e) {
      this.error.set(apiErrorMessage(e, 'โหลดรายการจองไม่สำเร็จ'));
    } finally {
      this.loading.set(false);
    }
  }

  private toBooking(d: CustomerBookingDto): Booking {
    const s = d.payment;
    const payments = toSubmissions(s.payments);
    const base = Number(d.totalPrice);
    const at = d.appointmentAt;
    const serviceType = /ฝากเลี้ยง|Suite|คืน/.test(d.serviceName) ? 'BOARDING' : 'GROOMING';
    return {
      id: d.bookingId, shop: d.shopName, serviceType, service: d.serviceName, petName: d.petName, petBreed: d.petBreed,
      date: at.slice(0, 10), time: at.slice(11, 16), bookingStatus: bookingStatusText(d), basePrice: base,
      paymentStatus: customerStatus(s, payments), payments,
      cancelled: s.bookingStatus === 'CANCELLED',
      server: {
        net: Number(s.netAmount), deposit: Number(s.depositAmount), paid: Number(s.paidAmount), outstanding: Number(s.outstandingAmount),
        stage: s.stage, allowedTypes: s.allowedTypes, canSubmit: s.canSubmit, cannotSubmitReason: s.cannotSubmitReason
      }
    };
  }

  find(id: string): Booking | undefined {
    return this.bookings.find(b => b.id === id);
  }

  /** รายการที่ยังส่งสลิปได้ */
  get payable(): Booking[] {
    return this.bookings.filter(b => this.isPayable(b));
  }

  /** backend เป็นคนบอกว่าส่งสลิปได้ไหม (เช่น ไม่ได้ถ้ามีสลิปรอตรวจ ชำระครบแล้ว หรือการจองถูกยกเลิก) */
  isPayable(b: Booking): boolean {
    return b.server ? b.server.canSubmit : b.paymentStatus === 'WAIT_PAY' || b.paymentStatus === 'REJECTED';
  }

  /** ยอดสุทธิ (จาก backend) */
  net(b: Booking): number {
    return b.server?.net ?? b.basePrice;
  }

  /** ยอดมัดจำ 50% (จาก backend) */
  deposit(b: Booking): number {
    return b.server?.deposit ?? Math.ceil(this.net(b) / 2);
  }

  balance(b: Booking): number {
    return this.net(b) - this.deposit(b);
  }

  /** ยอดที่ต้องโอนสำหรับงวดนี้ (ตามกติกาของ backend) */
  amountDue(b: Booking, type: PaymentType): number {
    if (type === 'DEPOSIT') return this.deposit(b);
    if (type === 'BALANCE') return b.server?.outstanding ?? this.balance(b);
    return b.server?.outstanding ?? this.net(b);
  }

  latestPayment(b: Booking): Payment | undefined {
    return b.payments[b.payments.length - 1];
  }

  /** ส่งสลิปไป backend (multipart) แล้วโหลดรายการจองใหม่ */
  async submitSlip(b: Booking, input: SlipSubmission): Promise<void> {
    const form = new FormData();
    form.append('paymentType', input.type);
    form.append('slip', input.slip);
    if (input.paidAt) form.append('transferredAt', input.paidAt);
    if (input.note) form.append('note', input.note);
    await firstValueFrom(this.http.post(`/api/bookings/${encodeURIComponent(b.id)}/payments`, form));
    await this.load();
  }

  /** รูปสลิปที่เคยส่ง (โหลดผ่าน HttpClient เพื่อแนบ header ผู้ใช้) */
  slipBlob(url: string): Promise<Blob> {
    return firstValueFrom(this.http.get(url, { responseType: 'blob' }));
  }

  /** การชำระเงินที่ยืนยันแล้วทั้งหมด เรียงจากล่าสุด (ใช้ในหน้าประวัติ) */
  confirmedPayments(): { booking: Booking; payment: Payment }[] {
    return this.bookings
      .flatMap(booking => booking.payments
        .filter(payment => payment.status === 'CONFIRMED')
        .map(payment => ({ booking, payment })))
      .sort((a, b) => (b.payment.reviewedAt ?? b.payment.submittedAt).localeCompare(a.payment.reviewedAt ?? a.payment.submittedAt));
  }
}
