import { ChangeDetectorRef, Component, HostListener, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { FinanceStore, round2 } from '../../finance-shared/finance.store';
import { AdminPaymentRow, FinanceApi } from '../../finance-shared/finance.api';
import { apiErrorMessage } from '../../../core/api/api-error';
import { ThDatePipe } from '../../../shared/pipes/th-date.pipe';
import { BOOKINGS } from '../../../mock/booking-system.mock';
import { SHOP_PROFILES, SHOP_STATUS_TEXT, ShopProfile, ShopStatus } from '../../../mock/shop-registry.mock';

interface ShopSummary { bookings: number; confirmed: number; paidOut: number; }

/** ภาพรวมระบบและร้านค้าพาร์ทเนอร์ (Admin) — อ่านอย่างเดียว */
@Component({
  selector: 'app-shops-overview',
  standalone: true,
  imports: [CommonModule, FormsModule, ThDatePipe],
  templateUrl: './shops-overview.component.html',
  styleUrls: ['../../finance-shared/admin.css']
})
export class ShopsOverviewComponent implements OnInit {
  readonly store = inject(FinanceStore);
  private readonly api = inject(FinanceApi);
  /** แอปเป็น zoneless — หลัง setTimeout ต้องสั่งวาดหน้าจอใหม่เอง */
  private readonly cdr = inject(ChangeDetectorRef);
  readonly statusText = SHOP_STATUS_TEXT;
  readonly shops = SHOP_PROFILES;
  readonly pageSize = 5;

  search = '';
  statusFilter: ShopStatus | 'ALL' = 'ALL';
  page = 1;
  loading = false;
  loadError = '';
  /** การชำระเงินที่ยืนยันแล้วทั้งหมด (จาก S5) */
  private confirmed: AdminPaymentRow[] = [];
  selected: ShopProfile | null = null;

  ngOnInit(): void {
    this.refresh();
  }

  count(s: ShopStatus): number { return this.shops.filter(x => x.status === s).length; }

  get completedBookings(): number { return BOOKINGS.filter(b => b.bookingStatus === 'COMPLETED').length; }
  get confirmedTotal(): number {
    return round2(this.confirmed.reduce((s, p) => s + Number(p.amount), 0));
  }
  get feeText(): string { return `ค่าธรรมเนียมกลาง ${this.store.activePolicy.feeRate}%`; }

  get filtered(): ShopProfile[] {
    const q = this.search.trim().toLowerCase();
    return this.shops.filter(s =>
      (this.statusFilter === 'ALL' || s.status === this.statusFilter) &&
      (!q || `${s.shopId} ${s.name} ${s.representative}`.toLowerCase().includes(q)));
  }
  get totalPages(): number { return Math.max(1, Math.ceil(this.filtered.length / this.pageSize)); }
  get pageRows(): ShopProfile[] {
    const start = (Math.min(this.page, this.totalPages) - 1) * this.pageSize;
    return this.filtered.slice(start, start + this.pageSize);
  }
  get rangeText(): string {
    const start = (Math.min(this.page, this.totalPages) - 1) * this.pageSize;
    return `แสดง ${start + 1}–${Math.min(start + this.pageSize, this.filtered.length)} จาก ${this.filtered.length} ร้านค้า`;
  }

  onFilter(): void { this.page = 1; }
  resetFilters(): void { this.search = ''; this.statusFilter = 'ALL'; this.page = 1; }
  changePage(delta: number): void { this.page = Math.min(this.totalPages, Math.max(1, this.page + delta)); }

  async refresh(): Promise<void> {
    this.loading = true;
    this.loadError = '';
    this.cdr.markForCheck();
    try {
      const [rows] = await Promise.all([this.api.allAdminPayments('CONFIRMED'), this.store.refreshPayouts()]);
      this.confirmed = rows;
      this.loadError = this.store.payoutsError();
    } catch (e) {
      this.loadError = apiErrorMessage(e, 'โหลดยอดเงินของร้านค้าไม่สำเร็จ');
    } finally {
      this.loading = false;
      this.cdr.markForCheck();
    }
  }

  tone(s: ShopStatus): string {
    return { ACTIVE: 'ok', PENDING_APPROVAL: 'warn', SUSPENDED: 'err' }[s];
  }

  /** ตัวเลขสรุปของร้าน: การจองจาก S4, ยอดยืนยันและยอดโอนจาก S5 */
  summary(s: ShopProfile): ShopSummary {
    return {
      bookings: BOOKINGS.filter(b => b.shopId === s.shopId).length,
      confirmed: round2(this.confirmed.filter(p => p.shopId === s.shopId).reduce((t, p) => t + Number(p.amount), 0)),
      paidOut: round2(this.store.payouts.filter(o => o.shopId === s.shopId && o.status === 'PAID').reduce((t, o) => t + o.netAmount, 0))
    };
  }

  open(s: ShopProfile): void { this.selected = s; }

  @HostListener('document:keydown.escape')
  close(): void { this.selected = null; }
}
