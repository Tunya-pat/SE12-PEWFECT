/**
 * ข้อมูลการจองจาก "Booking System" (ส่วนของเพื่อนในทีม) — ตอนนี้เป็นข้อมูลตัวอย่าง
 * S5 ใช้แค่อ่าน ห้ามแก้สถานะการจองจากฝั่งการเงิน
 */

export type BookingStatus = 'PENDING_PAYMENT' | 'CONFIRMED' | 'COMPLETED' | 'CANCELLED';

export const BOOKING_STATUS_TEXT: Record<BookingStatus, string> = {
  PENDING_PAYMENT: 'รอยืนยันคิว (รอมัดจำ)',
  CONFIRMED: 'ยืนยันคิวแล้ว',
  COMPLETED: 'เสร็จสิ้นบริการ',
  CANCELLED: 'ยกเลิกแล้ว'
};

export interface BookingInfo {
  bookingId: string;
  shopId: string;
  customerName: string;
  customerPhone: string;
  petName: string;
  petBreed: string;
  service: string;
  appointmentAt: string;   // YYYY-MM-DDTHH:mm
  bookingStatus: BookingStatus;
  totalAmount: number;     // ราคาก่อนส่วนลด
  discount: number;
  promoCode?: string;
  finalAmount: number;     // ยอดสุทธิหลังส่วนลด
}

const b = (id: string, shopId: string, customerName: string, customerPhone: string, petName: string, petBreed: string,
  service: string, appointmentAt: string, bookingStatus: BookingStatus, totalAmount: number, discount = 0, promoCode?: string): BookingInfo =>
  ({ bookingId: `PWF-2569-${id}`, shopId, customerName, customerPhone, petName, petBreed, service, appointmentAt,
     bookingStatus, totalAmount, discount, promoCode, finalAmount: totalAmount - discount });

export const BOOKINGS: BookingInfo[] = [
  b('0781', 'SHP-01', 'คุณมานพ ทองดี', '081-234-5678', 'น้องถั่วต้ม', 'ชิวาวา', 'อาบน้ำออร์แกนิก', '2026-11-19T10:00', 'COMPLETED', 590),
  b('0786', 'SHP-01', 'คุณวิภา แก้วใส', '089-112-3344', 'น้องลูกพีช', 'พุดเดิ้ล', 'ตัดขนสไตล์ญี่ปุ่น', '2026-11-28T14:00', 'COMPLETED', 1200),
  b('0790', 'SHP-01', 'คุณกานต์ พรหมมา', '086-555-0192', 'น้องโอเลี้ยง', 'แมวไทย', 'ฝากเลี้ยง 3 คืน', '2026-11-23T09:00', 'COMPLETED', 1950),
  b('0805', 'SHP-01', 'คุณพิมพ์ชนก วงศ์สุวรรณ', '092-447-8810', 'น้องไข่ต้ม', 'ปอมเมอเรเนียน', 'อาบน้ำ + ตัดแต่งทรง Spa', '2026-11-25T13:30', 'COMPLETED', 890, 89, 'PAWFECT10'),
  b('0811', 'SHP-01', 'คุณมานพ ทองดี', '081-234-5678', 'น้องถั่วต้ม', 'ชิวาวา', 'ตัดเล็บ + เช็ดหู', '2026-11-27T11:00', 'COMPLETED', 250),
  b('0819', 'SHP-01', 'คุณนภา ศรีทอง', '083-901-2275', 'น้องโกโก้', 'โกลเดน รีทรีฟเวอร์', 'ฝากเลี้ยง Cozy Suite (3 คืน)', '2026-12-10T10:00', 'CONFIRMED', 1950),
  b('0835', 'SHP-01', 'คุณมานพ ทองดี', '081-234-5678', 'น้องถั่วต้ม', 'ชิวาวา', 'สปาขน + ตัดขน', '2026-12-04T15:00', 'COMPLETED', 1180),
  b('0839', 'SHP-01', 'คุณนภา ศรีทอง', '083-901-2275', 'น้องโมจิ', 'สก๊อตติชโฟลด์', 'Cozy Suite (2 คืน)', '2026-12-15T10:00', 'CONFIRMED', 1300),
  b('0840', 'SHP-01', 'คุณจิรา ทองคำ', '095-660-1834', 'น้องข้าวตู', 'ชิสุ', 'อาบน้ำ + ตัดแต่งทรง Spa', '2026-12-12T13:30', 'CONFIRMED', 890, 89, 'PAWFECT10'),
  b('0918', 'SHP-01', 'คุณพิมพ์ชนก วงศ์สุวรรณ', '092-447-8810', 'น้องโมจิ', 'สก๊อตติชโฟลด์', 'ฝากเลี้ยง Cozy Suite (3 คืน)', '2026-12-08T10:00', 'CONFIRMED', 2900),
  b('0925', 'SHP-01', 'คุณอรุณี ใจดี', '087-320-4419', 'น้องซาลาเปา', 'ปั๊ก', 'อาบน้ำ + ตัดขน', '2026-12-11T11:00', 'PENDING_PAYMENT', 750),
  b('0928', 'SHP-01', 'คุณภูมิ สายชล', '090-118-7762', 'น้องบิสกิต', 'คอร์กี้', 'ฝากเลี้ยง 1 คืน', '2026-12-14T09:00', 'PENDING_PAYMENT', 650),
  // ร้านอื่น — ต้องไม่แสดงในหน้าของ Pawfect สุขุมวิท 39
  b('0843', 'SHP-02', 'คุณอนันต์ สายสุข', '084-777-1200', 'น้องบัตเตอร์', 'ชิบะ', 'ตัดขนทั้งตัว', '2026-12-03T11:00', 'COMPLETED', 990)
];
