import { Routes } from '@angular/router';
import { AppComponent } from './app.component';
import { CurrentUserService, TRACKING_ROLE } from './core/current-user.service';
import { HelpComponent } from './features/help/help.component';
import { HomeComponent } from './features/home/home.component';
import { NotFoundComponent } from './features/not-found/not-found.component';
import { ServicesComponent } from './features/services/services.component';
import { DemoLayoutComponent } from './shared/demo-layout.component';
import { adminPaths, pagePaths } from './page-paths';

const loadTracking = () => import('./features/tracking/tracking.component').then(module => module.TrackingComponent);
const trackingRoutes: Routes = [
  { path: '', pathMatch: 'full', loadComponent: loadTracking },
  { path: 'bookings/:bookingId', loadComponent: loadTracking }
];

const loadPetProfile = () => import('./features/pets/pet-profile.component').then(module => module.PetProfileComponent);
const petRoutes: Routes = [
  { path: '', pathMatch: 'full', loadComponent: loadPetProfile },
  { path: ':petId', loadComponent: loadPetProfile }
];

const loadFinanceConsole = () => import('./features/console/admin-console.component').then(module => module.AdminConsoleComponent);

export const routes: Routes = [
  { path: '', pathMatch: 'full', component: AppComponent, title: 'Pawfect' },
  { path: 'admin/pet-incidents', pathMatch: 'full', redirectTo: adminPaths['รายงานเหตุการณ์สัตว์เลี้ยง'] },
  {
    path: 'demo',
    children: [
      {
        path: '',
        component: DemoLayoutComponent,
        data: { showDemoLinks: true },
        children: [
          { path: '', component: HomeComponent, pathMatch: 'full', title: 'Pawfect | เดโม' },
          { path: 'help', component: HelpComponent, title: 'Pawfect | ช่วยเหลือเดโม' }
        ]
      },
      { path: 'admin', redirectTo: 'admin/overview', pathMatch: 'full' },
      { path: 'admin/:view', loadComponent: loadFinanceConsole, data: { role: 'admin' }, title: 'Pawfect | เดโมผู้ดูแลการเงิน' },
      { path: 'owner', redirectTo: 'owner/overview', pathMatch: 'full' },
      { path: 'owner/:view', loadComponent: loadFinanceConsole, data: { role: 'owner' }, title: 'Pawfect | เดโมเจ้าของแพลตฟอร์ม' },
      { path: 'shop', redirectTo: 'shop/shop-payments', pathMatch: 'full' },
      { path: pagePaths.shopPayments.slice('/demo/'.length), component: AppComponent, title: 'Pawfect | ติดตามการชำระเงิน' },
      { path: pagePaths.shopPayouts.slice('/demo/'.length), component: AppComponent, title: 'Pawfect | รายได้และประวัติจ่ายเงิน' },
      { path: 'shop/:view', loadComponent: loadFinanceConsole, data: { role: 'shop' }, title: 'Pawfect | เดโมการเงินร้านค้า' },
      { path: '**', component: NotFoundComponent }
    ]
  },
  {
    path: 'shop',
    providers: [{ provide: TRACKING_ROLE, useValue: 'STAFF' }, CurrentUserService],
    children: [
      {
        path: 'disputes',
        title: 'Pawfect | ข้อพิพาทร้านค้า',
        component: DemoLayoutComponent,
        children: [
          {
            path: '',
            pathMatch: 'full',
            loadComponent: () => import('./features/shop/disputes/shop-disputes.component').then(module => module.ShopDisputesComponent)
          }
        ]
      },
      {
        path: 'schedule',
        title: 'Pawfect | ตารางคิว',
        component: DemoLayoutComponent,
        children: [
          {
            path: '',
            pathMatch: 'full',
            loadComponent: () => import('./features/shop/schedule/shop-schedule.component').then(module => module.ShopScheduleComponent)
          }
        ]
      },
      {
        path: 'tracking',
        title: 'Pawfect | คิวสัตว์เลี้ยงสำหรับพนักงาน',
        component: DemoLayoutComponent,
        children: trackingRoutes
      },
      {
        path: 'pets',
        title: 'Pawfect | โปรไฟล์สัตว์เลี้ยง',
        component: DemoLayoutComponent,
        children: petRoutes
      },
      {
        path: 'reviews',
        title: 'Pawfect | รีวิวร้าน',
        component: DemoLayoutComponent,
        children: [
          {
            path: '',
            pathMatch: 'full',
            loadComponent: () => import('./features/review/shop-reviews.component').then(module => module.ShopReviewsComponent)
          }
        ]
      }
    ]
  },
  {
    path: '',
    component: DemoLayoutComponent,
    children: [
      { path: 'services', component: ServicesComponent, title: 'Pawfect | บริการ' },
      { path: 'services/:slug', component: ServicesComponent, title: 'Pawfect | รายละเอียดบริการ' },
      { path: 'tracking', title: 'Pawfect | ติดตามสัตว์เลี้ยงของฉัน', children: trackingRoutes },
      { path: 'pets', title: 'Pawfect | สัตว์เลี้ยงของฉัน', children: petRoutes },
      { path: 'booking', loadComponent: () => import('./features/booking/booking-page.component').then(module => module.BookingPageComponent), title: 'Pawfect | จองคิว' },
      { path: 'my-bookings', loadComponent: () => import('./features/booking/my-bookings.component').then(module => module.MyBookingsComponent), title: 'Pawfect | การจองของฉัน' },
      { path: 'my-pets', loadComponent: () => import('./features/pets/my-pets.component').then(module => module.MyPetsComponent), title: 'Pawfect | สัตว์เลี้ยงของฉัน' },
      { path: 'my-pets/:id', loadComponent: () => import('./features/pets/pet-detail.component').then(module => module.PetDetailComponent), title: 'Pawfect | โปรไฟล์สัตว์เลี้ยง' },
      { path: 'my-pets', loadComponent: () => import('./features/pets/my-pets.component').then(module => module.MyPetsComponent), title: 'Pawfect | สัตว์เลี้ยงของฉัน' },
      { path: 'my-pets/:id', loadComponent: () => import('./features/pets/pet-detail.component').then(module => module.PetDetailComponent), title: 'Pawfect | โปรไฟล์สัตว์เลี้ยง' },
      { path: 'my-payments', loadComponent: () => import('./features/customer/my-bookings/my-bookings.component').then(module => module.MyBookingsComponent), title: 'Pawfect | การชำระเงิน' },
      { path: 'shops', loadChildren: () => import('./features/shop-directory/shop-directory.routes').then(m => m.SHOP_DIRECTORY_ROUTES) },
      { path: 'store', loadChildren: () => import('./features/store/store.routes').then(m => m.STORE_ROUTES) },
      { path: 'shop-admin', loadChildren: () => import('./features/shop-admin/shop-admin.routes').then(m => m.SHOP_ADMIN_ROUTES) }
    ]
  },
  { path: '**', component: AppComponent, title: 'Pawfect' }
];
