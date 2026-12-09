import { Routes } from '@angular/router';
import { ShopAdminShellComponent } from './shop-admin-shell.component';
import { DashboardPageComponent } from './dashboard-page.component';
import { ShopsPageComponent } from './shops-page.component';
import { ShopFormPageComponent } from './shop-form-page.component';
import { ProductsPageComponent } from './products-page.component';
import { OrdersPageComponent } from './orders-page.component';

/**
 * S9 ระบบจัดการร้านค้า / Dashboard / สินค้า — เส้นทางทั้งหมดอยู่ในไฟล์นี้ (โหลดแบบ lazy จาก app.routes.ts บรรทัดเดียว)
 * เพิ่มหน้าใหม่ของ S9 ที่นี่ ไม่ต้องไปแก้ app.routes.ts
 */
export const SHOP_ADMIN_ROUTES: Routes = [
  {
    path: '',
    component: ShopAdminShellComponent,
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      { path: 'dashboard', component: DashboardPageComponent, title: 'Pawfect | แดชบอร์ดรายได้' },
      { path: 'shops', component: ShopsPageComponent, title: 'Pawfect | จัดการร้านค้า' },
      { path: 'shops/new', component: ShopFormPageComponent, title: 'Pawfect | เพิ่มร้านค้า' },
      { path: 'shops/:id', component: ShopFormPageComponent, title: 'Pawfect | แก้ไขร้านค้า' },
      { path: 'products', component: ProductsPageComponent, title: 'Pawfect | จัดการสินค้า' },
      { path: 'orders', component: OrdersPageComponent, title: 'Pawfect | คำสั่งซื้อสินค้า' }
    ]
  }
];
