import { Routes } from '@angular/router';
import { StorePageComponent } from './store-page.component';
import { ProductDetailPageComponent } from './product-detail-page.component';

/** ระบบสินค้าหน้าร้าน (ฝั่งลูกค้า): /store (รายการสินค้า) และ /store/:id (รายละเอียดสินค้า) */
export const STORE_ROUTES: Routes = [
  { path: '', component: StorePageComponent, title: 'Pawfect | สินค้าสัตว์เลี้ยง' },
  { path: ':id', component: ProductDetailPageComponent, title: 'Pawfect | รายละเอียดสินค้า' }
];
