import { ChangeDetectorRef, Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ThDatePipe } from '../../../shared/pipes/th-date.pipe';
import { FinanceStore, round2 } from '../../finance-shared/finance.store';
import { FREQUENCY_TEXT, PAYMENT_TYPE_TEXT, PaymentType, PayoutStatus, scheduleDetail, ShopPayout } from '../../finance-shared/finance.model';
import { FinanceApi, PayoutDetail } from '../../finance-shared/finance.api';
import { ShopPayment, ShopPaymentService } from '../shared/shop-payment.service';
import { apiErrorMessage } from '../../../core/api/api-error';

/** สถานะรอบโอนที่ร้านค้าเห็น */
type ShopPayoutState = 'WAITING' | 'RETRY' | 'PAID';

const STATE_TEXT: Record<ShopPayoutState, { text: string; tone: string }> = {
  WAITING: { text: 'รอโอนเงิน', tone: 'warn' },
  RETRY: { text: 'รอโอนใหม่', tone: 'err' },
  PAID: { text: 'โอนเรียบร้อยแล้ว', tone: 'ok' }
};

/**
 * หน้ารายได้และประวัติรอบโอนเงินของร้านค้า (อ่านอย่างเดียว)
 * ใช้ GET /api/payouts (backend บังคับให้ร้านเห็นเฉพาะร้านตัวเอง), GET /api/payouts/{id}
 * และ GET /api/shops/{shopId}/booking-payments สำหรับยอดที่ยืนยันแล้ว
 */
@Component({
  selector: 'app-shop-payouts',
  standalone: true,
  imports: [CommonModule, FormsModule, ThDatePipe],
  templateUrl: './shop-payouts.component.html',
  styleUrls: ['../../finance-shared/admin.css', '../shared/shop-finance.css']
})
export class ShopPayoutsComponent implements OnInit {
  readonly store = inject(FinanceStore);
  readonly service = inject(ShopPaymentService);
  private readonly api = inject(FinanceApi);
  /** แอปเป็น zoneless — หลังงาน async ต้องสั่งวาดหน้าจอใหม่เอง */
  private readonly cdr = inject(ChangeDetectorRef);
  readonly stateText = STATE_TEXT;
  readonly typeText = PAYMENT_TYPE_TEXT;
  readonly freqText = FREQUENCY_TEXT;

  search = '';
  stateFilter: ShopPayoutState | 'ALL' = 'ALL';
  selectedId = '';
  loading = true;
  error = '';
  /** การชำระเงินที่ยืนยันแล้วของร้านนี้ (ไม่ซ้ำ) */
  private confirmed: ShopPayment[] = [];
  private details = new Map<string, PayoutDetail>();
  private loadingId = '';

  get shop() { return this.service.shop; }

  async ngOnInit(): Promise<void> {
    await this.reload();
  }

  async reload(): Promise<void> {
    this.loading = true;
    this.error = '';
    this.cdr.markForCheck();
    try {
      const [items] = await Promise.all([
        this.service.load(this.service.representative.shopId),
        this.store.refreshPayouts(),
        this.store.refreshPolicies(false)
      ]);
      const byId = new Map<string, ShopPayment>();
      for (const i of items) for (const part of [i.deposit, i.balance]) {
        if (part.payment?.status === 'CONFIRMED') byId.set(part.payment.paymentId, part.payment);
      }
      this.confirmed = [...byId.values()];
      this.error = this.store.payoutsError();
    } catch (e) {
      this.error = apiErrorMessage(e, 'โหลดข้อมูลรายได้ไม่สำเร็จ');
    } finally {
      this.loading = false;
      this.cdr.markForCheck();
    }
  }

  /** รายละเอียดของรอบที่เลือก (รายการย่อย) — โหลดเมื่อต้องใช้ */
  get selectedDetail(): PayoutDetail | undefined {
    const id = this.selected?.payoutId;
    if (!id) return undefined;
    const d = this.details.get(id);
    if (!d && this.loadingId !== id) {
      this.loadingId = id;
      queueMicrotask(async () => {
        try { this.details.set(id, await this.api.payout(id)); } catch { /* แสดงว่ายังโหลดไม่ได้ */ }
        this.loadingId = '';
        this.cdr.markForCheck();
      });
    }
    return d;
  }

  /** รอบโอนของร้านนี้ ใหม่สุดก่อน */
  get payouts(): ShopPayout[] {
    return this.store.payouts.filter(o => o.shopId === this.shop.shopId)
      .sort((a, b) => b.periodStart.localeCompare(a.periodStart) || b.createdAt.localeCompare(a.createdAt));
  }

  stateOf(o: ShopPayout): ShopPayoutState {
    return ({ PENDING: 'WAITING', PREPARED: 'WAITING', FAILED: 'RETRY', PAID: 'PAID' } as Record<PayoutStatus, ShopPayoutState>)[o.status];
  }

  get filtered(): ShopPayout[] {
    const q = this.search.trim().toLowerCase();
    return this.payouts.filter(o =>
      (this.stateFilter === 'ALL' || this.stateOf(o) === this.stateFilter) &&
      (!q || o.payoutId.toLowerCase().includes(q) || (o.transferReference ?? '').toLowerCase().includes(q)));
  }

  get selected(): ShopPayout | undefined {
    return this.payouts.find(o => o.payoutId === this.selectedId) ?? this.payouts[0];
  }

  select(o: ShopPayout): void {
    this.selectedId = o.payoutId;
    setTimeout(() => document.getElementById('payout-detail')?.scrollIntoView({ behavior: 'smooth', block: 'nearest' }));
  }

  resetFilters(): void {
    this.search = '';
    this.stateFilter = 'ALL';
  }

  // ---------- การ์ดสรุป ----------

  get confirmedTotal(): number {
    return round2(this.confirmed.reduce((s, p) => s + p.amount, 0));
  }

  get paidTotal(): number {
    return round2(this.payouts.filter(o => o.status === 'PAID').reduce((s, o) => s + o.netAmount, 0));
  }

  /** ยอดที่เตรียมรายการแล้วแต่ยังไม่ได้โอน (รวมรอบที่โอนไม่สำเร็จ) */
  get preparedPending(): number {
    return round2(this.payouts.filter(o => o.status !== 'PAID').reduce((s, o) => s + o.netAmount, 0));
  }

  /** ยอดยืนยันแล้วที่ยังไม่ถูกรวมเข้ารอบโอนใด — ประมาณยอดสุทธิด้วยอัตราปัจจุบัน */
  get notYetPrepared(): number {
    const rate = this.store.activePolicy.feeRate;
    return round2(this.confirmed.filter(p => !p.paidOutToShop)
      .reduce((s, p) => s + p.amount - this.store.feeOf(p.amount, rate), 0));
  }

  get scheduleText(): string {
    return `โอน${this.freqText[this.store.activeSchedule.frequency]} • ${scheduleDetail(this.store.activeSchedule)}`;
  }

  // ---------- รายละเอียด ----------

  typeOf(t: PaymentType): string {
    return this.typeText[t] ?? t;
  }
}
