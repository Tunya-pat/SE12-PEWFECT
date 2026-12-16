import { Component, EventEmitter, inject, Input, OnChanges, Output, SimpleChanges } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { FinanceStore } from '../finance-shared/finance.store';
import { PaymentReviewComponent } from '../admin/payment-review/payment-review.component';
import { PayoutPrepareComponent } from '../admin/payout-prepare/payout-prepare.component';
import { PayoutRecordComponent } from '../admin/payout-record/payout-record.component';
import { PayoutHistoryComponent } from '../admin/payout-history/payout-history.component';
import { OwnerPolicyComponent, PolicyTab } from '../admin/policy/owner-policy.component';
import { FREQUENCY_TEXT } from '../finance-shared/finance.model';
import { ShopPaymentTrackingComponent } from '../shop/payment-tracking/shop-payment-tracking.component';
import { ShopPayoutsComponent } from '../shop/payouts/shop-payouts.component';
import { ShopPaymentService } from '../shop/shared/shop-payment.service';
import type { AdminFinanceView } from '../../page-paths';
import { PromotionReviewComponent } from '../admin/promotion-review/promotion-review.component';
import { LoyaltyRulesComponent } from '../admin/loyalty-rules/loyalty-rules.component';

export type ConsoleRole = 'admin' | 'shop';
export type AdminView = 'overview' | 'review' | 'prepare' | 'record' | 'history'
  | 'policy' | 'policy-schedule' | 'policy-history' | 'shop-payments' | 'shop-payouts'
  | 'promotions' | 'loyalty-rules';

/** group = หัวข้อกลุ่มเมนู (ใช้ในเมนูร้านค้า) */
/** views = หน้าย่อยที่อยู่ใต้เมนูนี้ (แสดงเป็นแท็บ) */
interface NavItem { view: AdminView; label: string; icon: string; group?: string; views?: AdminView[]; }

/** แท็บของเมนู "จัดการการจ่ายเงิน" */
const PAYOUT_TABS: { view: AdminView; label: string; icon: string }[] = [
  { view: 'prepare', label: 'เตรียมรายการจ่ายเงิน', icon: '☑' },
  { view: 'record', label: 'บันทึกการจ่ายเงิน', icon: '🧾' },
  { view: 'history', label: 'ประวัติการจ่ายเงิน', icon: '↺' },
  
];

/** แท็บของเมนู "นโยบายการเงิน" (Owner) */
const POLICY_VIEW: Record<PolicyTab, AdminView> = { fee: 'policy', schedule: 'policy-schedule', history: 'policy-history' };

const PAYOUT_NAV: NavItem = { view: 'prepare', label: 'จัดการการจ่ายเงิน', icon: '฿', views: ['prepare', 'record', 'history'] };

const NAV: Record<ConsoleRole, NavItem[]> = {
  admin: [
    { view: 'overview', label: 'ภาพรวมระบบ', icon: '▦' },
    { view: 'review', label: 'ตรวจสอบการชำระเงิน', icon: '☑' },
    PAYOUT_NAV,
    { view: 'policy', label: 'นโยบายการเงิน', icon: '%', views: ['policy', 'policy-schedule', 'policy-history'] },
    { view: 'promotions', label: 'ตรวจสอบโปรโมชั่น', icon: '☑' },
    { view: 'loyalty-rules', label: 'กติกาแต้มสะสม', icon: '★' }
  ],
  shop: [
    { view: 'shop-payments', label: 'ติดตามการชำระเงิน', icon: '🧾', group: 'การเงินและการชำระเงิน' },
    { view: 'shop-payouts', label: 'รายได้และประวัติจ่ายเงิน', icon: '฿', group: 'การเงินและการชำระเงิน' }
  ]
};

const ROLE_TEXT: Record<ConsoleRole, { th: string; side: string; title: string }> = {
  admin: { th: 'ผู้ดูแลระบบ', side: 'ผู้ดูแลระบบ (Admin)', title: 'Platform Admin' },
  shop: { th: 'ร้านค้า', side: 'ผู้แทนร้านค้า (Shop)', title: 'Shop Representative' }
};

/** โครงหน้าฝั่งผู้ดูแลระบบ / เจ้าของแพลตฟอร์ม: เมนูด้านซ้าย + หน้าย่อย */
@Component({
  selector: 'app-admin-console',
  standalone: true,
  imports: [CommonModule, RouterLink, PaymentReviewComponent, PayoutPrepareComponent,
    PayoutRecordComponent, PayoutHistoryComponent, OwnerPolicyComponent, ShopPaymentTrackingComponent, ShopPayoutsComponent,
    PromotionReviewComponent, LoyaltyRulesComponent],
  templateUrl: './admin-console.component.html',
  styleUrls: ['../finance-shared/admin.css']
})
export class AdminConsoleComponent implements OnChanges {
  /** บทบาทของหน้านี้ — มาจาก data.role ของ route (app.routes.ts) */
  @Input() role: ConsoleRole = 'admin';
  @Input() embedded = false;
  @Output() financeNavigate = new EventEmitter<{ view: AdminFinanceView; payoutId?: string }>();

