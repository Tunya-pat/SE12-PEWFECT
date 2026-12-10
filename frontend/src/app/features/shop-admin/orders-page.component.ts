import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { apiError } from '../../core/api/api-error';
import { ShopApiService } from '../../core/api/shop.service';
import { StoreApiService } from '../../core/api/store.service';
import { UiStateService } from '../../core/ui-state.service';
import { ORDER_STATUS_LABELS, ProductOrder, Shop } from '../../models/shop-admin.model';

/** คำสั่งซื้อสินค้าหน้าร้าน: ดูรายการและยกเลิก (ยกเลิกแล้วคืนสต็อกและหักออกจากรายได้) */
@Component({
  selector: 'app-orders-page',
  standalone: true,
  imports: [FormsModule, DatePipe, DecimalPipe],
  styleUrl: './shop-admin.css',
  template: `
    <div class="sa-head">
      <div>
        <h2>คำสั่งซื้อสินค้า</h2>
        <p class="sa-muted">ยังไม่มีระบบชำระเงิน สั่งซื้อสำเร็จจะนับเป็นรายได้ทันที และปรับเป็น “ชำระแล้ว” ได้เมื่อเชื่อมระบบชำระเงิน</p>
      </div>
      <label class="sa-field">ร้านค้า
        <select name="shopId" [(ngModel)]="shopId" (ngModelChange)="load()">
          <option value="">ทุกร้านค้า</option>
          @for (s of shops(); track s.id) { <option [value]="s.id">{{ s.name }}</option> }
        </select>
      </label>
    </div>

    @if (error()) { <div class="sa-notice bad">{{ error() }}</div> }

    <div class="sa-card">
      @if (!orders().length) {
        <p class="sa-empty">ยังไม่มีคำสั่งซื้อ</p>
      } @else {
        <div class="sa-table-wrap">
          <table class="sa-table">
            <thead><tr><th>เวลา</th><th>ผู้สั่ง</th><th>รายการ</th><th class="num">รวม</th><th>สถานะ</th><th></th></tr></thead>
            <tbody>
              @for (o of orders(); track o.id) {
                <tr>
                  <td>{{ o.createdAt | date: 'dd/MM/yyyy HH:mm' }}</td>
                  <td>{{ o.customerName }}<div class="sa-muted">{{ o.phone }}</div></td>
                  <td>
                    @for (l of o.items; track $index) {
                      <div>{{ l.name }} × {{ l.quantity }} <span class="sa-muted">฿{{ l.unitPrice | number: '1.0-0' }}</span></div>
                    }
                  </td>
                  <td class="num">฿{{ o.total | number: '1.0-0' }}</td>
                  <td>
                    <span class="sa-pill" [class.ok]="o.status === 'PAID'" [class.warn]="o.status === 'PLACED'" [class.bad]="o.status === 'CANCELLED'">
                      {{ statusLabels[o.status] }}
                    </span>
                  </td>
                  <td>
                    @if (o.status !== 'CANCELLED') {
                      @if (confirmId() === o.id) {
                        <div class="sa-confirm">
                          <span>ยกเลิกและคืนสต็อก?</span>
                          <div class="sa-row-actions">
                            <button type="button" class="button-light sa-btn-sm" (click)="confirmId.set('')">ไม่ยกเลิก</button>
                            <button type="button" class="sa-btn-danger" (click)="cancel(o)">ยืนยัน</button>
                          </div>
                        </div>
                      } @else {
                        <div class="sa-row-actions">
                          <button type="button" class="button-light sa-btn-sm" (click)="confirmId.set(o.id)">ยกเลิกคำสั่งซื้อ</button>
                        </div>
                      }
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
export class OrdersPageComponent implements OnInit {
  private readonly shopApi = inject(ShopApiService);
  private readonly api = inject(StoreApiService);
  private readonly ui = inject(UiStateService);

  readonly shops = signal<Shop[]>([]);
  readonly orders = signal<ProductOrder[]>([]);
  readonly error = signal('');
  readonly confirmId = signal('');
  readonly statusLabels = ORDER_STATUS_LABELS;
  shopId = '';

  ngOnInit(): void {
    this.shopApi.shops().subscribe({ next: s => this.shops.set(s) });
    this.load();
  }

  load(): void {
    this.api.orders(this.shopId).subscribe({
      next: o => { this.orders.set(o); this.error.set(''); },
      error: e => this.error.set(apiError(e, 'โหลดคำสั่งซื้อไม่สำเร็จ ตรวจว่า Backend เปิดอยู่'))
    });
  }

  cancel(o: ProductOrder): void {
    this.api.cancelOrder(o.id).subscribe({
      next: () => { this.confirmId.set(''); this.ui.notify('ยกเลิกคำสั่งซื้อและคืนสต็อกแล้ว'); this.load(); },
      error: e => { this.confirmId.set(''); this.error.set(apiError(e, 'ยกเลิกคำสั่งซื้อไม่สำเร็จ')); }
    });
  }
}
