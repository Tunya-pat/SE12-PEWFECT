export type ShopNavigationDestination = 'account' | 'verify' | 'shopPayments' | 'shopPayouts' | 'help' | 'reviews';

type ShopMenuItem =
  | { kind: 'route'; label: string; path: string }
  | { kind: 'destination'; label: string; destination: ShopNavigationDestination }
  | { kind: 'notice'; label: string; message: string };

export const shopServiceMenu: readonly ShopMenuItem[] = [
  { kind: 'route', label: 'ตารางคิว', path: '/shop/schedule' },
  { kind: 'route', label: 'สถานะบริการ', path: '/shop/tracking' },
  { kind: 'destination', label: 'ติดตามการชำระเงิน', destination: 'shopPayments' },
  { kind: 'destination', label: 'รายได้และประวัติจ่ายเงิน', destination: 'shopPayouts' },
  { kind: 'route', label: 'แดชบอร์ดรายได้', path: '/shop-admin/dashboard' },
  { kind: 'route', label: 'ร้านค้าและบริการ', path: '/shop-admin/shops' },
  { kind: 'route', label: 'สินค้า', path: '/shop-admin/products' },
  { kind: 'route', label: 'คำสั่งซื้อสินค้า', path: '/shop-admin/orders' },
  { kind: 'route', label: 'ข้อพิพาท', path: '/shop/disputes' },
  { kind: 'route', label: 'รีวิว', path: '/shop/reviews' },
  { kind: 'destination', label: 'รีวิวในบัญชีร้านค้า', destination: 'reviews' },
  { kind: 'notice', label: 'โปรโมชั่น', message: 'หน้าจัดการโปรโมชั่นกำลังเตรียมเปิดให้ใช้งาน' }
];

export const shopHelpLink = { label: 'ขอความช่วยเหลือ', destination: 'help' } as const;
export const shopAccountLink = { label: 'บัญชีร้านค้า', destination: 'account' } as const;
