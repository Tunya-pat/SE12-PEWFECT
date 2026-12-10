import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { apiError } from '../../core/api/api-error';
import { ShopApiService } from '../../core/api/shop.service';
import { Shop } from '../../models/shop-admin.model';

@Component({
  selector: 'app-shops-page',
  standalone: true,
  imports: [FormsModule, RouterLink],
  styleUrl: './shop-admin.css',
  template: `
    <div class="sa-head">
      <div>
        <h2>ร้านค้าและบริการ</h2>
        <p class="sa-muted">เพิ่ม แก้ไข หรือลบร้านค้า และตั้งค่าบริการอาบน้ำตัดขน/ห้องฝากเลี้ยงของแต่ละร้านได้ในหน้าแก้ไขร้าน</p>
      </div>
      <div class="sa-toolbar">
        <label class="sa-field">ค้นหาร้านค้า
          <input name="q" [(ngModel)]="q" (ngModelChange)="load()" placeholder="ชื่อหรือที่อยู่">
        </label>
        <a class="button-primary" routerLink="/shop-admin/shops/new">+ เพิ่มร้านค้า</a>
      </div>
    </div>

    @if (error()) { <div class="sa-notice bad">{{ error() }}</div> }

    <div class="sa-card">
      @if (!shops().length) {
        <p class="sa-empty">ยังไม่มีร้านค้า กด “เพิ่มร้านค้า” เพื่อเริ่มต้น</p>
      } @else {
        <div class="sa-table-wrap">
          <table class="sa-table">
            <thead><tr><th>ร้านค้า</th><th>เวลาทำการ</th><th>สถานะ</th><th></th></tr></thead>
            <tbody>
              @for (s of shops(); track s.id) {
                <tr>
                  <td>
                    <strong>{{ s.name }}</strong>
                    <div class="sa-muted">{{ s.address }}</div>
                    <div class="sa-muted">{{ s.phone }}</div>
                  </td>
                  <td>{{ s.openingHours }}</td>
                  <td>
                    @if (s.status === 'OPEN') { <span class="sa-pill ok">เปิดให้บริการ</span> }
                    @else { <span class="sa-pill bad">ปิดชั่วคราว</span> }
                  </td>
                  <td>
                    @if (confirmId() === s.id) {
                      <div class="sa-confirm">
                        <span>ลบร้านนี้พร้อมสินค้า บริการ และห้องของร้าน?</span>
                        <div class="sa-row-actions">
                          <button type="button" class="button-light sa-btn-sm" (click)="confirmId.set('')">ยกเลิก</button>
                          <button type="button" class="sa-btn-danger" (click)="remove(s)">ยืนยันลบ</button>
                        </div>
                      </div>
                    } @else {
                      <div class="sa-row-actions">
                        <a class="button-light sa-btn-sm" [routerLink]="['/shops', s.id]">ดูหน้าร้าน</a>
                        <a class="button-light sa-btn-sm" [routerLink]="['/shop-admin/shops', s.id]">แก้ไข</a>
                        <button type="button" class="button-light sa-btn-sm" (click)="confirmId.set(s.id ?? '')">ลบ</button>
                      </div>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>
  `
})
export class ShopsPageComponent implements OnInit {
  private readonly api = inject(ShopApiService);

  readonly shops = signal<Shop[]>([]);
  readonly error = signal('');
  readonly confirmId = signal('');
  q = '';

  ngOnInit(): void { this.load(); }

  load(): void {
    this.api.shops(this.q).subscribe({
      next: s => { this.shops.set(s); this.error.set(''); },
      error: e => this.error.set(apiError(e, 'โหลดร้านค้าไม่สำเร็จ ตรวจว่า Backend เปิดอยู่'))
    });
  }

  remove(s: Shop): void {
    this.api.deleteShop(s.id ?? '').subscribe({
      next: () => { this.confirmId.set(''); this.error.set(''); this.load(); },
      error: e => { this.confirmId.set(''); this.error.set(apiError(e, 'ลบร้านค้าไม่สำเร็จ')); }
    });
  }
}
