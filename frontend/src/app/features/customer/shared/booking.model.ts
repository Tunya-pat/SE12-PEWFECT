/** สถานะการชำระเงินของการจอง (ตรงกับค่าที่ backend ควรส่งมา) */
export type PaymentStatus = 'WAIT_PAY' | 'PENDING' | 'CONFIRMED' | 'REJECTED';

/** ประเภทการชำระ: มัดจำ 50% / เต็มจำนวน / ส่วนที่เหลือ */
export type PaymentType = 'DEPOSIT' | 'FULL' | 'BALANCE';

export type ServiceType = 'GROOMING' | 'BOARDING';

/** หน้าย่อยภายในเมนู "รายการจองของฉัน" */
export type BookingView = 'list' | 'pay' | 'status' | 'history';

/** โปรโมชั่นที่ใช้กับการจองแล้ว (บันทึกส่วนลดเป็นตัวเลข ณ ตอนที่ใช้ ไม่เปลี่ยนตามเงื่อนไขภายหลัง) */
export interface Promotion {
  code: string;
  title: string;
  description: string;
  discount: number;
}

/** เงื่อนไขโปรโมชั่นในระบบ (ข้อมูลตัวอย่าง — จริงควรมาจาก API ของระบบโปรโมชั่น) */
export interface PromotionRule {
  code: string;
  title: string;
  description: string;
  kind: 'PERCENT' | 'FIXED';
  value: number;          // PERCENT = เปอร์เซ็นต์, FIXED = บาท
  minSpend: number;       // ยอดบริการขั้นต่ำ (บาท)
  serviceTypes?: ServiceType[]; // ไม่ระบุ = ใช้ได้ทุกบริการ
}

/** ผลการคำนวณยอดของการจอง 1 รายการ */
export interface PriceQuote {
  base: number;
  promoDiscount: number;
  pointsUsed: number;
  pointsDiscount: number;
  net: number;
  deposit: number;
  balance: number;
  earnPoints: number;
}

/** การส่งสลิป 1 ครั้ง (การจอง 1 รายการอาจมีหลายครั้ง เช่น มัดจำ + ส่วนที่เหลือ หรือส่งใหม่หลังไม่ผ่าน) */
export interface Payment {
  id: string;
  type: PaymentType;
  amount: number;
  status: Exclude<PaymentStatus, 'WAIT_PAY'>;
  channel: string;
  slipName: string;
  slipPreview?: string;
  paidAt?: string;      // วันเวลาที่ลูกค้าโอน (ISO)
  submittedAt: string;  // วันเวลาที่ส่งสลิป (ISO)
  note?: string;
  rejectReason?: string;
  reviewedAt?: string;  // วันเวลาที่ทีมงานตรวจสอบเสร็จ (ISO)
  /** รหัสรายการชำระเงินใน backend (สลิปที่ส่งใหม่ของงวดเดียวกันใช้รหัสเดียวกัน) */
  paymentId?: string;
  attemptNo?: number;
  /** ที่อยู่รูปสลิปใน backend (ต้องโหลดผ่าน HttpClient) */
  slipUrl?: string;
}

/** ยอดและสิทธิ์การชำระที่คำนวณโดย backend — ใช้เป็นยอดที่ต้องโอนจริง */
export interface ServerPaymentSummary {
  net: number;
  deposit: number;
  paid: number;
  outstanding: number;
  stage: 'AWAITING_FIRST_PAYMENT' | 'AWAITING_BALANCE' | 'FULLY_PAID';
  allowedTypes: PaymentType[];
  canSubmit: boolean;
  cannotSubmitReason?: string;
}

export interface Booking {
  id: string;
  shop: string;
  serviceType: ServiceType;
  service: string;
  petName: string;
  petBreed: string;
  date: string;         // YYYY-MM-DD
  time: string;         // HH:mm
  bookingStatus: string;
  basePrice: number;
  promo?: Promotion;
  pointsUsed?: number;  // แต้มสะสมที่ใช้ลดราคากับการจองนี้
  paymentStatus: PaymentStatus;
  payments: Payment[];
  /** ข้อมูลจาก backend (ไม่มี = ข้อมูลตัวอย่าง) */
  server?: ServerPaymentSummary;
  cancelled?: boolean;
}

export const PAYMENT_STATUS_LABEL: Record<PaymentStatus, string> = {
  WAIT_PAY: 'รอชำระเงิน',
  PENDING: 'รอตรวจสอบสลิป',
  CONFIRMED: 'ยืนยันการชำระแล้ว',
  REJECTED: 'ไม่ผ่านการตรวจสอบ'
};

export const PAYMENT_TYPE_LABEL: Record<PaymentType, string> = {
  DEPOSIT: 'มัดจำ 50%',
  FULL: 'ชำระเต็มจำนวน',
  BALANCE: 'ชำระส่วนที่เหลือ'
};

export const SERVICE_TYPE_LABEL: Record<ServiceType, string> = {
  GROOMING: 'อาบน้ำตัดขน',
  BOARDING: 'ฝากเลี้ยง'
};
