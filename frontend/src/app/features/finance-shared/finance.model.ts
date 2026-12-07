/**
 * ชนิดข้อมูลและข้อความฝั่งการเงิน (Admin / เจ้าของแพลตฟอร์ม / ร้านค้า)
 * ชื่อ field ตรงกับ ER diagram และ DTO ของ backend
 */

export type PaymentType = 'DEPOSIT' | 'FULL' | 'BALANCE';
export type PaymentStatus = 'WAIT_PAY' | 'PENDING' | 'PENDING_REVIEW' | 'CONFIRMED' | 'REJECTED';
export type ConfirmationSource = 'API' | 'ADMIN';
export type ReviewStatus = 'NOT_REQUIRED' | 'PENDING' | 'APPROVED' | 'REJECTED';
/** ผลจาก Slip Verification Service */
export type VerificationStatus = 'PENDING' | 'VERIFIED' | 'INCONCLUSIVE' | 'MISMATCH' | 'ERROR';
export type PayoutStatus = 'PENDING' | 'PREPARED' | 'PAID' | 'FAILED';
export type PayoutFrequency = 'DAILY' | 'WEEKLY' | 'MONTHLY';

/** ข้อมูลรอบจ่ายเงิน / นโยบาย / การจ่ายเงิน มาจาก backend — ดูชนิดข้อมูลใน finance.api.ts */
export type { PayoutScheduleDto as PayoutSchedule, FeePolicyDto as PlatformFeePolicy, PayoutRow as ShopPayout } from './finance.api';

/** ร้านค้า — เป็นข้อมูลของเพื่อนในทีม ใช้แสดงชื่อและบัญชีปลายทาง */
export interface Shop {
  shopId: string;
  name: string;
  bank: string;
  accountMasked: string;
  accountName: string;
}

export const PAYMENT_TYPE_TEXT: Record<PaymentType, string> = {
  DEPOSIT: 'เงินมัดจำ', FULL: 'ชำระเต็มจำนวน', BALANCE: 'ยอดคงเหลือ'
};

export const PAYMENT_STATUS_TEXT: Record<PaymentStatus, string> = {
  WAIT_PAY: 'รอชำระเงิน',
  PENDING: 'รอตรวจสอบอัตโนมัติ',
  PENDING_REVIEW: 'รอตรวจสอบเพิ่มเติม',
  CONFIRMED: 'ยืนยันแล้ว',
  REJECTED: 'ไม่ผ่านการตรวจสอบ'
};

export const PAYOUT_STATUS_TEXT: Record<PayoutStatus, string> = {
  PENDING: 'รอเตรียมจ่าย', PREPARED: 'เตรียมรายการแล้ว', PAID: 'จ่ายสำเร็จ', FAILED: 'โอนไม่สำเร็จ'
};

export const FREQUENCY_TEXT: Record<PayoutFrequency, string> = {
  DAILY: 'รายวัน', WEEKLY: 'รายสัปดาห์', MONTHLY: 'รายเดือน'
};

export const WEEKDAY_TEXT = ['วันอาทิตย์', 'วันจันทร์', 'วันอังคาร', 'วันพุธ', 'วันพฤหัสบดี', 'วันศุกร์', 'วันเสาร์'];

/** "วันที่ 15 ของเดือน" / "วันสิ้นเดือน" */
export function monthDayText(day: number): string {
  return day === -1 ? 'วันสิ้นเดือน' : `วันที่ ${day} ของเดือน`;
}

/** ส่วนของรอบจ่ายเงินที่ใช้คำนวณ/แสดงผล */
export interface ScheduleShape { frequency: PayoutFrequency; payoutDay: number | null; payoutTime: string; }

/** คำอธิบายรอบโอน เช่น "ทุกวันศุกร์ 14:00 น." */
export function scheduleDetail(s: ScheduleShape): string {
  const when = s.frequency === 'DAILY' ? 'ทุกวัน' : s.frequency === 'WEEKLY' ? `ทุก${WEEKDAY_TEXT[s.payoutDay ?? 5]}` : `ทุก${monthDayText(s.payoutDay ?? 1)}`;
  return `${when} ${s.payoutTime} น.`;
}
