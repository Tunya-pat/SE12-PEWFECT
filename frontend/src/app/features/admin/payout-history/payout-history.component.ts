import { ChangeDetectorRef, Component, EventEmitter, inject, Input, OnChanges, OnInit, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { FinanceStore, round2 } from '../../finance-shared/finance.store';
import { PAYMENT_TYPE_TEXT, PAYOUT_STATUS_TEXT, PayoutStatus, ShopPayout } from '../../finance-shared/finance.model';
import { FinanceApi, PayoutDetail } from '../../finance-shared/finance.api';
import { apiErrorMessage } from '../../../core/api/api-error';
import { ThDatePipe } from '../../../shared/pipes/th-date.pipe';
import { periodLabel } from '../../finance-shared/format';

@Component({
  selector: 'app-payout-history',
  standalone: true,
  imports: [CommonModule, FormsModule, ThDatePipe],
  templateUrl: './payout-history.component.html',
  styleUrls: ['../../finance-shared/admin.css']
})
export class PayoutHistoryComponent implements OnInit, OnChanges {
  @Input() payoutId = '';
  @Output() record = new EventEmitter<string>();

  readonly store = inject(FinanceStore);
  private readonly api = inject(FinanceApi);
  /** แอปเป็น zoneless — หลังงาน async ต้องสั่งวาดหน้าจอใหม่เอง */
  private readonly cdr = inject(ChangeDetectorRef);
  readonly statusText = PAYOUT_STATUS_TEXT;
  readonly typeText = PAYMENT_TYPE_TEXT;
  readonly periods = this.store.periods();
  readonly label = periodLabel;

  shopFilter = 'ALL';
  statusFilter: PayoutStatus | 'ALL' = 'ALL';
  periodFilter = 'ALL';
  dateFilter = '';
  selectedId = '';
  detail: PayoutDetail | null = null;
  detailError = '';

  async ngOnInit(): Promise<void> {
    await this.store.refreshPayouts();
    this.loadDetail();
  }

  ngOnChanges(): void {
    if (this.payoutId) this.selectedId = this.payoutId;
  }

  /** รายละเอียด (รายการย่อย บัญชี หลักฐาน) ของรายการที่เลือก */
  private loadingId = '';

  private async loadDetail(): Promise<void> {
    const id = this.selected?.payoutId;
    if (!id || this.detail?.summary.payoutId === id || this.loadingId === id) { this.cdr.markForCheck(); return; }
    this.loadingId = id;
    this.detailError = '';
    try {
      const d = await this.api.payout(id);
      if (this.selected?.payoutId === id) this.detail = d;
    } catch (e) {
      this.detailError = apiErrorMessage(e, 'โหลดรายละเอียดไม่สำเร็จ');
    }
    this.loadingId = '';
    this.cdr.markForCheck();
  }

  /** รายละเอียดของแถวที่แสดงอยู่ (ถ้าโหลดแล้ว) */
  get selectedDetail(): PayoutDetail | null {
    const id = this.selected?.payoutId;
    if (this.detail && this.detail.summary.payoutId === id) return this.detail;
    // แถวที่แสดงเปลี่ยน (เช่น เปลี่ยนตัวกรอง) → โหลดรายละเอียดของแถวใหม่
    if (id && this.loadingId !== id && !this.detailError) queueMicrotask(() => this.loadDetail());
    return null;
  }

  async openProof(url: string): Promise<void> {
    try {
      window.open(URL.createObjectURL(await this.api.blob(url)), '_blank');
    } catch (e) {
      this.detailError = apiErrorMessage(e, 'เปิดหลักฐานการโอนไม่สำเร็จ');
      this.cdr.markForCheck();
    }
  }

  get all(): ShopPayout[] {
    return [...this.store.payouts].sort((a, b) =>
      b.periodStart.localeCompare(a.periodStart) || (b.paidAt ?? '').localeCompare(a.paidAt ?? ''));
  }

  get rows(): ShopPayout[] {
    return this.all.filter(o =>
      (this.shopFilter === 'ALL' || o.shopId === this.shopFilter) &&
      (this.statusFilter === 'ALL' || o.status === this.statusFilter) &&
      (this.periodFilter === 'ALL' || o.periodStart === this.periodFilter) &&
      (!this.dateFilter || o.paidAt?.startsWith(this.dateFilter)));
  }

  get selected(): ShopPayout | undefined {
    return this.rows.find(o => o.payoutId === this.selectedId) ?? this.rows[0];
  }

  get paid(): ShopPayout[] { return this.store.payouts.filter(o => o.status === 'PAID'); }
  get paidNet(): number { return round2(this.paid.reduce((s, o) => s + o.netAmount, 0)); }
  get paidShops(): number { return new Set(this.paid.map(o => o.shopId)).size; }
  /** เตรียมรายการแล้วแต่ยังไม่ได้โอน (รวมรายการที่โอนไม่สำเร็จ) */
  get pendingNet(): number {
    return round2(this.store.payouts.filter(o => o.status !== 'PAID').reduce((s, o) => s + o.netAmount, 0));
  }

  tone(s: PayoutStatus): string {
    return { PENDING: 'warn', PREPARED: 'brand', PAID: 'ok', FAILED: 'err' }[s];
  }

  select(o: ShopPayout): void {
    this.selectedId = o.payoutId;
    this.loadDetail();
    setTimeout(() => document.getElementById('payout-detail')?.scrollIntoView({ behavior: 'smooth', block: 'start' }));
  }

  resetFilters(): void {
    this.shopFilter = this.periodFilter = 'ALL';
    this.statusFilter = 'ALL';
    this.dateFilter = '';
  }
}
