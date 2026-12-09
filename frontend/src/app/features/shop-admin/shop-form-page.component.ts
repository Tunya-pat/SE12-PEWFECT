import { Component, Input, OnInit, inject, signal } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { apiError } from '../../core/api/api-error';
import { ShopApiService } from '../../core/api/shop.service';
import { UiStateService } from '../../core/ui-state.service';
import { Shop } from '../../models/shop-admin.model';
import { RoomTypePanelComponent, ServiceCatalogPanelComponent } from './catalog-panels.component';

/** เพิ่ม/แก้ไขร้านค้า (/shop-admin/shops/new และ /shop-admin/shops/:id) ตอนแก้ไขจะมีส่วนตั้งค่าบริการและห้องฝากเลี้ยงด้านล่าง */
@Component({
  selector: 'app-shop-form-page',
  standalone: true,
  imports: [FormsModule, RouterLink, ServiceCatalogPanelComponent, RoomTypePanelComponent],
  styleUrl: './shop-admin.css',
  template: `
    <div class="sa-head">
      <h2>{{ id ? 'แก้ไขร้านค้า' : 'เพิ่มร้านค้า' }}</h2>
      <div class="sa-row-actions">
        @if (id) { <a class="button-light sa-btn-sm" [routerLink]="['/shops', id]">ดูหน้าร้านของลูกค้า</a> }
        <a class="button-light sa-btn-sm" routerLink="/shop-admin/shops">← กลับรายการร้านค้า</a>
      </div>
    </div>

    @if (error()) { <div class="sa-notice bad">{{ error() }}</div> }

    <form class="sa-card sa-form" #f="ngForm" (ngSubmit)="save(f)" novalidate>
      <label class="sa-field">ชื่อร้านค้า
        <input name="name" [(ngModel)]="shop.name" required maxlength="120" #name="ngModel">
        @if (name.invalid && (name.touched || f.submitted)) { <span class="sa-err">กรุณากรอกชื่อร้านค้า</span> }
      </label>
      <label class="sa-field">รายละเอียดร้าน
        <textarea name="description" rows="3" [(ngModel)]="shop.description" maxlength="1000"></textarea>
      </label>
      <label class="sa-field">ที่อยู่
        <input name="address" [(ngModel)]="shop.address" required maxlength="300" #address="ngModel">
        @if (address.invalid && (address.touched || f.submitted)) { <span class="sa-err">กรุณากรอกที่อยู่ร้านค้า</span> }
      </label>
      <div class="sa-grid">
        <label class="sa-field">เบอร์โทร
          <input name="phone" [(ngModel)]="shop.phone" inputmode="tel" maxlength="40">
        </label>
        <label class="sa-field">เวลาทำการ
          <input name="openingHours" [(ngModel)]="shop.openingHours" placeholder="เช่น ทุกวัน 09:00-19:00" maxlength="120">
        </label>
        <label class="sa-field">สถานะร้าน
          <select name="status" [(ngModel)]="shop.status">
            <option value="OPEN">เปิดให้บริการ</option>
            <option value="CLOSED">ปิดชั่วคราว</option>
          </select>
        </label>
      </div>
      <label class="sa-field">ลิงก์รูปปกร้าน (ไม่บังคับ)
        <input name="imageUrl" [(ngModel)]="shop.imageUrl" placeholder="https://..." maxlength="500">
        <span class="sa-muted">ถ้าว่าง หน้า “ร้านค้า” ของลูกค้าจะแสดงปกไล่สีให้อัตโนมัติ</span>
      </label>
      <div class="sa-actions">
        <a class="button-light" routerLink="/shop-admin/shops">ยกเลิก</a>
        <button type="submit" class="button-primary" [disabled]="saving()">บันทึกร้านค้า</button>
      </div>
    </form>

    @if (id; as shopId) {
      <div class="sa-two">
        <app-service-catalog-panel [shopId]="shopId" />
        <app-room-type-panel [shopId]="shopId" />
      </div>
    } @else {
      <p class="sa-muted" style="margin-top:14px">บันทึกร้านค้าก่อน แล้วจะตั้งค่าบริการอาบน้ำตัดขนและห้องฝากเลี้ยงของร้านได้</p>
    }
  `
})
export class ShopFormPageComponent implements OnInit {
  private readonly api = inject(ShopApiService);
  private readonly router = inject(Router);
  private readonly ui = inject(UiStateService);

  /** มาจาก :id ใน URL (ผูกอัตโนมัติด้วย withComponentInputBinding) ว่างเมื่อเพิ่มร้านใหม่ */
  @Input() id?: string;

  shop: Shop = { name: '', description: '', address: '', phone: '', openingHours: '', status: 'OPEN' };
  readonly saving = signal(false);
  readonly error = signal('');

  ngOnInit(): void {
    if (this.id) {
      this.api.shop(this.id).subscribe({
        next: s => (this.shop = s),
        error: e => this.error.set(apiError(e, 'ไม่พบร้านค้า'))
      });
    }
  }

  save(f: NgForm): void {
    if (f.invalid) return;
    this.saving.set(true);
    this.error.set('');
    const request = this.id ? this.api.updateShop(this.id, this.shop) : this.api.createShop(this.shop);
    request.subscribe({
      next: saved => {
        this.saving.set(false);
        this.ui.notify(this.id ? 'บันทึกร้านค้าแล้ว' : 'เพิ่มร้านค้าแล้ว ตั้งค่าบริการและห้องของร้านได้ด้านล่าง');
        if (!this.id) this.router.navigate(['/shop-admin/shops', saved.id]);
      },
      error: e => {
        this.saving.set(false);
        this.error.set(apiError(e, 'บันทึกร้านค้าไม่สำเร็จ'));
      }
    });
  }
}
