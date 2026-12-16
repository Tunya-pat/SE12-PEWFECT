import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/**
 * เรียก API ระบบโปรโมชั่นและแต้มสะสม (S6) ของ backend — ชนิดข้อมูลตรงกับ DTO ใน backend (package promotion)
 * วันที่แบบ LocalDate เป็น 'YYYY-MM-DD' ส่วน LocalDateTime เป็นเวลาไทย 'YYYY-MM-DDTHH:mm:ss'
 */

export type DiscountType = 'PERCENT' | 'FIXED';
export type PromotionStatus = 'ACTIVE' | 'INACTIVE';
export type ApprovalStatus = 'PENDING' | 'APPROVED' | 'REJECTED';
export type ReviewVerdict = 'SUITABLE' | 'REVIEW' | 'NOT_SUITABLE';
export type CheckResult = 'PASS' | 'WARN' | 'FAIL';
export type ReviewAction = 'SUBMITTED' | 'RESUBMITTED' | 'AUTO_APPROVED' | 'APPROVED' | 'REJECTED';
export type LoyaltyRuleStatus = 'ACTIVE' | 'INACTIVE' | 'ENDED';
/** EARN = ได้แต้มเมื่อชำระครบ, REDEEM = ใช้แต้มลดราคา, REFUND = คืนแต้มที่ใช้เมื่อการจองถูกยกเลิก */
export type TransactionType = 'EARN' | 'REDEEM' | 'REFUND';

export interface ReviewLog { action: ReviewAction; by: string; at: string; note?: string; }

export interface Promotion {
  promotionId: string;
  code: string;
  promotionName: string;
  description?: string;
  discountType: DiscountType;
  discountValue: number;
  minSpend: number;
  maxDiscount?: number | null;
  eligibleServiceIds: string[];
  startDate: string;
  endDate: string;
  status: PromotionStatus;
  usageLimit?: number | null;
  usedCount: number;
  shopId: string;
  approvalStatus: ApprovalStatus;
  reviewNote?: string;
  reviewedBy?: string;
  reviewedAt?: string;
  reviewHistory: ReviewLog[];
}

export interface PromotionRequest {
  code: string;
  promotionName: string;
  description: string;
  discountType: DiscountType;
  discountValue: number;
  minSpend: number;
  maxDiscount: number | null;
  eligibleServiceIds: string[];
  startDate: string;
  endDate: string;
  status: PromotionStatus;
  usageLimit: number | null;
}

export interface CatalogService { serviceId: string; serviceName: string; }
export interface ShopServices { shopId: string; shopName: string; services: CatalogService[]; }

export interface ReviewCheck { key: string; criterion: string; expected: string; actual: string; result: CheckResult; note?: string; }
export interface PromotionPrecheck { verdict: ReviewVerdict; checks: ReviewCheck[]; autoApprove: boolean; message: string; }

/** releasedAt = การจองถูกยกเลิก คืนสิทธิ์แล้ว (ไม่นับเป็นการใช้งาน) */
export interface UsageRecord { usageId: string; bookingId: string; customerName: string; discountAmount: number; usedAt: string; releasedAt?: string | null; }
export interface PromotionReview {
  promotion: Promotion;
  shopName: string;
  serviceNames: string[];
  verdict: ReviewVerdict;
  checks: ReviewCheck[];
  usageCount: number;
  totalDiscount: number;
  usages: UsageRecord[];
}

export interface LoyaltyRule {
  ruleId: string;
  spendingAmount: number;
  pointsEarned: number;
  pointValue: number;
  minRedeemPoints: number;
  maxRedeemPoints: number;
  effectiveDate: string;
  editedBy: string;
  status: LoyaltyRuleStatus;
  createdAt: string;
}
export type LoyaltyRuleRequest = Omit<LoyaltyRule, 'ruleId' | 'editedBy' | 'createdAt'>;
export interface LoyaltyRuleView { rule: LoyaltyRule; earnCount: number; redeemCount: number; }

export interface PointHistory { pointTransactionId: string; points: number; transactionType: TransactionType; bookingId: string; createdAt: string; }
export interface MyPoints { customerId: string; pointsBalance: number; rule: LoyaltyRule | null; history: PointHistory[]; }

// ---------- หน้าชำระเงินลูกค้า ----------

export interface BookingPromotion {
  promotionId: string;
  code: string;
  promotionName: string;
  description?: string;
  discountType: DiscountType;
  discountValue: number;
  minSpend: number;
  maxDiscount?: number | null;
  serviceNames: string[];
  endDate: string;
  eligible: boolean;
  ineligibleReason?: string;
  discountAmount: number;
}

export interface AppliedDiscount {
  promotionId: string | null;
  code: string | null;
  promoDiscount: number;
  pointsRedeemed: number;
  pointsDiscount: number;
  finalPrice: number;
  pointsToEarn: number;
}

export interface PromoBookingView {
  booking: { bookingId: string; shopName: string; petName: string; serviceNames: string[]; appointmentAt: string; basePrice: number; status: string };
  availablePromos: BookingPromotion[];
  /** แต้มคงเหลือ (ยังไม่รวมแต้มที่ใช้กับการจองนี้อยู่) */
  pointsBalance: number;
  loyaltyRule: LoyaltyRule | null;
  applied: AppliedDiscount;
  locked: boolean;
  lockedReason?: string;
}

export interface PromoValidationResult {
  valid: boolean;
  promo?: BookingPromotion;
  discountAmount?: number;
  message: string;
  errorCode?: string;
}

// ---------- ข้อความภาษาไทย ----------

