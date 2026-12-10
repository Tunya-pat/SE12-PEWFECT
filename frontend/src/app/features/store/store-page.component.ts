import { DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { apiError } from '../../core/api/api-error';
import { ShopApiService } from '../../core/api/shop.service';
import { StoreApiService } from '../../core/api/store.service';
import {
  PET_TYPE_LABELS, PRODUCT_CATEGORY_ICONS, PRODUCT_CATEGORY_LABELS, Product, ProductCategory, ProductPetType, Shop
} from '../../models/shop-admin.model';
import { StoreCartComponent } from './store-cart.component';
import { StoreCartService } from './store-cart.service';

/** หน้าสินค้าสำหรับลูกค้า (/store): ค้นหา/กรองสินค้า กดเข้าดูรายละเอียด ใส่ตะกร้า และสั่งซื้อ */
@Component({
  selector: 'app-store-page',
  standalone: true,
  imports: [FormsModule, RouterLink, DecimalPipe, StoreCartComponent],
  styleUrl: './store.css',
  template: `
    <section class="content-page">
      <span class="kicker">ร้านค้าในเครือ</span>
      <h1>สินค้าสำหรับสัตว์เลี้ยง</h1>
      <p class="page-subtitle">อาหาร ของเล่น และอุปกรณ์ดูแลน้อง ๆ จากร้านอาบน้ำตัดขนและรับฝากเลี้ยงในระบบ กดที่สินค้าเพื่อดูรายละเอียดเต็ม</p>

      <div class="st-layout">
        <div>
          <form class="st-card st-filters" (ngSubmit)="load()">
            <label class="st-field">ร้านค้า
              <select name="shopId" [(ngModel)]="shopId" (ngModelChange)="load()">
                <option value="">ทุกร้านค้า</option>
                @for (s of shops(); track s.id) { <option [value]="s.id">{{ s.name }}</option> }
              </select>
            </label>
            <label class="st-field">ประเภทสัตว์เลี้ยง
              <select name="petType" [(ngModel)]="petType" (ngModelChange)="load()">
                <option value="">ทุกประเภท</option>
                @for (t of petTypes; track t) { <option [value]="t">{{ pets[t] }}</option> }
              </select>
            </label>
            <label class="st-field">ค้นหาชื่อสินค้า
              <input name="q" [(ngModel)]="q" (ngModelChange)="load()" placeholder="เช่น อาหารแมว">
            </label>
          </form>

          <div class="st-cats" role="group" aria-label="หมวดหมู่สินค้า">
            <button type="button" class="st-cat" [class.on]="category === ''" (click)="pick('')">ทั้งหมด</button>
            @for (c of categories; track c) {
              <button type="button" class="st-cat" [class.on]="category === c" (click)="pick(c)">
                <span aria-hidden="true">{{ icons[c] }}</span> {{ labels[c] }}
              </button>
            }
          </div>

          @if (error()) { <div class="st-notice">{{ error() }}</div> }

          @if (loading()) {
            <p class="st-empty">กำลังโหลดสินค้า...</p>
          } @else if (!products().length) {
            <p class="st-empty">ไม่พบสินค้าตามเงื่อนไขที่เลือก ลองเปลี่ยนหมวดหมู่หรือคำค้นหา</p>
          } @else {
            <div class="st-grid">
              @for (p of products(); track p.id) {
                <article class="st-product">
                  <a class="st-thumb" [routerLink]="['/store', p.id]" [attr.aria-label]="'ดูรายละเอียด ' + p.name" tabindex="-1">
                    @if (p.imageUrl) { <img [src]="p.imageUrl" alt=""> }
                    @else { <span aria-hidden="true">{{ icons[p.category] }}</span> }
                  </a>
                  <div class="st-body">
                    <h3><a class="st-title-link" [routerLink]="['/store', p.id]">{{ p.name }}</a></h3>
                    <p class="st-muted">{{ shopName(p.shopId) }}</p>
                    <div class="st-tags">
                      <span class="st-pill">{{ pets[p.petType] }}</span>
                      <span class="st-pill">{{ labels[p.category] }}</span>
                    </div>
                    <p class="st-muted st-clamp">{{ p.description }}</p>
                    <div class="st-buy">
                      <strong class="st-price">฿{{ p.price | number: '1.0-0' }}</strong>
                      @if (p.stock === 0) { <span class="st-pill bad">สินค้าหมด</span> }
                      @else if (p.stock <= 5) { <span class="st-pill warn">เหลือ {{ p.stock }} ชิ้น</span> }
                      <button type="button" class="button-primary st-sm" [disabled]="p.stock === 0" (click)="cart.add(p)">ใส่ตะกร้า</button>
                    </div>
                  </div>
                </article>
              }
            </div>
          }
        </div>

        <app-store-cart (ordered)="load()" />
      </div>
    </section>
  `
})
export class StorePageComponent implements OnInit {
  private readonly shopApi = inject(ShopApiService);
  private readonly api = inject(StoreApiService);
  readonly cart = inject(StoreCartService);

  readonly shops = signal<Shop[]>([]);
  readonly products = signal<Product[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');

  readonly categories = Object.keys(PRODUCT_CATEGORY_LABELS) as ProductCategory[];
  readonly petTypes = Object.keys(PET_TYPE_LABELS) as ProductPetType[];
  readonly labels = PRODUCT_CATEGORY_LABELS;
  readonly icons = PRODUCT_CATEGORY_ICONS;
  readonly pets = PET_TYPE_LABELS;

  shopId = '';
  petType = '';
  category = '';
  q = '';

  ngOnInit(): void {
    this.shopApi.shops().subscribe({ next: s => this.shops.set(s) });
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set('');
    this.api.products({ shopId: this.shopId, category: this.category, petType: this.petType, q: this.q }).subscribe({
      next: p => { this.products.set(p); this.loading.set(false); },
      error: e => { this.error.set(apiError(e, 'โหลดสินค้าไม่สำเร็จ ตรวจว่า Backend เปิดอยู่')); this.loading.set(false); }
    });
  }

  pick(category: string): void {
    this.category = category;
    this.load();
  }

  shopName(id: string): string { return this.shops().find(s => s.id === id)?.name ?? ''; }
}
