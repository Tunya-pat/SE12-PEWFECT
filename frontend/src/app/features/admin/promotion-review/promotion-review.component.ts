import { ChangeDetectorRef, Component, EventEmitter, inject, OnInit, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { apiErrorMessage } from '../../../core/api/api-error';
import { ThDatePipe } from '../../../shared/pipes/th-date.pipe';
import {
  APPROVAL_TEXT, APPROVAL_TONE, ApprovalStatus, CHECK_TEXT, CHECK_TONE, discountText, PROMO_STATUS_TEXT, PromotionApi,
  PromotionReview, REVIEW_ACTION_TEXT, ReviewVerdict, VERDICT_TEXT, VERDICT_TONE
} from '../../promotion-shared/promotion.api';

/**
 * ตรวจสอบโปรโมชั่นของร้านค้า (/admin/promotions)
 * ระบบตรวจเกณฑ์ให้แล้ว (เหมาะสม / ควรตรวจสอบ / ไม่เหมาะสม) แอดมินดูผลแล้วตัดสินอนุมัติหรือไม่อนุมัติ
 */
@Component({
  selector: 'app-promotion-review',
  standalone: true,
  imports: [CommonModule, FormsModule, ThDatePipe],
  templateUrl: './promotion-review.component.html',
  styleUrls: ['../../finance-shared/admin.css', '../../promotion-shared/promotion.css']
})
export class PromotionReviewComponent implements OnInit {
  @Output() notify = new EventEmitter<string>();

  private readonly api = inject(PromotionApi);
  private readonly cdr = inject(ChangeDetectorRef);

  readonly approvalText = APPROVAL_TEXT;
  readonly approvalTone = APPROVAL_TONE;
  readonly verdictText = VERDICT_TEXT;
  readonly verdictTone = VERDICT_TONE;
  readonly checkText = CHECK_TEXT;
  readonly checkTone = CHECK_TONE;
  readonly statusText = PROMO_STATUS_TEXT;
  readonly actionText = REVIEW_ACTION_TEXT;
  readonly discountText = discountText;
  readonly approvals: { value: ApprovalStatus | ''; label: string }[] = [
    { value: 'PENDING', label: 'รอตรวจสอบ' }, { value: 'APPROVED', label: 'อนุมัติแล้ว' },
    { value: 'REJECTED', label: 'ไม่อนุมัติ' }, { value: '', label: 'ทั้งหมด' }
  ];

  loading = true;
  error = '';
  /** รายการทั้งหมด (กรองในหน้าเว็บ — จำนวนโปรโมชั่นไม่มาก) */
  all: PromotionReview[] = [];
  approval: ApprovalStatus | '' = 'PENDING';
  verdict: ReviewVerdict | '' = '';
  query = '';
  selectedId = '';

  note = '';
  deciding = false;
  decideError = '';

  async ngOnInit(): Promise<void> {
    await this.load();
  }

  async load(): Promise<void> {
    this.loading = true;
    this.error = '';
    try {
      this.all = await this.api.reviews();
      if (!this.visible.some(r => r.promotion.promotionId === this.selectedId)) this.select(this.visible[0]);
    } catch (e) {
      this.error = apiErrorMessage(e, 'โหลดรายการโปรโมชั่นไม่สำเร็จ');
    } finally {
      this.loading = false;
      this.cdr.markForCheck();
    }
  }

  get visible(): PromotionReview[] {
    const q = this.query.trim().toLowerCase();
    return this.all
      .filter(r => !this.approval || r.promotion.approvalStatus === this.approval)
      .filter(r => !this.verdict || r.verdict === this.verdict)
      .filter(r => !q || `${r.promotion.code} ${r.promotion.promotionName} ${r.shopName}`.toLowerCase().includes(q));
  }

  get selected(): PromotionReview | undefined {
    return this.all.find(r => r.promotion.promotionId === this.selectedId);
  }

  count(approval: ApprovalStatus | ''): number {
    return approval ? this.all.filter(r => r.promotion.approvalStatus === approval).length : this.all.length;
  }

  get stats() {
    const pending = this.all.filter(r => r.promotion.approvalStatus === 'PENDING');
    return {
      pending: pending.length,
      notSuitable: pending.filter(r => r.verdict === 'NOT_SUITABLE').length,
      approved: this.count('APPROVED'),
      totalDiscount: this.all.reduce((sum, r) => sum + Number(r.totalDiscount), 0)
    };
  }

  setApproval(value: ApprovalStatus | ''): void {
    this.approval = value;
    this.keepSelection();
  }

  filtersChanged(): void {
    this.keepSelection();
  }

  select(r: PromotionReview | undefined): void {
    this.selectedId = r?.promotion.promotionId ?? '';
    this.note = '';
    this.decideError = '';
  }

  /** ต้องกรอกเหตุผลไหม: ไม่อนุมัติ หรือ อนุมัติทั้งที่ระบบประเมินว่าไม่เหมาะสม */
  needsReason(r: PromotionReview, decision: 'APPROVED' | 'REJECTED'): boolean {
    return decision === 'REJECTED' || r.verdict === 'NOT_SUITABLE';
  }

  async decide(r: PromotionReview, decision: 'APPROVED' | 'REJECTED'): Promise<void> {
    if (this.deciding) return;
    if (this.needsReason(r, decision) && !this.note.trim()) {
      this.decideError = decision === 'REJECTED'
        ? 'กรุณาระบุเหตุผลที่ไม่อนุมัติ เพื่อให้ร้านค้านำไปแก้ไข'
        : 'ผลตรวจอัตโนมัติระบุว่าไม่เหมาะสม กรุณาระบุเหตุผลที่อนุมัติ';
      return;
    }
    this.deciding = true;
    this.decideError = '';
    try {
      const updated = await this.api.decide(r.promotion.promotionId, decision, this.note.trim());
      this.all = this.all.map(x => x.promotion.promotionId === updated.promotion.promotionId ? updated : x);
      this.note = '';
      this.notify.emit(`${decision === 'APPROVED' ? 'อนุมัติ' : 'ไม่อนุมัติ'}โปรโมชั่น ${updated.promotion.code} ของ ${updated.shopName} แล้ว`);
      this.keepSelection();
    } catch (e) {
      this.decideError = apiErrorMessage(e, 'บันทึกผลการตรวจไม่สำเร็จ');
    } finally {
      this.deciding = false;
      this.cdr.markForCheck();
    }
  }

  trackReview = (_: number, r: PromotionReview) => r.promotion.promotionId;

  /** ตัวกรองเปลี่ยน/ตัดสินแล้วหลุดจากรายการ → เลือกรายการแรกที่ยังเห็นอยู่ */
  private keepSelection(): void {
    if (!this.visible.some(r => r.promotion.promotionId === this.selectedId)) this.select(this.visible[0]);
  }
}
