import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

/** กรอบของส่วนจัดการร้านค้า (S9): หัวข้อ + แท็บเมนูย่อย + เนื้อหาตาม URL */
@Component({
  selector: 'app-shop-admin-shell',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  styleUrl: './shop-admin.css',
  template: `
    <section class="content-page">
      <p class="kicker">สำหรับเจ้าของร้าน</p>
      <h1>จัดการร้านค้า</h1>
      <p class="page-subtitle">ร้านค้าและบริการ สินค้าและคำสั่งซื้อ และรายได้ของทุกสาขาในที่เดียว</p>
      <nav class="sa-tabs" aria-label="เมนูจัดการร้านค้า">
        <a routerLink="/shop-admin/dashboard" routerLinkActive="on">แดชบอร์ดรายได้</a>
        <a routerLink="/shop-admin/shops" routerLinkActive="on">ร้านค้าและบริการ</a>
        <a routerLink="/shop-admin/products" routerLinkActive="on">สินค้า</a>
        <a routerLink="/shop-admin/orders" routerLinkActive="on">คำสั่งซื้อสินค้า</a>
      </nav>
      <router-outlet />
    </section>
  `
})
export class ShopAdminShellComponent {}
