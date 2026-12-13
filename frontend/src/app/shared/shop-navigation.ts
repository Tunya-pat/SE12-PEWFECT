export type ShopNavigationDestination = 'account' | 'shopDetails' | 'verify' | 'shopPayments' | 'shopPayouts' | 'help';
export type ShopPage = ShopNavigationDestination | 'dashboard' | 'tracking' | 'management';

type ShopMenuItem =
  | { kind: 'route'; label: string; path: string }
  | { kind: 'destination'; label: string; destination: ShopNavigationDestination }
  | { kind: 'notice'; label: string; message: string };

export const shopHelpLink = { label: 'ขอความช่วยเหลือ', destination: 'help' } as const;
export const shopAccountLink = { label: 'บัญชีร้านค้า', destination: 'account' } as const;

const serviceGroups: ReadonlyArray<{ title: string; items: readonly ShopMenuItem[] }> = [
  { title: 'คิวและบริการ', items: [
    { kind: 'route', label: 'ตารางคิว', path: '/shop/schedule' },
    { kind: 'route', label: 'สถานะบริการ', path: '/shop/tracking' }
  ] },
  { title: 'การเงินและรายได้', items: [
    { kind: 'destination', label: 'ติดตามการชำระเงิน', destination: 'shopPayments' },
    { kind: 'destination', label: 'รายได้และประวัติจ่ายเงิน', destination: 'shopPayouts' },
    { kind: 'route', label: 'แดชบอร์ดรายได้', path: '/shop-admin/dashboard' }
  ] },
  { title: 'จัดการร้านค้าและสินค้า', items: [
    { kind: 'destination', label: 'ร้านค้าและบริการ', destination: 'shopDetails' },
    { kind: 'destination', label: 'เอกสารยืนยันร้านและสถานะ', destination: 'verify' },
    { kind: 'route', label: 'สินค้า', path: '/shop-admin/products' },
    { kind: 'route', label: 'คำสั่งซื้อสินค้า', path: '/shop-admin/orders' },
    { kind: 'notice', label: 'โปรโมชั่น', message: 'หน้าจัดการโปรโมชั่นกำลังเตรียมเปิดให้ใช้งาน' }
  ] },
  { title: 'รีวิวและข้อพิพาท', items: [
    { kind: 'route', label: 'ข้อพิพาท', path: '/shop/disputes' },
    { kind: 'route', label: 'รีวิว', path: '/shop/reviews' }
  ] }
];

export const shopServiceMenu = serviceGroups.flatMap(group => group.items)
  .filter(item => item.kind !== 'destination' || item.destination !== 'verify');

export const shopMenuGroups: ReadonlyArray<{ title: string; items: readonly ShopMenuItem[] }> = [
  { title: 'ภาพรวม', items: [{ kind: 'route', label: 'หน้าแรก', path: '/shop/dashboard' }] },
  ...serviceGroups,
  { title: 'บัญชีและความช่วยเหลือ', items: [
    { kind: 'destination', ...shopAccountLink },
    { kind: 'destination', ...shopHelpLink }
  ] }
];
