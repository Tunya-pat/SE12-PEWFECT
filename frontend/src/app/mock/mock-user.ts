import { HttpInterceptorFn } from '@angular/common/http';


/**
 * ⚠️ MOCK — แทนระบบ Login ของเพื่อนชั่วคราว
 * backend รู้ว่าใครเรียกจาก header "X-Mock-User" (ดู MockCurrentUserProvider ฝั่ง backend)
 * เมื่อมีระบบ Login จริง ให้เปลี่ยน interceptor นี้ไปแนบ token แทน
 */
export const MOCK_USERS = {
  customer: 'CUS-001',
  admin: 'ADM-001',
  owner: 'OWN-001',
  shop: 'SHOPREP-01'
} as const;

/** ร้านที่ผู้แทนร้านค้าตัวอย่าง (SHOPREP-01) ดูแล — ตรงกับ backend */
export const MOCK_SHOP_ID = 'SHP-01';

export type MockRole = keyof typeof MOCK_USERS;

/** ชื่อผู้ใช้ตัวอย่าง (ตรงกับ backend) สำหรับแสดงแทนรหัสผู้ใช้ */
export const MOCK_USER_NAMES: Record<string, string> = {
  'CUS-001': 'คุณพิมพ์ชนก วงศ์สุวรรณ',
  'CUS-002': 'คุณมานพ ทองดี',
  'ADM-001': 'คุณธนวัฒน์ ใจดี',
  'OWN-001': 'คุณอรอนงค์ ศรีสุข',
  'SHOPREP-01': 'คุณวรรณิศา สุขใจ',
  SYSTEM: 'ระบบอัตโนมัติ'
};

export function userName(id?: string | null): string {
  return id ? MOCK_USER_NAMES[id] ?? id : '-';
}

/** บทบาทจำลองตาม URL ของหน้าที่เปิดอยู่: /admin/... /owner/... /shop/... นอกนั้นเป็นลูกค้า */
export function mockRoleFromPath(path: string): MockRole {
  if (/^\/shop\/(promotions|payments|payouts)(\/|$)/.test(path)) return 'shop';  if (/^\/demo\/admin(\/|$)/.test(path)) return 'admin';
  if (/^\/demo\/owner(\/|$)/.test(path)) return 'owner';
  if (/^\/demo\/shop(\/|$)/.test(path)) return 'shop';
  return 'customer';
}

/** แนบ X-Mock-User (ตามหน้าที่เปิดอยู่) ให้ทุกคำขอที่ไป /api */
export const mockUserInterceptor: HttpInterceptorFn = (req, next) => {
  const financeApi = /^\/api\/(?:admin\/payments|fee-policies|payout-schedules|payouts|payments|bookings\/[^/]+\/payments|shops\/[^/]+\/booking-payments|shop\/promotions|promotions|loyalty)(?:\/|$)/;
  if (!financeApi.test(req.url.split('?')[0])) return next(req);
  if (location.pathname.startsWith('/admin/')) return next(req);  const id = MOCK_USERS[mockRoleFromPath(location.pathname)];
  return next(req.clone({ setHeaders: { 'X-Mock-User': id } }));
};
