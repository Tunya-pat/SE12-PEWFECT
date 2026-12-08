export type ShopNavigationDestination = 'account' | 'verify' | 'shopPayments' | 'shopPayouts' | 'help';

type ShopMenuItem =
  | { kind: 'route'; label: string; path: string }
  | { kind: 'destination'; label: string; destination: ShopNavigationDestination }
  | { kind: 'notice'; label: string; message: string };

export const shopServiceMenu: readonly ShopMenuItem[] = [
  { kind: 'route', label: 'ตารางคิว', path: '/shop/schedule' },
  { kind: 'route', label: 'ตรวจสัตว์เลี้ยง', path: '/shop/tracking' },
  { kind: 'destination', label: 'ติดตามการชำระเงิน', destination: 'shopPayments' },
  { kind: 'destination', label: 'รายได้และประวัติจ่ายเงิน', destination: 'shopPayouts' },
  { kind: 'route', label: 'ข้อพิพาท', path: '/shop/disputes' },
  { kind: 'notice', label: 'สินค้า', message: 'สินค้าในหน้าสาธิต' },
  { kind: 'notice', label: 'รีวิว', message: 'รีวิวในหน้าสาธิต' },
  { kind: 'notice', label: 'โปรโมชั่น', message: 'หน้าจัดการโปรโมชั่นกำลังเตรียมเปิดให้ใช้งาน' }
];

export const shopHelpLink = { label: 'ขอความช่วยเหลือ', destination: 'help' } as const;
export const shopAccountLink = { label: 'บัญชีร้านค้า', destination: 'account' } as const;