  readonly store = inject(FinanceStore);
  readonly shopService = inject(ShopPaymentService);
  private readonly router = inject(Router);
  readonly roles: ConsoleRole[] = ['admin', 'shop'];
  /** หน้าย่อยที่เปิดอยู่ — มาจาก :view ใน URL เช่น /admin/review */
  @Input() view: AdminView = 'overview';
  /** ShopPayout ที่เลือกไว้เมื่อกดไปหน้าบันทึก/ประวัติ — มาจาก ?payoutId= ใน URL */
  @Input() set payoutId(id: string | undefined) { this.selectedPayoutId = id ?? ''; }
  selectedPayoutId = '';
  menuOpen = false;
  toast = '';

  readonly payoutTabs = PAYOUT_TABS;

  get nav(): NavItem[] { return NAV[this.role]; }
  get current(): NavItem {
    return this.nav.find(n => n.view === this.view || n.views?.includes(this.view)) ?? this.nav[0];
  }

  get policyTab(): PolicyTab {
    return (Object.keys(POLICY_VIEW) as PolicyTab[]).find(t => POLICY_VIEW[t] === this.view) ?? 'fee';
  }

  get isPolicyView(): boolean { return Object.values(POLICY_VIEW).includes(this.view); }

  openPolicy(tab: PolicyTab): void { this.go(POLICY_VIEW[tab]); }

  get isPayoutView(): boolean { return PAYOUT_TABS.some(t => t.view === this.view); }

  /** "รอบโอนรายสัปดาห์ (ศ. 11 ธ.ค. 2569) • ค่าธรรมเนียม 8.5%" */
  get payoutPill(): string {
    if (this.store.policyError()) return this.store.policyError();
    if (!this.store.loaded) return 'กำลังโหลดนโยบายการเงิน...';
    const s = this.store.activeSchedule;
    const next = new Date(s.nextPayoutDate).toLocaleDateString('th-TH', { weekday: 'short', day: 'numeric', month: 'short', year: 'numeric' });
    return `รอบโอน${FREQUENCY_TEXT[s.frequency]} (${next}) • ค่าธรรมเนียม ${this.store.activePolicy.feeRate}%`;
  }

  isActive(n: NavItem): boolean {
    return n === this.current;
  }

  open(n: NavItem): void {
    this.go(n.view);
  }
  get text() { return ROLE_TEXT[this.role]; }
  roleText(r: ConsoleRole) { return ROLE_TEXT[r]; }
  get userName(): string {
    return  this.role === 'shop' ? this.shopService.representative.name : this.store.adminName;
  }
  get userTitle(): string {
    return this.role === 'shop' ? `${this.text.title} • ${this.shopService.shop.name}` : this.text.title;
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['role'] || changes['embedded']) {
      // เปลี่ยนบทบาทโดยไม่ได้ระบุหน้า → ไปหน้าแรกของบทบาทนั้น (ถ้ามาจาก URL จะมี view มาด้วย)
      if (!changes['view']) this.view = this.role === 'shop' ? 'shop-payments' : 'overview';
      // ร้านค้าดูได้เฉพาะนโยบายปัจจุบัน ส่วน admin/owner ดูประวัติได้ด้วย
      this.store.refreshPolicies(this.role !== 'shop');
    }
    // URL ชี้ไปหน้าที่บทบาทนี้ไม่มีสิทธิ์ (เช่น /shop/review) → กลับหน้าแรกของบทบาท
    if (!this.nav.some(n => n.view === this.view || n.views?.includes(this.view))) this.view = this.nav[0].view;
    this.toast = '';
  }

  /** เปลี่ยนหน้าย่อยด้วยการเปลี่ยน URL เช่น /admin/record?payoutId=... แล้ว Router จะส่ง view/payoutId กลับเข้ามาทาง @Input */
  go(view: AdminView, payoutId?: string): void {
    if (!this.nav.some(n => n.view === view || n.views?.includes(view))) return;
    if (this.embedded) {
      if (view === 'review' || view === 'prepare' || view === 'record' || view === 'history'
        || view === 'policy' || view === 'policy-schedule' || view === 'policy-history' 
        || view === 'promotions' || view === 'loyalty-rules') {
        this.financeNavigate.emit({ view, payoutId });
      }
      return;
    }
    this.menuOpen = false;
    this.router.navigate(['/demo', this.role, view], { queryParams: payoutId ? { payoutId } : {} });
  }

  notify(message: string): void {
    this.toast = message;
  }
}
