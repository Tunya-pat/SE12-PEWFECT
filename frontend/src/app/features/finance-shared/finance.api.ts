import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import {
  ConfirmationSource, PaymentStatus, PaymentType, PayoutFrequency, PayoutStatus, ReviewStatus, VerificationStatus
} from './finance.model';

/**
 * เรียก API ฝั่งการเงิน (S5) ของ backend — ชนิดข้อมูลตรงกับ DTO ใน backend
 * เวลาแบบ Instant (createdAt, submittedAt, ...) เป็น UTC ส่วน LocalDateTime (paidAt, nextPayoutDate) เป็นเวลาไทย
 */

export interface PageResponse<T> { items: T[]; page: number; size: number; total: number; }

// ---------- ตรวจสอบการชำระเงิน (Admin) ----------

export interface AdminPaymentRow {
  paymentId: string;
  bookingId: string;
  customerId: string;
  customerName: string;
  shopId: string;
  bookingSummary: string;
  paymentType: PaymentType;
  amount: number;
  status: PaymentStatus;
  confirmationSource?: ConfirmationSource;
  latestSubmittedAt?: string;
  latestVerificationStatus?: VerificationStatus;
  latestReviewStatus?: ReviewStatus;
  attempts: number;
}

export interface VerificationResultDto {
  amount?: number;
  destinationAccount?: string;
  destinationVerified?: boolean;
  [key: string]: unknown;
}

export interface AdminProof {
  proofId: string;
  attemptNo: number;
  slipUrl: string;
  submittedAt: string;
  transferredAt?: string;
  note?: string;
  verificationStatus?: VerificationStatus;
  verificationProvider?: string;
  transactionReference?: string;
  verifiedAt?: string;
  verificationResult?: VerificationResultDto;
  failureReason?: string;
  reviewStatus: ReviewStatus;
  reviewedBy?: string;
  reviewedAt?: string;
  rejectionReason?: string;
  adminEvidence?: string;
  adminNotes?: string;
}

export interface AdminPaymentDetail {
  summary: AdminPaymentRow;
  appointmentAt?: string;
  bookingNetAmount?: number;
  confirmedBy?: string;
  confirmedAt?: string;
  createdAt: string;
  updatedAt: string;
  canDecide: boolean;
  proofs: AdminProof[];
}

export interface ReviewStats { pendingReview: number; problems: number; reviewedToday: number; confirmedByAdminToday: number; }

// ---------- รอบจ่ายเงินร้านค้า ----------

export interface CandidatePayment {
  paymentId: string; bookingId: string; paymentType: PaymentType; confirmedAt: string;
  amount: number; feeAmount: number; netAmount: number;
}

export interface ShopCandidate {
  shopId: string; shopName: string; bankAccountReady: boolean; paymentCount: number;
  grossAmount: number; feeAmount: number; netAmount: number; payments: CandidatePayment[];
}

export interface CandidatesResponse {
  periodStart: string; periodEnd: string; feePolicyId: string; feeRate: number;
  grossAmount: number; feeAmount: number; netAmount: number; shops: ShopCandidate[];
}

export interface PayoutRow {
  payoutId: string; shopId: string; shopName: string; periodStart: string; periodEnd: string; itemCount: number;
  grossAmount: number; feeRateSnapshot: number; feeAmount: number; netAmount: number; status: PayoutStatus;
  transferReference?: string; paidAt?: string; failureReason?: string; createdAt: string; updatedAt: string;
}

export interface BankAccount { bankName?: string; accountNo?: string; accountMasked: string; accountName?: string; }

export interface PayoutItemDto {
  payoutItemId: string; paymentId: string; bookingId: string; paymentType: PaymentType; confirmedAt: string;
  amountIncluded: number; feeAmount: number; netAmount: number; status: 'INCLUDED' | 'PAID';
}

export interface PayoutDetail {
  summary: PayoutRow; scheduleId: string; feePolicyId: string; bankAccount: BankAccount;
  transferProofUrl?: string; transferProofContentType?: string; transferNote?: string;
  preparedBy?: string; processedBy?: string; canRecordTransfer: boolean; canMarkFailed: boolean;
  items: PayoutItemDto[];
}

export interface PrepareResponse { created: PayoutDetail[]; skipped: { shopId: string; reason: string }[]; }

// ---------- นโยบาย ----------

export type PolicyState = 'ACTIVE' | 'SCHEDULED' | 'ENDED' | 'CANCELLED';

export interface FeePolicyDto {
  feePolicyId: string; feeRate: number; effectiveDate: string; isActive: boolean; state: PolicyState;
  note?: string; updatedBy: string; createdAt: string; updatedAt: string;
}

export interface PayoutScheduleDto {
  scheduleId: string; frequency: PayoutFrequency; payoutDay: number | null; payoutTime: string; note?: string;
  nextPayoutDate: string; isActive: boolean; updatedBy: string; createdAt: string; updatedAt: string;
}

