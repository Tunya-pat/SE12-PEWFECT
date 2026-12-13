import { pagePaths } from '../page-paths';

type CustomerMenuItem =
  | { label: string; kind: 'link' | 'route'; path: string }
  | { label: string; kind: 'unavailable' };

export const customerServiceMenu: readonly CustomerMenuItem[] = [
  { label: 'หน้าแรก', kind: 'link', path: pagePaths.dashboard },
  { label: 'บริการ', kind: 'link', path: '/#pet-services' },
  { label: 'จองคิว', kind: 'route', path: '/booking' },
  { label: 'รายการจอง', kind: 'route', path: '/my-bookings' },
  { label: 'สัตว์เลี้ยง', kind: 'route', path: '/my-pets' },
  { label: 'ชำระเงิน', kind: 'route', path: '/my-payments' },
  { label: 'สินค้า', kind: 'unavailable' },
  { label: 'ติดตามและไดอารี่', kind: 'route', path: '/tracking' },
  { label: 'สัตว์เลี้ยงของฉัน', kind: 'route', path: '/pets' }
];

export const customerHelpLink = { label: 'ขอความช่วยเหลือ', path: pagePaths.help };
export const customerAccountLink = { label: 'บัญชี Pawfect', path: pagePaths.myAccount };
