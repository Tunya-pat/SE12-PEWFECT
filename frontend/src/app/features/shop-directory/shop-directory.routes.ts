import { Routes } from '@angular/router';
import { ShopDirectoryPageComponent } from './shop-directory-page.component';
import { ShopDetailPageComponent } from './shop-detail-page.component';

/** หน้าร้านค้าสำหรับลูกค้า: /shops (รายการร้านทั้งหมด) และ /shops/:id (รายละเอียดร้าน) */
export const SHOP_DIRECTORY_ROUTES: Routes = [
  { path: '', component: ShopDirectoryPageComponent, title: 'Pawfect | ร้านค้าทั้งหมด' },
  { path: ':id', component: ShopDetailPageComponent, title: 'Pawfect | รายละเอียดร้านค้า' }
];