@Injectable({ providedIn: 'root' })
export class FinanceApi {
  private readonly http = inject(HttpClient);

  private params(values: Record<string, string | number | undefined | null>): HttpParams {
    let p = new HttpParams();
    for (const [k, v] of Object.entries(values)) if (v !== undefined && v !== null && v !== '') p = p.set(k, String(v));
    return p;
  }

  // ----- ตรวจสอบการชำระเงิน -----

  adminPayments(q: { status?: string; type?: string; q?: string; page?: number; size?: number } = {}) {
    return firstValueFrom(this.http.get<PageResponse<AdminPaymentRow>>('/api/admin/payments', { params: this.params({ size: 100, ...q }) }));
  }
  /** รายการชำระเงินทั้งหมดตามสถานะ (โหลดทุกหน้า) */
  async allAdminPayments(status?: string): Promise<AdminPaymentRow[]> {
    const rows: AdminPaymentRow[] = [];
    for (let page = 0; ; page++) {
      const res = await this.adminPayments({ status, page, size: 100 });
      rows.push(...res.items);
      if (rows.length >= res.total || !res.items.length) return rows;
    }
  }
  reviewStats() { return firstValueFrom(this.http.get<ReviewStats>('/api/admin/payments/stats')); }
  adminPayment(id: string) { return firstValueFrom(this.http.get<AdminPaymentDetail>(`/api/admin/payments/${id}`)); }
  confirmPayment(id: string, body: { evidence: string; notes?: string }) {
    return firstValueFrom(this.http.post<AdminPaymentDetail>(`/api/admin/payments/${id}/confirm`, body));
  }
  rejectPayment(id: string, body: { reason: string; notes?: string }) {
    return firstValueFrom(this.http.post<AdminPaymentDetail>(`/api/admin/payments/${id}/reject`, body));
  }

  /** ไฟล์ (สลิป/หลักฐานการโอน) ต้องโหลดผ่าน HttpClient เพื่อแนบ header ผู้ใช้ แล้วแสดงด้วย object URL */
  blob(url: string) { return firstValueFrom(this.http.get(url, { responseType: 'blob' })); }

  // ----- รอบจ่ายเงิน -----

  candidates(periodStart: string, periodEnd: string) {
    return firstValueFrom(this.http.get<CandidatesResponse>('/api/payouts/candidates', { params: this.params({ periodStart, periodEnd }) }));
  }
  prepare(periodStart: string, periodEnd: string, shopIds?: string[]) {
    return firstValueFrom(this.http.post<PrepareResponse>('/api/payouts/prepare', { periodStart, periodEnd, shopIds }));
  }
  /** รายการจ่ายเงินทั้งหมด (โหลดทุกหน้า) */
  async allPayouts(q: { status?: string; shopId?: string } = {}): Promise<PayoutRow[]> {
    const rows: PayoutRow[] = [];
    for (let page = 0; ; page++) {
      const res = await firstValueFrom(this.http.get<PageResponse<PayoutRow>>('/api/payouts', { params: this.params({ ...q, page, size: 100 }) }));
      rows.push(...res.items);
      if (rows.length >= res.total || !res.items.length) return rows;
    }
  }
  payout(id: string) { return firstValueFrom(this.http.get<PayoutDetail>(`/api/payouts/${id}`)); }
  recordTransfer(id: string, input: { reference: string; proof: File; paidAt?: string; note?: string }) {
    const form = new FormData();
    form.append('reference', input.reference);
    form.append('proof', input.proof);
    if (input.paidAt) form.append('paidAt', input.paidAt);
    if (input.note) form.append('note', input.note);
    return firstValueFrom(this.http.post<PayoutDetail>(`/api/payouts/${id}/transfer`, form));
  }
  markFailed(id: string, reason: string) {
    return firstValueFrom(this.http.post<PayoutDetail>(`/api/payouts/${id}/fail`, { reason }));
  }

  // ----- นโยบาย -----

  feePolicies() { return firstValueFrom(this.http.get<FeePolicyDto[]>('/api/fee-policies')); }
  currentFeePolicy() { return firstValueFrom(this.http.get<FeePolicyDto>('/api/fee-policies/current')); }
  createFeePolicy(body: { feeRate: number; effectiveDate: string; note?: string }) {
    return firstValueFrom(this.http.post<FeePolicyDto>('/api/fee-policies', body));
  }
  activeSchedule() { return firstValueFrom(this.http.get<PayoutScheduleDto>('/api/payout-schedules/active')); }
  schedules() { return firstValueFrom(this.http.get<PayoutScheduleDto[]>('/api/payout-schedules')); }
  changeSchedule(body: { frequency: PayoutFrequency; payoutDay?: number | null; payoutTime: string; note?: string }) {
    return firstValueFrom(this.http.put<PayoutScheduleDto>('/api/payout-schedules/active', body));
  }
}
