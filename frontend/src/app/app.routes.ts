import { Routes, UrlMatchResult, UrlSegment } from '@angular/router';
import { HomeComponent } from './features/home/home.component';
import { ServicesComponent } from './features/services/services.component';
import { TrackingComponent } from './features/tracking/tracking.component';
import { HelpComponent } from './features/help/help.component';
import { NotFoundComponent } from './features/not-found/not-found.component';
import { BookingPageComponent } from './features/booking/booking-page.component';
import { MyBookingsComponent } from './features/booking/my-bookings.component';
import { MyBookingsComponent as MyPaymentsComponent } from './features/customer/my-bookings/my-bookings.component';
import { AdminConsoleComponent } from './features/console/admin-console.component';

/**
 * จับทั้ง /tracking และ /tracking/bookings/:bookingId ด้วย route เดียว
 * เพื่อให้ Angular ใช้ TrackingComponent ตัวเดิมตอนเปลี่ยนรายการจอง (มุมมองผู้ใช้ที่เลือกไว้ไม่หาย)
 */
export function trackingMatcher(segments: UrlSegment[]): UrlMatchResult | null {
  if (segments[0]?.path !== 'tracking') return null;
  if (segments.length === 1) return { consumed: segments };
  if (segments.length === 3 && segments[1].path === 'bookings') {
    return { consumed: segments, posParams: { bookingId: segments[2] } };
  }
  return null;
}

/** ตาราง URL ของเว็บ: เพิ่มหน้าใหม่ที่นี่ แล้วลิงก์ด้วย routerLink="/path" */
export const routes: Routes = [
  { path: '', component: HomeComponent, title: 'PetCare | หน้าแรก' },
  { path: 'services', component: ServicesComponent, title: 'PetCare | บริการ' },
  { path: 'services/:slug', component: ServicesComponent, title: 'PetCare | รายละเอียดบริการ' },
  { matcher: trackingMatcher, component: TrackingComponent, title: 'PetCare | ติดตามสถานะ & ไดอารี่' },
  { path: 'help', component: HelpComponent, title: 'PetCare | ศูนย์ช่วยเหลือ' },
  { path: 'booking', component: BookingPageComponent, title: 'PetCare | จองบริการ' },
  { path: 'my-bookings', component: MyBookingsComponent, title: 'PetCare | การจองของฉัน' },
  { path: 'my-payments', component: MyPaymentsComponent, title: 'PetCare | การชำระเงินของฉัน' },
  { path: 'admin', redirectTo: 'admin/overview', pathMatch: 'full' },
  { path: 'admin/:view', component: AdminConsoleComponent, data: { role: 'admin' }, title: 'PetCare | ผู้ดูแลระบบ' },
  { path: 'owner', redirectTo: 'owner/overview', pathMatch: 'full' },
  { path: 'owner/:view', component: AdminConsoleComponent, data: { role: 'owner' }, title: 'PetCare | เจ้าของแพลตฟอร์ม' },
  { path: 'shop', redirectTo: 'shop/shop-payments', pathMatch: 'full' },
  { path: 'shop/:view', component: AdminConsoleComponent, data: { role: 'shop' }, title: 'PetCare | ร้านค้า' },
  { path: '**', component: NotFoundComponent, title: 'PetCare | ไม่พบหน้า' }   
];
