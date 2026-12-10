import { DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { apiError } from '../../core/api/api-error';
import { ShopApiService } from '../../core/api/shop.service';
import { ShopSummary } from '../../models/shop-admin.model';

type Kind = 'ALL' | 'SERVICE' | 'ROOM' | 'PRODUCT';

/** หน้า "ร้านค้า" สำหรับลูกค้า (/shops): การ์ดร้านค้าทุกสาขา ค้นหา/กรองได้ กดเข้าดูรายละเอียดร้าน */
@Component({
  selector: 'app-shop-directory-page',
  standalone: true,
  imports: [FormsModule, RouterLink, DecimalPipe],
  styleUrl: './shop-directory.css',
  template: `
    <section class="content-page">
      <span class="kicker">ร้านค้าในเครือ</span>
      <h1>ร้านอาบน้ำตัดขนและรับฝากเลี้ยง</h1>
      <p class="page-subtitle">เลือกร้านที่ใช่สำหรับน้อง ๆ ดูบริการ ราคา และสินค้าของแต่ละร้านได้ครบในที่เดียว</p>

      <div class="sd-tools">
        <label class="sd-search">
          <input name="q" type="search" [ngModel]="q()" (ngModelChange)="q.set($event)" placeholder="ค้นหาชื่อร้านหรือที่อยู่" aria-label="ค้นหาร้านค้า">
        </label>
        <label class="sd-check">
          <input type="checkbox" name="onlyOpen" [ngModel]="onlyOpen()" (ngModelChange)="onlyOpen.set($event)"> เฉพาะร้านที่เปิดอยู่
        </label>
      </div>

      <div class="sd-chips" role="group" aria-label="กรองตามบริการ">
        @for (c of kinds; track c.key) {
          <button type="button" class="sd-chip" [class.on]="kind() === c.key" (click)="kind.set(c.key)">{{ c.label }}</button>
        }
      </div>

      @if (error()) { <div class="sd-notice">{{ error() }}</div> }

      @if (loading()) {
        <p class="sd-empty">กำลังโหลดร้านค้า...</p>
      } @else if (!visible().length) {
        <p class="sd-empty">ไม่พบร้านค้าตามเงื่อนไขที่เลือก ลองเปลี่ยนคำค้นหาหรือตัวกรอง</p>
      } @else {
        <p class="sd-count">พบ {{ visible().length }} ร้านค้า</p>
        <div class="sd-grid">
          @for (s of visible(); track s.id) {
            <article class="sd-card">
              <div class="sd-cover" [attr.data-tone]="tone(s.id)">
                @if (s.imageUrl) { <img [src]="s.imageUrl" alt=""> } @else { <span class="sd-emoji" aria-hidden="true">🐾</span> }
                <span class="sd-status" [class.closed]="s.status !== 'OPEN'">{{ s.status === 'OPEN' ? 'เปิดให้บริการ' : 'ปิดชั่วคราว' }}</span>
              </div>
              <div class="sd-body">
                <h3><a class="sd-link" [routerLink]="['/shops', s.id]">{{ s.name }}</a></h3>
                <p class="sd-meta clamp"><span aria-hidden="true">📍</span><span>{{ s.address }}</span></p>
                @if (s.openingHours) { <p class="sd-meta"><span aria-hidden="true">🕘</span><span>{{ s.openingHours }}</span></p> }
                <div class="sd-offers">
                  @if (s.serviceCount > 0 && s.minServicePrice !== null) {
                    <span class="sd-offer">อาบน้ำตัดขน เริ่ม ฿{{ s.minServicePrice | number: '1.0-0' }}</span>
                  }
                  @if (s.roomTypeCount > 0 && s.minRoomPrice !== null) {
                    <span class="sd-offer">ฝากเลี้ยง เริ่ม ฿{{ s.minRoomPrice | number: '1.0-0' }}/คืน</span>
                  }
                  @if (s.productCount > 0) { <span class="sd-offer">สินค้า {{ s.productCount }} รายการ</span> }
                </div>
                <span class="sd-go" aria-hidden="true">ดูรายละเอียดร้าน →</span>
              </div>
            </article>
          }
        </div>
      }
    </section>
  `
})
export class ShopDirectoryPageComponent implements OnInit {
  private readonly api = inject(ShopApiService);

  readonly shops = signal<ShopSummary[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly q = signal('');
  readonly kind = signal<Kind>('ALL');
  readonly onlyOpen = signal(false);

  readonly kinds: { key: Kind; label: string }[] = [
    { key: 'ALL', label: 'ทั้งหมด' },
    { key: 'SERVICE', label: 'อาบน้ำตัดขน' },
    { key: 'ROOM', label: 'ฝากเลี้ยง' },
    { key: 'PRODUCT', label: 'มีสินค้าจำหน่าย' }
  ];

  readonly visible = computed(() => {
    const needle = this.q().trim().toLowerCase();
    const kind = this.kind();
    return this.shops().filter(s => {
      if (this.onlyOpen() && s.status !== 'OPEN') return false;
      if (kind === 'SERVICE' && s.serviceCount === 0) return false;
      if (kind === 'ROOM' && s.roomTypeCount === 0) return false;
      if (kind === 'PRODUCT' && s.productCount === 0) return false;
      return !needle || s.name.toLowerCase().includes(needle) || s.address.toLowerCase().includes(needle);
    });
  });

  ngOnInit(): void {
    this.api.directory().subscribe({
      next: s => { this.shops.set(s); this.loading.set(false); },
      error: e => { this.error.set(apiError(e, 'โหลดร้านค้าไม่สำเร็จ ตรวจว่า Backend เปิดอยู่')); this.loading.set(false); }
    });
  }

  /** เลือกโทนสีปกร้านจาก id (ร้านเดิมได้สีเดิมเสมอ) */
  tone(id: string): number {
    let sum = 0;
    for (const ch of id) sum += ch.charCodeAt(0);
    return sum % 4;
  }
}
