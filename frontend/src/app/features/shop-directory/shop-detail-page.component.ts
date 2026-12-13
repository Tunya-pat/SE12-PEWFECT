import { DecimalPipe } from '@angular/common';
import { Component, Input, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { apiError } from '../../core/api/api-error';
import { ShopApiService } from '../../core/api/shop.service';
import { StoreApiService } from '../../core/api/store.service';
import { PRODUCT_CATEGORY_ICONS, Product, RoomType, ServiceOffering, Shop } from '../../models/shop-admin.model';

/** รายละเอียดร้านสำหรับลูกค้า (/shops/:id): ข้อมูลร้าน บริการ ห้องฝากเลี้ยง และสินค้าของร้าน */
@Component({
  selector: 'app-shop-detail-page',
  standalone: true,
  imports: [RouterLink, DecimalPipe],
  styleUrl: './shop-directory.css',
  template: `
    <section class="content-page sd-detail-page">
      <a class="sd-back" routerLink="/shops">← ร้านค้าทั้งหมด</a>

      @if (error()) {
        <div class="sd-notice">{{ error() }}</div>
      } @else if (shop(); as s) {
        <div class="sd-detail">
          <div>
            <div class="sd-hero" [attr.data-tone]="tone()">
              @if (s.imageUrl) { <img [src]="s.imageUrl" [alt]="'รูปร้าน ' + s.name"> } @else { <span class="sd-emoji" aria-hidden="true">🐾</span> }
            </div>
            <div class="sd-title">
              <h1>{{ s.name }}</h1>
              <span class="sd-status-inline" [class.closed]="s.status !== 'OPEN'">{{ s.status === 'OPEN' ? 'เปิดให้บริการ' : 'ปิดชั่วคราว' }}</span>
            </div>
            @if (s.description) { <p class="sd-about">{{ s.description }}</p> }

            @if (services().length) {
              <div class="sd-section">
                <h2>บริการอาบน้ำ / ตัดขน</h2>
                <div class="sd-offer-grid">
                  @for (v of services(); track v.id) {
                    <div class="sd-offer-card">
                      <h3>{{ v.name }}</h3>
                      @if (v.description) { <p class="sd-muted">{{ v.description }}</p> }
                      <p class="sd-price">฿{{ v.price | number: '1.0-0' }} <small>ใช้เวลาประมาณ {{ v.durationMinutes }} นาที</small></p>
                    </div>
                  }
                </div>
              </div>
            }

            @if (rooms().length) {
              <div class="sd-section">
                <h2>ห้องฝากเลี้ยง</h2>
                <div class="sd-offer-grid">
                  @for (r of rooms(); track r.id) {
                    <div class="sd-offer-card">
                      <h3>{{ r.name }}</h3>
                      @if (r.description) { <p class="sd-muted">{{ r.description }}</p> }
                      <p class="sd-price">฿{{ r.pricePerNight | number: '1.0-0' }} <small>ต่อคืน · {{ r.roomCount }} ห้อง</small></p>
                    </div>
                  }
                </div>
              </div>
            }

            @if (products().length) {
              <div class="sd-section">
                <h2>สินค้าจากร้านนี้</h2>
                <div class="sd-products">
                  @for (p of products(); track p.id) {
                    <article class="sd-mini">
                      <div class="thumb">
                        @if (p.imageUrl) { <img [src]="p.imageUrl" alt=""> } @else { <span aria-hidden="true">{{ icons[p.category] }}</span> }
                      </div>
                      <div class="info">
                        <h3><a class="sd-link" [routerLink]="['/store', p.id]">{{ p.name }}</a></h3>
                        <p class="sd-price">฿{{ p.price | number: '1.0-0' }}</p>
                      </div>
                    </article>
                  }
                </div>
              </div>
            }

            @if (!services().length && !rooms().length && !products().length) {
              <p class="sd-empty">ร้านนี้ยังไม่ได้เพิ่มบริการหรือสินค้า</p>
            }
          </div>

          <aside class="sd-info" aria-label="ข้อมูลร้าน">
            <h2>ข้อมูลร้าน</h2>
            <dl>
              <div><dt>ที่อยู่</dt><dd>{{ s.address }}</dd></div>
              @if (s.phone) { <div><dt>โทรศัพท์</dt><dd><a [href]="'tel:' + s.phone">{{ s.phone }}</a></dd></div> }
              @if (s.openingHours) { <div><dt>เวลาทำการ</dt><dd>{{ s.openingHours }}</dd></div> }
              <div><dt>สถานะ</dt><dd>{{ s.status === 'OPEN' ? 'เปิดให้บริการ' : 'ปิดชั่วคราว' }}</dd></div>
            </dl>
          </aside>
        </div>
      } @else {
        <p class="sd-empty">กำลังโหลดข้อมูลร้าน...</p>
      }
    </section>
  `
})
export class ShopDetailPageComponent {
  private readonly shopApi = inject(ShopApiService);
  private readonly storeApi = inject(StoreApiService);

  readonly shop = signal<Shop | null>(null);
  readonly services = signal<ServiceOffering[]>([]);
  readonly rooms = signal<RoomType[]>([]);
  readonly products = signal<Product[]>([]);
  readonly error = signal('');
  readonly icons = PRODUCT_CATEGORY_ICONS;
  readonly tone = computed(() => {
    let sum = 0;
    for (const ch of this.shop()?.id ?? '') sum += ch.charCodeAt(0);
    return sum % 4;
  });

  /** มาจาก :id ใน URL (ผูกอัตโนมัติด้วย withComponentInputBinding) โหลดใหม่ทุกครั้งที่ id เปลี่ยน */
  @Input() set id(value: string) {
    this.shop.set(null);
    this.error.set('');
    this.shopApi.shop(value).subscribe({
      next: s => this.shop.set(s),
      error: e => this.error.set(apiError(e, 'ไม่พบร้านค้านี้'))
    });
    this.shopApi.services(value, true).subscribe({ next: s => this.services.set(s), error: () => this.services.set([]) });
    this.shopApi.roomTypes(value, true).subscribe({ next: r => this.rooms.set(r), error: () => this.rooms.set([]) });
    this.storeApi.products({ shopId: value }).subscribe({ next: p => this.products.set(p), error: () => this.products.set([]) });
  }
}
