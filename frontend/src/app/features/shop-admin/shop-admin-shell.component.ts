import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';

/** กรอบเนื้อหาของส่วนจัดการร้านค้า (S9) */
@Component({
  selector: 'app-shop-admin-shell',
  standalone: true,
  imports: [RouterOutlet],
  styleUrl: './shop-admin.css',
  template: `
    <section class="content-page shop-admin-page">
      <h1>จัดการร้านค้า</h1>
      <router-outlet />
    </section>
  `
})
export class ShopAdminShellComponent {}
