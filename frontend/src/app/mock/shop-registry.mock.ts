/**
 * ข้อมูลทะเบียนร้านค้า — เป็นของระบบ Shop (S9) ของเพื่อนในทีม ตอนนี้เป็นข้อมูลตัวอย่าง
 * หน้าภาพรวมของ Admin ใช้แสดงแบบอ่านอย่างเดียว (S5 ไม่แก้สถานะร้าน)
 * เมื่อมี backend: ดึงจาก API ของ S9 แล้วรวมกับยอดเงินจาก S5
 */

export type ShopStatus = 'ACTIVE' | 'PENDING_APPROVAL' | 'SUSPENDED';

export const SHOP_STATUS_TEXT: Record<ShopStatus, string> = {
  ACTIVE: 'เปิดใช้งาน',
  PENDING_APPROVAL: 'รอการอนุมัติ',
  SUSPENDED: 'ระงับการใช้งาน'
};

export interface ShopProfile {
  shopId: string;
  name: string;
  representative: string;
  phone: string;
  email: string;
  services: string;
  registeredAt: string;   // YYYY-MM-DD
  status: ShopStatus;
  bank: string;
  accountMasked: string;
}

export const SHOP_PROFILES: ShopProfile[] = [
  { shopId: 'SHP-01', name: 'Pawfect สุขุมวิท 39', representative: 'คุณวรรณิศา สุขใจ', phone: '081-445-8890', email: 'sukhumvit39@pawfect.th',
    services: 'อาบน้ำตัดขน, ฝากเลี้ยง', registeredAt: '2026-01-12', status: 'ACTIVE', bank: 'ธ.กสิกรไทย', accountMasked: '•••• 7890' },
  { shopId: 'SHP-02', name: 'Paws & Claws อารีย์', representative: 'คุณณัฐพล เจริญกิจ', phone: '089-231-4510', email: 'ari@pawsclaws.th',
    services: 'อาบน้ำตัดขน, สปาขน', registeredAt: '2026-01-18', status: 'ACTIVE', bank: 'ธ.ไทยพาณิชย์', accountMasked: '•••• 3312' },
  { shopId: 'SHP-03', name: 'Meow Villa ทองหล่อ', representative: 'คุณสุพัตรา ใจงาม', phone: '086-771-9021', email: 'thonglor@meowvilla.th',
    services: 'ฝากเลี้ยงแมว, อาบน้ำ', registeredAt: '2026-02-04', status: 'ACTIVE', bank: 'ธ.กรุงเทพ', accountMasked: '•••• 5509' },
  { shopId: 'SHP-04', name: 'Happy Tail เชียงใหม่', representative: 'คุณธนกร พิทักษ์', phone: '082-512-3344', email: 'cnx@happytail.th',
    services: 'อาบน้ำตัดขน, ฝากเลี้ยง', registeredAt: '2026-03-15', status: 'ACTIVE', bank: 'ธ.กรุงไทย', accountMasked: '•••• 2204' },
  { shopId: 'SHP-05', name: 'Cozy Cat รัชดา', representative: 'คุณพิมพ์ลดา อารีย์', phone: '091-880-1122', email: 'ratchada@cozycat.th',
    services: 'ฝากเลี้ยงแมว', registeredAt: '2026-12-02', status: 'PENDING_APPROVAL', bank: 'ธ.ไทยพาณิชย์', accountMasked: '•••• 8801' },
  { shopId: 'SHP-06', name: 'Fluffy Friends เอกมัย', representative: 'คุณวิภาดา รุ่งเรือง', phone: '092-114-5678', email: 'ekkamai@fluffy.th',
    services: 'อาบน้ำตัดขน', registeredAt: '2026-12-05', status: 'PENDING_APPROVAL', bank: 'ธ.กสิกรไทย', accountMasked: '•••• 9902' },
  { shopId: 'SHP-07', name: 'Doggy Daycare ลาดพร้าว', representative: 'คุณเอกชัย สุขใจ', phone: '084-990-6543', email: 'ladprao@doggyday.th',
    services: 'ฝากเลี้ยงสุนัข', registeredAt: '2026-04-20', status: 'SUSPENDED', bank: 'ธ.ทหารไทยธนชาต', accountMasked: '•••• 2231' }
];
