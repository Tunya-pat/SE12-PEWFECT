import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { FinanceStore } from '../../finance-shared/finance.store';
import { ConfirmationSource, PaymentStatus, PaymentType, ReviewStatus, VerificationStatus } from '../../finance-shared/finance.model';
import { BookingStatus } from '../../../mock/booking-system.mock';
import { localIso } from '../../../core/api/api-error';
import { MOCK_SHOP_ID, MOCK_USERS, userName } from '../../../mock/mock-user';

/** สถานะการชำระเงินที่ผู้แทนร้านค้าเห็น (ย่อจากสถานะของ S5 — backend เป็นคนย่อ) */
export type ShopPayStatus = 'PENDING' | 'PENDING_REVIEW' | 'CONFIRMED' | 'REJECTED';

export const SHOP_PAY_STATUS_TEXT: Record<ShopPayStatus, string> = {
  PENDING: 'รอชำระเงิน',
  PENDING_REVIEW: 'รอตรวจสอบเพิ่มเติม',
  CONFIRMED: 'ยืนยันการชำระแล้ว',
  REJECTED: 'ไม่ผ่านการตรวจสอบ'
};

/** สลิปล่าสุดของงวด — ร้านค้าเห็นเฉพาะผลการตรวจ ไม่เห็นไฟล์สลิป */
export interface ShopProof {
  attemptNo: number;
  submittedAt: string;
  verificationStatus?: VerificationStatus;
  reviewStatus: ReviewStatus;
  failureReason?: string;
  rejectionReason?: string;
}

export interface ShopPayment {
  paymentId: string;
  paymentType: PaymentType;
  amount: number;
  status: PaymentStatus;
  confirmationSource?: ConfirmationSource;
  confirmedAt?: string;
  attemptCount: number;
  latestProof?: ShopProof;
  /** รวมเข้ารอบโอนให้ร้านแล้ว */
  paidOutToShop: boolean;
}

/** สถานะของงวดใดงวดหนึ่ง (มัดจำ หรือ ยอดคงเหลือ) */
export interface PaymentPart {
  amount: number;
  status: ShopPayStatus;
  payment?: ShopPayment;
  /** true เมื่องวดนี้ถูกชำระรวมไปกับการจ่ายเต็มจำนวน (FULL) */
  viaFull: boolean;
}

/** ข้อมูลการจอง (มาจาก Booking System ผ่าน backend) */
export interface ShopBookingInfo {
  bookingId: string;
  customerName: string;
  customerPhone: string;
  petName: string;
  petBreed: string;
  service: string;
  appointmentAt: string;
  bookingStatus: BookingStatus;
  totalAmount: number;
  discount: number;
  promoCode?: string;
  finalAmount: number;
}

export interface BookingPaymentView {
  booking: ShopBookingInfo;
  deposit: PaymentPart;
  balance: PaymentPart;
  overall: ShopPayStatus;
  /** ชำระมัดจำแล้วแต่ยังเหลือยอดคงเหลือ — ห้ามถือว่าชำระครบ */
  partiallyPaid: boolean;
  paidAmount: number;
  outstandingAmount: number;
  lastConfirmedAt?: string;
}

// ----- รูปแบบข้อมูลจาก backend: GET /api/shops/{shopId}/booking-payments -----

interface ShopBookingDto {
  bookingId: string; customerName: string; customerPhone: string; petName: string; petBreed: string; serviceName: string;
  appointmentAt: string; bookingStatus: BookingStatus; totalAmount: number; discount: number; netAmount: number;
}
interface ShopPartDto { amount: number; status: ShopPayStatus; viaFull: boolean; payment: ShopPayment | null; }
interface ShopBookingPaymentDto {
  booking: ShopBookingDto; deposit: ShopPartDto; balance: ShopPartDto; overall: ShopPayStatus;
  partiallyPaid: boolean; paidAmount: number; outstandingAmount: number; lastConfirmedAt?: string;
}
interface ShopBookingPaymentListDto {
  shop: { shopId: string; name: string }; counts: Partial<Record<ShopPayStatus, number>>; total: number; items: ShopBookingPaymentDto[];
}

function toPayment(p: ShopPayment | null): ShopPayment | undefined {
  if (!p) return undefined;
  return {
    ...p, amount: Number(p.amount), confirmedAt: localIso(p.confirmedAt),
    latestProof: p.latestProof ? { ...p.latestProof, submittedAt: localIso(p.latestProof.submittedAt)! } : undefined
  };
}

function toPart(p: ShopPartDto): PaymentPart {
  return { amount: Number(p.amount), status: p.status, viaFull: p.viaFull, payment: toPayment(p.payment) };
}

function toView(d: ShopBookingPaymentDto): BookingPaymentView {
  const b = d.booking;
  return {
    booking: {
      bookingId: b.bookingId, customerName: b.customerName, customerPhone: b.customerPhone, petName: b.petName, petBreed: b.petBreed,
      service: b.serviceName, appointmentAt: b.appointmentAt, bookingStatus: b.bookingStatus,
      totalAmount: Number(b.totalAmount), discount: Number(b.discount), finalAmount: Number(b.netAmount)
    },
    deposit: toPart(d.deposit), balance: toPart(d.balance), overall: d.overall, partiallyPaid: d.partiallyPaid,
    paidAmount: Number(d.paidAmount), outstandingAmount: Number(d.outstandingAmount), lastConfirmedAt: localIso(d.lastConfirmedAt)
  };
}

/**
 * สถานะการชำระเงินของการจองในร้าน สำหรับผู้แทนร้านค้า (อ่านอย่างเดียว)
 * backend ตรวจสิทธิ์ว่าผู้ใช้เป็นผู้แทนของร้านนั้นจริง (ไม่เชื่อ shopId จากหน้าเว็บอย่างเดียว)
 */
@Injectable({ providedIn: 'root' })
export class ShopPaymentService {
  private readonly http = inject(HttpClient);
  private readonly finance = inject(FinanceStore);

  /** ผู้แทนร้านค้าที่ล็อกอินอยู่ (⚠️ MOCK — แทนระบบ Login) */
  readonly representative = { id: MOCK_USERS.shop, name: userName(MOCK_USERS.shop), shopId: MOCK_SHOP_ID };

  get shop() {
    return this.finance.shop(this.representative.shopId);
  }

  async load(shopId: string): Promise<BookingPaymentView[]> {
    const res = await firstValueFrom(this.http.get<ShopBookingPaymentListDto>(
      `/api/shops/${encodeURIComponent(shopId)}/booking-payments`, { params: new HttpParams() }));
    return res.items.map(toView);
  }

  latestProof(p?: ShopPayment): ShopProof | undefined {
    return p?.latestProof;
  }
}
