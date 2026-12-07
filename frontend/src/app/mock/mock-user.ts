import { HttpInterceptorFn } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';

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

@Injectable({ providedIn: 'root' })
export class MockUserService {
  /** ผู้ใช้ที่กำลังใช้งาน — เปลี่ยนตามหน้าที่เปิด */
  readonly userId = signal<string>(MOCK_USERS.customer);

  use(role: MockRole): void {
    this.userId.set(MOCK_USERS[role]);
  }
}

/** แนบ X-Mock-User ให้ทุกคำขอที่ไป /api */
export const mockUserInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith('/api')) return next(req);
  const id = inject(MockUserService).userId();
  return next(req.clone({ setHeaders: { 'X-Mock-User': id } }));
};
