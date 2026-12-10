import { DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { apiError } from '../../core/api/api-error';
import { ShopApiService } from '../../core/api/shop.service';
import { StoreApiService } from '../../core/api/store.service';
import { UiStateService } from '../../core/ui-state.service';
import {
  PET_TYPE_LABELS, PRODUCT_CATEGORY_LABELS, Product, ProductCategory, ProductPetType, Shop
} from '../../models/shop-admin.model';

/** จัดการสินค้าหน้าร้าน: เพิ่ม แก้ไข ปรับสต็อก เปิด/ปิดขาย ลบ */
@Component({
  selector: 'app-products-page',
  standalone: true,
  imports: [FormsModule, DecimalPipe],
  styleUrl: './shop-admin.css',
  template: `
    <div class="sa-head">
      <div>
        <h2>สินค้าหน้าร้าน</h2>
        <p class="sa-muted">สินค้าที่ปิดขายจะไม่แสดงในหน้า “สินค้า” ของลูกค้า แต่ยังเห็นและแก้ไขได้ที่นี่</p>
      </div>
    </div>

    @if (error()) { <div class="sa-notice bad">{{ error() }}</div> }

    <div class="sa-split">
      <div class="sa-card">
        <div class="sa-toolbar" style="margin-bottom:12px">
          <label class="sa-field">ร้านค้า
            <select name="filterShop" [(ngModel)]="filterShop" (ngModelChange)="load()">
              <option value="">ทุกร้านค้า</option>
              @for (s of shops(); track s.id) { <option [value]="s.id">{{ s.name }}</option> }
            </select>
          </label>
          <label class="sa-field">ค้นหาสินค้า
            <input name="q" [(ngModel)]="q" (ngModelChange)="load()" placeholder="ชื่อสินค้า">
          </label>
        </div>

        @if (!products().length) {
          <p class="sa-empty">ไม่พบสินค้า เพิ่มสินค้าใหม่ได้จากฟอร์มด้านข้าง</p>
        } @else {
          <div class="sa-table-wrap">
            <table class="sa-table">
              <thead><tr><th>สินค้า</th><th class="num">ราคา</th><th class="num">สต็อก</th><th>สถานะ</th><th></th></tr></thead>
              <tbody>
                @for (p of products(); track p.id) {
                  <tr>
                    <td>
                      <strong>{{ p.name }}</strong>
                      <div class="sa-muted">{{ shopName(p.shopId) }}</div>
                      <div class="sa-tags">
                        <span class="sa-pill">{{ pets[p.petType] }}</span>
                        <span class="sa-pill">{{ labels[p.category] }}</span>
                      </div>
                    </td>
                    <td class="num">฿{{ p.price | number: '1.0-0' }}</td>
                    <td class="num">
                      @if (p.stock === 0) { <span class="sa-pill bad">หมด</span> }
                      @else if (p.stock <= 5) { <span class="sa-pill warn">{{ p.stock }}</span> }
                      @else { {{ p.stock }} }
                    </td>
                    <td>@if (p.active) { <span class="sa-pill ok">เปิดขาย</span> } @else { <span class="sa-pill">ปิดขาย</span> }</td>
                    <td>
                      @if (confirmId() === p.id) {
                        <div class="sa-confirm">
                          <span>ลบสินค้านี้?</span>
                          <div class="sa-row-actions">
                            <button type="button" class="button-light sa-btn-sm" (click)="confirmId.set('')">ยกเลิก</button>
                            <button type="button" class="sa-btn-danger" (click)="remove(p)">ยืนยันลบ</button>
                          </div>
                        </div>
                      } @else {
                        <div class="sa-row-actions">
                          <button type="button" class="button-light sa-btn-sm" (click)="edit(p)">แก้ไข</button>
                          <button type="button" class="button-light sa-btn-sm" (click)="confirmId.set(p.id ?? '')">ลบ</button>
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

      <form class="sa-card sa-form" #f="ngForm" (ngSubmit)="save(f)" novalidate>
        <h2>{{ editingId ? 'แก้ไขสินค้า' : 'เพิ่มสินค้าใหม่' }}</h2>
        <label class="sa-field">ร้านค้า
          <select name="shopId" [(ngModel)]="form.shopId" required>
            @for (s of shops(); track s.id) { <option [value]="s.id">{{ s.name }}</option> }
          </select>
        </label>
        <label class="sa-field">ชื่อสินค้า
          <input name="name" [(ngModel)]="form.name" required maxlength="160" #name="ngModel">
          @if (name.invalid && (name.touched || f.submitted)) { <span class="sa-err">กรุณากรอกชื่อสินค้า</span> }
        </label>
        <div class="sa-grid">
          <label class="sa-field">หมวดหมู่
            <select name="category" [(ngModel)]="form.category">
              @for (c of categories; track c) { <option [value]="c">{{ labels[c] }}</option> }
            </select>
          </label>
          <label class="sa-field">ประเภทสัตว์เลี้ยง
            <select name="petType" [(ngModel)]="form.petType">
              @for (t of petTypes; track t) { <option [value]="t">{{ pets[t] }}</option> }
            </select>
          </label>
          <label class="sa-field">ราคา (บาท)
            <input name="price" type="number" min="0" [(ngModel)]="form.price" required>
          </label>
          <label class="sa-field">จำนวนสต็อก
            <input name="stock" type="number" min="0" step="1" [(ngModel)]="form.stock" required>
          </label>
        </div>
        <label class="sa-field">รายละเอียดสินค้า
          <textarea name="description" rows="2" [(ngModel)]="form.description" maxlength="1000"></textarea>
        </label>
        <label class="sa-field">ลิงก์รูปสินค้า (ไม่บังคับ)
          <input name="imageUrl" [(ngModel)]="form.imageUrl" placeholder="https://...">
        </label>
        <label class="sa-check"><input type="checkbox" name="active" [(ngModel)]="form.active"> เปิดขายบนหน้าร้าน</label>
        <div class="sa-actions">
          @if (editingId) { <button type="button" class="button-light" (click)="reset()">ยกเลิกการแก้ไข</button> }
          <button type="submit" class="button-primary" [disabled]="saving()">{{ editingId ? 'บันทึกการแก้ไข' : 'เพิ่มสินค้า' }}</button>
        </div>
      </form>
    </div>
  `
})
export class ProductsPageComponent implements OnInit {
  private readonly shopApi = inject(ShopApiService);
  private readonly api = inject(StoreApiService);
  private readonly ui = inject(UiStateService);

  readonly shops = signal<Shop[]>([]);
  readonly products = signal<Product[]>([]);
  readonly error = signal('');
  readonly saving = signal(false);
  readonly confirmId = signal('');

  readonly categories = Object.keys(PRODUCT_CATEGORY_LABELS) as ProductCategory[];
  readonly petTypes = Object.keys(PET_TYPE_LABELS) as ProductPetType[];
  readonly labels = PRODUCT_CATEGORY_LABELS;
  readonly pets = PET_TYPE_LABELS;

  filterShop = '';
  q = '';
  editingId = '';
  form: Product = this.blank();

  ngOnInit(): void {
    this.shopApi.shops().subscribe({
      next: s => {
        this.shops.set(s);
        if (!this.form.shopId) this.form.shopId = s[0]?.id ?? '';
      }
    });
    this.load();
  }

  private blank(): Product {
    return {
      shopId: this.shops()[0]?.id ?? '', name: '', category: 'FOOD', petType: 'DOG',
      price: 0, stock: 0, description: '', imageUrl: '', active: true
    };
  }

  load(): void {
    this.api.products({ shopId: this.filterShop, q: this.q, includeInactive: true }).subscribe({
      next: p => this.products.set(p),
      error: e => this.error.set(apiError(e, 'โหลดสินค้าไม่สำเร็จ ตรวจว่า Backend เปิดอยู่'))
    });
  }

  shopName(id: string): string { return this.shops().find(s => s.id === id)?.name ?? ''; }

  edit(p: Product): void {
    this.editingId = p.id ?? '';
    this.form = { ...p };
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  reset(): void {
    this.editingId = '';
    this.form = this.blank();
  }

  save(f: NgForm): void {
    if (f.invalid) return;
    this.saving.set(true);
    this.error.set('');
    const wasEditing = !!this.editingId;
    const request = wasEditing ? this.api.updateProduct(this.editingId, this.form) : this.api.createProduct(this.form);
    request.subscribe({
      next: () => {
        this.saving.set(false);
        this.ui.notify(wasEditing ? 'บันทึกการแก้ไขสินค้าแล้ว' : 'เพิ่มสินค้าแล้ว');
        this.reset();
        f.resetForm(this.form);
        this.load();
      },
      error: e => {
        this.saving.set(false);
        this.error.set(apiError(e, 'บันทึกสินค้าไม่สำเร็จ'));
      }
    });
  }

  remove(p: Product): void {
    this.api.deleteProduct(p.id ?? '').subscribe({
      next: () => { this.confirmId.set(''); this.ui.notify('ลบสินค้าแล้ว'); this.load(); },
      error: e => this.error.set(apiError(e, 'ลบสินค้าไม่สำเร็จ'))
    });
  }
}
