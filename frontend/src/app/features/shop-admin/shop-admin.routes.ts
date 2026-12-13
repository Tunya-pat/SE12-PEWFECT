import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { AccountApi } from '../../core/api/account-api.service';
import { pagePaths } from '../../page-paths';
import { ShopAdminShellComponent } from './shop-admin-shell.component';
import { DashboardPageComponent } from './dashboard-page.component';
import { ShopsPageComponent } from './shops-page.component';
import { ShopFormPageComponent } from './shop-form-page.component';
import { ProductsPageComponent } from './products-page.component';
import { OrdersPageComponent } from './orders-page.component';

const redirectMerchantToShop: CanActivateFn = () => {
  const router = inject(Router);
  return inject(AccountApi).me().pipe(
    map(profile => profile.role === 'shop'
      ? router.parseUrl(pagePaths.shopDetails)
      : true),
    catchError(() => of(true))
  );
};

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
      { path: 'shops', canActivate: [redirectMerchantToShop], component: ShopsPageComponent, title: 'Pawfect | จัดการร้านค้า' },
      { path: 'shops/new', pathMatch: 'full', redirectTo: pagePaths.shopDetails },
      { path: 'shops/:id', canActivate: [redirectMerchantToShop], component: ShopFormPageComponent, title: 'Pawfect | แก้ไขร้านค้า' },
      { path: 'products', component: ProductsPageComponent, title: 'Pawfect | จัดการสินค้า' },
      { path: 'orders', component: OrdersPageComponent, title: 'Pawfect | คำสั่งซื้อสินค้า' }
    ]
  }
];