export const APPROVAL_TEXT: Record<ApprovalStatus, string> = { PENDING: 'รอตรวจสอบ', APPROVED: 'อนุมัติแล้ว', REJECTED: 'ไม่อนุมัติ' };
export const APPROVAL_TONE: Record<ApprovalStatus, string> = { PENDING: 'warn', APPROVED: 'ok', REJECTED: 'err' };
export const VERDICT_TEXT: Record<ReviewVerdict, string> = { SUITABLE: 'เหมาะสม', REVIEW: 'ควรตรวจสอบ', NOT_SUITABLE: 'ไม่เหมาะสม' };
export const VERDICT_TONE: Record<ReviewVerdict, string> = { SUITABLE: 'ok', REVIEW: 'warn', NOT_SUITABLE: 'err' };
export const CHECK_TEXT: Record<CheckResult, string> = { PASS: 'ผ่าน', WARN: 'ควรระวัง', FAIL: 'ไม่ผ่าน' };
export const CHECK_TONE: Record<CheckResult, string> = { PASS: 'ok', WARN: 'warn', FAIL: 'err' };
export const PROMO_STATUS_TEXT: Record<PromotionStatus, string> = { ACTIVE: 'เปิดใช้งาน', INACTIVE: 'ปิดใช้งาน' };
export const RULE_STATUS_TEXT: Record<LoyaltyRuleStatus, string> = { ACTIVE: 'ใช้งานอยู่', INACTIVE: 'ยังไม่ใช้งาน', ENDED: 'สิ้นสุดแล้ว' };
export const RULE_STATUS_TONE: Record<LoyaltyRuleStatus, string> = { ACTIVE: 'ok', INACTIVE: 'sand', ENDED: '' };
export const REVIEW_ACTION_TEXT: Record<ReviewAction, string> = {
  SUBMITTED: 'ส่งตรวจ', RESUBMITTED: 'แก้ไขแล้วส่งตรวจใหม่', AUTO_APPROVED: 'ระบบอนุมัติอัตโนมัติ', APPROVED: 'แอดมินอนุมัติ', REJECTED: 'แอดมินไม่อนุมัติ'
};

/** "ลด 10% (สูงสุด ฿200)" หรือ "ลด ฿150" */
export function discountText(p: { discountType: DiscountType; discountValue: number; maxDiscount?: number | null }): string {
  const value = Number(p.discountValue);
  if (p.discountType === 'FIXED') return `ลด ฿${value.toLocaleString()}`;
  return `ลด ${value.toLocaleString()}%` + (p.maxDiscount ? ` (สูงสุด ฿${p.maxDiscount.toLocaleString()})` : '');
}

/** วันนี้ตามเวลาเครื่อง 'YYYY-MM-DD' */
export function todayIso(): string {
  const d = new Date();
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

@Injectable({ providedIn: 'root' })
export class PromotionApi {
  private readonly http = inject(HttpClient);

  // ----- ร้านค้า (ผู้แทนร้าน) -----
  shopPromotions() { return firstValueFrom(this.http.get<Promotion[]>('/api/shop/promotions')); }
  shopServices() { return firstValueFrom(this.http.get<ShopServices>('/api/shop/promotions/services')); }
  precheck(body: PromotionRequest, promotionId?: string) {
    const params = promotionId ? new HttpParams().set('promotionId', promotionId) : undefined;
    return firstValueFrom(this.http.post<PromotionPrecheck>('/api/shop/promotions/precheck', body, { params }));
  }
  createPromotion(body: PromotionRequest) { return firstValueFrom(this.http.post<Promotion>('/api/shop/promotions', body)); }
  updatePromotion(id: string, body: PromotionRequest) {
    return firstValueFrom(this.http.put<Promotion>(`/api/shop/promotions/${encodeURIComponent(id)}`, body));
  }
  setPromotionStatus(id: string, status: PromotionStatus) {
    return firstValueFrom(this.http.patch<Promotion>(`/api/shop/promotions/${encodeURIComponent(id)}/status`, { status }));
  }

  // ----- แอดมิน -----
  reviews(q: { q?: string; verdict?: ReviewVerdict | ''; approval?: ApprovalStatus | '' } = {}) {
    let params = new HttpParams();
    for (const [k, v] of Object.entries(q)) if (v) params = params.set(k, v);
    return firstValueFrom(this.http.get<PromotionReview[]>('/api/admin/promotions', { params }));
  }
  review(id: string) { return firstValueFrom(this.http.get<PromotionReview>(`/api/admin/promotions/${encodeURIComponent(id)}`)); }
  decide(id: string, decision: 'APPROVED' | 'REJECTED', note: string) {
    return firstValueFrom(this.http.post<PromotionReview>(`/api/admin/promotions/${encodeURIComponent(id)}/decision`, { decision, note }));
  }
  loyaltyRules() { return firstValueFrom(this.http.get<LoyaltyRuleView[]>('/api/admin/loyalty-rules')); }
  createLoyaltyRule(body: LoyaltyRuleRequest) { return firstValueFrom(this.http.post<LoyaltyRuleView[]>('/api/admin/loyalty-rules', body)); }

  // ----- ลูกค้า -----
  bookingPromo(bookingId: string) {
    return firstValueFrom(this.http.get<PromoBookingView>(`/api/promotions/bookings/${encodeURIComponent(bookingId)}`));
  }
  validateCode(bookingId: string, code: string) {
    return firstValueFrom(this.http.post<PromoValidationResult>(`/api/promotions/bookings/${encodeURIComponent(bookingId)}/validate`, { code }));
  }
  applyDiscount(bookingId: string, promotionId: string | null, pointsRedeemed: number) {
    return firstValueFrom(this.http.put<PromoBookingView>(`/api/promotions/bookings/${encodeURIComponent(bookingId)}/discount`, { promotionId, pointsRedeemed }));
  }
  myPoints() { return firstValueFrom(this.http.get<MyPoints>('/api/loyalty/me')); }
}
