import { PromotionRule } from '../features/customer/shared/booking.model';

/**
 * ⚠️ MOCK — ข้อมูลโปรโมชั่นและแต้มสะสม แทนระบบ S6 ชั่วคราว
 * หน้าเว็บใช้แสดงตัวเลือกเท่านั้น ยอดที่ต้องโอนจริงคำนวณที่ backend
 * เมื่อมี S6 แล้ว ให้ดึงข้อมูลเหล่านี้จาก API แทน
 */

/** กติกาแต้มสะสม */
export const POINTS_PER_BAHT = 10;            // 10 แต้ม = ฿1
export const MAX_POINTS_PER_BOOKING = 2000;   // ใช้ได้สูงสุดต่อการจอง
export const POINTS_STEP = 10;                // ใช้ได้ทีละ 10 แต้ม
export const EARN_BAHT_PER_POINT = 10;        // ทุก ฿10 = ได้ 1 แต้ม

/** แต้มสะสมคงเหลือของลูกค้า */
export const MOCK_POINTS_BALANCE = 1240;

export const MOCK_PROMOTIONS: PromotionRule[] = [
  { code: 'PAWFECT10', title: 'ต้อนรับสมาชิกใหม่', description: 'ส่วนลด 10% เมื่อจองบริการอาบน้ำตัดขนขั้นต่ำ ฿500', kind: 'PERCENT', value: 10, minSpend: 500, serviceTypes: ['GROOMING'] },
  { code: 'SPADAY150', title: 'สุขสันต์วันสปาน้องหมา', description: 'ส่วนลดทันที ฿150 เมื่อยอดบริการครบ ฿800 ขึ้นไป', kind: 'FIXED', value: 150, minSpend: 800 },
  { code: 'WEEKEND50', title: 'โปรวันหยุดสุดสัปดาห์', description: 'ส่วนลด ฿50 สำหรับบริการอาบน้ำและฝากเลี้ยงทุกรายการ', kind: 'FIXED', value: 50, minSpend: 0 },
  { code: 'STAY3NIGHT', title: 'ฝากเลี้ยงยาว คุ้มกว่า', description: 'ส่วนลด 15% สำหรับฝากเลี้ยงยอดตั้งแต่ ฿1,500', kind: 'PERCENT', value: 15, minSpend: 1500, serviceTypes: ['BOARDING'] }
];
