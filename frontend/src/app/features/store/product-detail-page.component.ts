import { DecimalPipe } from '@angular/common';
import { Component, Input, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { apiError } from '../../core/api/api-error';
import { ShopApiService } from '../../core/api/shop.service';
import { StoreApiService } from '../../core/api/store.service';
import { UiStateService } from '../../core/ui-state.service';
import {
  PET_TYPE_LABELS, PRODUCT_CATEGORY_ICONS, PRODUCT_CATEGORY_LABELS, Product, Shop
} from '../../models/shop-admin.model';
import { StoreCartComponent } from './store-cart.component';
import { StoreCartService } from './store-cart.service';

/** รายละเอียดสินค้าเต็ม (/store/:id): รูป ราคา สต็อก รายละเอียด ร้านที่ขาย เลือกจำนวนแล้วใส่ตะกร้า และสินค้าอื่นจากร้านเดียวกัน */
@Component({
  selector: 'app-product-detail-page',
  standalone: true,
  imports: [RouterLink, DecimalPipe, StoreCartComponent],
  styleUrl: './store.css',
  template: `
    <section class="content-page">
      <a class="st-back" routerLink="/store">← กลับหน้าสินค้า</a>

      @if (error()) {
        <div class="st-notice">{{ error() }}</div>
      } @else if (product(); as p) {
        <div class="st-layout">
          <div>
            <div class="st-detail">
              <div class="st-hero-img">
                @if (p.imageUrl) { <img [src]="p.imageUrl" [alt]="p.name"> }
                @else { <span aria-hidden="true">{{ icons[p.category] }}</span> }
              </div>

              <div class="st-detail-info">
                <div class="st-tags">
                  <span class="st-pill">{{ pets[p.petType] }}</span>
                  <span class="st-pill">{{ labels[p.category] }}</span>
                </div>
                <h1>{{ p.name }}</h1>
                @if (shop(); as s) {
                  <p class="st-muted">จำหน่ายโดย <a class="st-title-link" [routerLink]="['/shops', s.id]">{{ s.name }}</a></p>
                }
                <p class="st-big-price">฿{{ p.price | number: '1.0-0' }}</p>

                @if (!p.active) {
                  <div class="st-notice">สินค้านี้ปิดการขายแล้ว</div>
                } @else if (p.stock === 0) {
                  <p><span class="st-pill bad">สินค้าหมด</span></p>
                } @else {
                  <p class="st-stock">
                    @if (p.stock <= 5) { <span class="st-pill warn">เหลือเพียง {{ p.stock }} ชิ้น</span> }
                    @else { <span class="st-pill ok">พร้อมจำหน่าย เหลือ {{ p.stock }} ชิ้น</span> }
                  </p>
                  <div class="st-add">
                    <div class="st-qty">
                      <button type="button" (click)="change(-1, p)" [disabled]="qty() <= 1" aria-label="ลดจำนวน">−</button>
                      <span aria-live="polite">{{ qty() }}</span>
                      <button type="button" (click)="change(1, p)" [disabled]="qty() >= p.stock" aria-label="เพิ่มจำนวน">+</button>
                    </div>
                    <button type="button" class="button-primary" (click)="add(p)">ใส่ตะกร้า</button>
                  </div>
                }

                <h2 class="st-h2">รายละเอียดสินค้า</h2>
                <p class="st-desc">{{ p.description || 'ร้านยังไม่ได้เพิ่มรายละเอียดสินค้า' }}</p>

                <dl class="st-facts">
                  <div><dt>หมวดหมู่</dt><dd>{{ labels[p.category] }}</dd></div>
                  <div><dt>เหมาะกับ</dt><dd>{{ pets[p.petType] }}</dd></div>
                  @if (shop(); as s) { <div><dt>ร้านค้า</dt><dd>{{ s.name }}</dd></div> }
                </dl>
              </div>
            </div>

            @if (related().length) {
              <h2 class="st-h2 st-related-title">สินค้าอื่นจากร้านเดียวกัน</h2>
              <div class="st-grid">
                @for (r of related(); track r.id) {
                  <article class="st-product">
                    <a class="st-thumb" [routerLink]="['/store', r.id]" [attr.aria-label]="'ดูรายละเอียด ' + r.name" tabindex="-1">
                      @if (r.imageUrl) { <img [src]="r.imageUrl" alt=""> } @else { <span aria-hidden="true">{{ icons[r.category] }}</span> }
                    </a>
                    <div class="st-body">
                      <h3><a class="st-title-link" [routerLink]="['/store', r.id]">{{ r.name }}</a></h3>
                      <strong class="st-price">฿{{ r.price | number: '1.0-0' }}</strong>
                    </div>
                  </article>
                }
              </div>
            }
          </div>

          <app-store-cart (ordered)="reload()" />
        </div>
      } @else {
        <p class="st-empty">กำลังโหลดสินค้า...</p>
      }
    </section>
  `
})
export class ProductDetailPageComponent {
  private readonly api = inject(StoreApiService);
  private readonly shopApi = inject(ShopApiService);
  private readonly ui = inject(UiStateService);
  private readonly cart = inject(StoreCartService);

  readonly product = signal<Product | null>(null);
  readonly shop = signal<Shop | null>(null);
  readonly others = signal<Product[]>([]);
  readonly error = signal('');
  readonly qty = signal(1);
  readonly related = computed(() => this.others().filter(p => p.id !== this.product()?.id).slice(0, 4));

  readonly labels = PRODUCT_CATEGORY_LABELS;
  readonly icons = PRODUCT_CATEGORY_ICONS;
  readonly pets = PET_TYPE_LABELS;

  private currentId = '';

  /** มาจาก :id ใน URL (ผูกอัตโนมัติด้วย withComponentInputBinding) โหลดใหม่ทุกครั้งที่ id เปลี่ยน */
  @Input() set id(value: string) {
    this.currentId = value;
    this.product.set(null);
    this.shop.set(null);
    this.others.set([]);
    this.qty.set(1);
    this.reload();
  }

  /** โหลดสินค้าใหม่ (เรียกหลังสั่งซื้อสำเร็จเพื่ออัปเดตสต็อก) */
  reload(): void {
    this.error.set('');
    this.api.product(this.currentId).subscribe({
      next: p => {
        this.product.set(p);
        this.qty.set(Math.max(1, Math.min(this.qty(), p.stock)));
        this.shopApi.shop(p.shopId).subscribe({ next: s => this.shop.set(s), error: () => this.shop.set(null) });
        this.api.products({ shopId: p.shopId }).subscribe({ next: o => this.others.set(o), error: () => this.others.set([]) });
      },
      error: e => this.error.set(apiError(e, 'ไม่พบสินค้านี้'))
    });
  }

  change(delta: number, p: Product): void {
    this.qty.set(Math.max(1, Math.min(this.qty() + delta, p.stock)));
  }

  add(p: Product): void {
    this.cart.add(p, this.qty());
    this.ui.notify(`เพิ่ม “${p.name}” ${this.qty()} ชิ้นลงตะกร้าแล้ว`);
  }
}
