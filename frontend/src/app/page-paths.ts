import type { AuthScreen } from './features/auth/auth-flow.component';
import { adminGroups } from './features/admin-pages/admin-navigation';

export type View = AuthScreen | 'help' | 'myAccount' | 'dashboard' | 'account' | 'verify' | 'admin';

export const pagePaths: Record<View, string> = {
  dashboard: '/',
  choose: '/signup',
  login: '/login',
  register: '/register',
  otp: '/register/verify-otp',
  googleOtp: '/signup/google/verify-otp',
  googleDetails: '/signup/google/complete',
  reset: '/forgot-password',
  newPassword: '/reset-password',
  help: '/help',
  myAccount: '/my-account',
  account: '/account/settings',
  verify: '/shop/verification',
  admin: '/admin'
};

export const shopDashboardPath = '/shop/dashboard';
export const shopRegistrationPaths = { register: '/register/shop', otp: '/register/shop/verify-otp' };
export const defaultAdminTab = adminGroups[0].items[0];
export const adminPaths: Record<string, string> = {
  [defaultAdminTab]: '/admin',
  'อนุมัติร้านค้า (Shops)': '/admin/shops',
  'จัดการผู้ใช้งาน (Users)': '/admin/users',
  'สิทธิ์เจ้าหน้าที่': '/admin/staff',
  'เพิ่มบัญชีเจ้าหน้าที่': '/admin/staff/new',
  'Support Tickets': '/admin/tickets',
  'จัดการข้อพิพาท': '/admin/disputes',
  'รายงานเหตุการณ์สัตว์เลี้ยง': '/admin/pet-incidents',
  'จัดการ FAQ': '/admin/faq',
  'รีวิวที่ถูกรายงาน': '/admin/reviews',
  'การจองและธุรกรรม': '/admin/transactions',
  'Audit Logs': '/admin/audit-logs',
  'ประกาศส่วนกลาง': '/admin/announcements',
  'ตั้งค่าระบบ (Platform)': '/admin/settings'
};

export function resolvePage(path: string): View | undefined {
  if (path === shopDashboardPath) return 'dashboard';
  if (path === shopRegistrationPaths.register) return 'register';
  if (path === shopRegistrationPaths.otp) return 'otp';
  if (Object.values(adminPaths).includes(path)) return 'admin';
  return (Object.keys(pagePaths) as View[]).find(view => pagePaths[view] === path);
}
