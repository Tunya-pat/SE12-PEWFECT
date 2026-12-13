import type { AuthScreen } from './features/auth/auth-flow.component';
import { adminGroups } from './features/admin-pages/admin-navigation';

export type View = AuthScreen | 'help' | 'customerDispute' | 'myAccount' | 'dashboard' | 'account' | 'shopDetails' | 'verify' | 'admin' | 'shopPayments' | 'shopPayouts' | 'staff' | 'shopPromotions'
;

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
  customerDispute: '/help/disputes',
  myAccount: '/my-account',
  account: '/account/settings',
  shopDetails: '/shop/details',
  verify: '/shop/verification',
  shopPayments: '/shop/payments',
  shopPayouts: '/shop/payouts',
  admin: '/admin',
  shopPromotions: '/shop/promotions',
  staff: '/staff/support'
};

export const shopDashboardPath = '/shop/dashboard';
export const shopRegistrationPaths = { register: '/register/shop', otp: '/register/shop/verify-otp' };
export const defaultAdminTab = adminGroups[0].items[0];
export const adminAccountTab = 'รายละเอียดและตั้งค่าบัญชี';
export const adminFinancePaths = {
  review: '/admin/finance/review',
  prepare: '/admin/finance/prepare',
  record: '/admin/finance/record',
  history: '/admin/finance/history',
  policy: '/admin/finance/policy',
  'policy-schedule': '/admin/finance/policy/schedule',
  'policy-history': '/admin/finance/policy/history',
  promotions: '/admin/promotions',
  'loyalty-rules': '/admin/loyalty-rules'
};
export type AdminFinanceView = keyof typeof adminFinancePaths;

export const adminPaths: Record<string, string> = {
  [defaultAdminTab]: '/admin',
  'อนุมัติร้านค้า (Shops)': '/admin/shops',
  'จัดการผู้ใช้งาน (Users)': '/admin/users',
  'สิทธิ์เจ้าหน้าที่': '/admin/staff',
  'เพิ่มบัญชีเจ้าหน้าที่': '/admin/staff/new',
  'Support Tickets': '/admin/tickets',
  'จัดการข้อพิพาท': '/admin/disputes',
  'รายงานเหตุการณ์สัตว์เลี้ยง': '/admin/disputes/pet-incidents',
  'จัดการ FAQ': '/admin/faq',
  'รีวิวที่ถูกรายงาน': '/admin/reviews',
  'ผลประเมินที่ถูกรายงาน': '/admin/evaluations',
  'การจองและธุรกรรม': '/admin/transactions',
  'ตรวจสอบการชำระเงิน': adminFinancePaths.review,
  'จัดการการจ่ายเงิน': adminFinancePaths.prepare,
  'Audit Logs': '/admin/audit-logs',
  'ประกาศส่วนกลาง': '/admin/announcements',
  'ตั้งค่าระบบ (Platform)': '/admin/settings',
  [adminAccountTab]: '/admin/account',
  'ค่าธรรมเนียม & รอบจ่าย': adminFinancePaths.policy,
  'ตรวจสอบโปรโมชั่น': adminFinancePaths.promotions,
  'กติกาแต้มสะสม': adminFinancePaths['loyalty-rules'],
};

export function resolvePage(path: string): View | undefined {
  if (path === shopDashboardPath) return 'dashboard';
  if (path === shopRegistrationPaths.register) return 'register';
  if (path === shopRegistrationPaths.otp) return 'otp';
  if (Object.values(adminPaths).includes(path) || Object.values(adminFinancePaths).includes(path)) return 'admin';
  return (Object.keys(pagePaths) as View[]).find(view => pagePaths[view] === path);
}
