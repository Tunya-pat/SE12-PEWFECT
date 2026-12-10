import { DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { apiError } from '../../core/api/api-error';
import { StoreApiService } from '../../core/api/store.service';
import { CurrentUserService } from '../../core/current-user.service';
import { UiStateService } from '../../core/ui-state.service';
import { StoreCartService } from './store-cart.service';

/** ตะกร้าและฟอร์มสั่งซื้อ ใช้ทั้งหน้ารายการสินค้า (/store) และหน้ารายละเอียดสินค้า (/store/:id) */
@Component({
  selector: 'app-store-cart',
  standalone: true,
  imports: [FormsModule, DecimalPipe, RouterLink],
  styleUrl: './store.css',
  template: `
    <aside class="st-card st-cart" aria-label="ตะกร้าสินค้า">
      <h2>ตะกร้าสินค้า</h2>
      @if (!cart.lines().length) {
        <p class="st-muted">ยังไม่มีสินค้าในตะกร้า</p>
      } @else {
        <ul class="st-lines">
          @for (l of cart.lines(); track l.product.id) {
            <li class="st-line">
              <div>
                <a class="st-line-name" [routerLink]="['/store', l.product.id]">{{ l.product.name }}</a>
                <p class="st-muted">฿{{ l.product.price | number: '1.0-0' }} ต่อชิ้น</p>
              </div>
              <div class="st-qty">
                <button type="button" (click)="cart.setQty(l.product.id, l.quantity - 1)" aria-label="ลดจำนวน">−</button>
                <span>{{ l.quantity }}</span>
                <button type="button" (click)="cart.setQty(l.product.id, l.quantity + 1)"
                        [disabled]="l.quantity >= l.product.stock" aria-label="เพิ่มจำนวน">+</button>
              </div>
            </li>
          }
        </ul>
        <div class="st-total"><span>รวมทั้งหมด</span><strong>฿{{ cart.total() | number: '1.0-0' }}</strong></div>
        <label class="st-field">ชื่อผู้รับ
          <input name="customerName" [(ngModel)]="customerName" autocomplete="name">
        </label>
        <label class="st-field">เบอร์โทร
          <input name="phone" [(ngModel)]="phone" inputmode="tel" autocomplete="tel">
        </label>
        @if (orderError()) { <div class="st-notice">{{ orderError() }}</div> }
        <button type="button" class="button-primary" [disabled]="busy() || !customerName.trim()" (click)="submit()">ยืนยันการสั่งซื้อ</button>
      }
    </aside>
  `
})
export class StoreCartComponent implements OnInit {
  private readonly api = inject(StoreApiService);
  private readonly currentUser = inject(CurrentUserService);
  private readonly ui = inject(UiStateService);
  readonly cart = inject(StoreCartService);

  /** แจ้งหน้าที่ครอบอยู่ให้โหลดสินค้า/สต็อกใหม่หลังสั่งซื้อสำเร็จ */
  readonly ordered = output<void>();

  readonly busy = signal(false);
  readonly orderError = signal('');
  customerName = '';
  phone = '';

  ngOnInit(): void {
    // ใช้ผู้ใช้ปัจจุบันของทั้งเว็บ (placeholder จนกว่าจะมีระบบ login) เป็นค่าเริ่มต้นของชื่อผู้รับ
    this.currentUser.ensureLoaded().then(() => {
      if (!this.customerName) this.customerName = this.currentUser.user()?.name ?? '';
    }).catch(() => undefined);
  }

  submit(): void {
    this.busy.set(true);
    this.orderError.set('');
    this.api.placeOrder({
      userId: this.currentUser.user()?.id,
      customerName: this.customerName,
      phone: this.phone,
      items: this.cart.lines().map(l => ({ productId: l.product.id ?? '', quantity: l.quantity }))
    }).pipe(finalize(() => this.busy.set(false))).subscribe({
      next: order => {
        this.cart.clear();
        this.ui.notify(`สั่งซื้อสำเร็จ รหัสคำสั่งซื้อ ${order.id}`);
        this.ordered.emit();
      },
      error: e => this.orderError.set(apiError(e, 'สั่งซื้อไม่สำเร็จ ลองใหม่อีกครั้ง'))
    });
  }
}
