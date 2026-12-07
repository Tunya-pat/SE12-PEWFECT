import { ChangeDetectorRef, Component, EventEmitter, inject, OnDestroy, OnInit, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { FinanceStore } from '../../finance-shared/finance.store';
import { AdminPaymentDetail, AdminPaymentRow, AdminProof, FinanceApi, ReviewStats } from '../../finance-shared/finance.api';
import { PAYMENT_TYPE_TEXT, PaymentStatus, PaymentType } from '../../finance-shared/finance.model';
import { ThDatePipe } from '../../../shared/pipes/th-date.pipe';
import { apiErrorMessage, localIso } from '../../../core/api/api-error';

type Filter = 'ALL' | 'PENDING_REVIEW' | 'CONFIRMED' | 'REJECTED';

/** แปลงเวลา Instant และตัวเลขจาก backend ให้ใช้กับหน้าจอได้ตรง */
function localRow(r: AdminPaymentRow): AdminPaymentRow {
  return { ...r, amount: Number(r.amount), latestSubmittedAt: localIso(r.latestSubmittedAt) };
}
function localDetail(d: AdminPaymentDetail): AdminPaymentDetail {
  return {
    ...d, summary: localRow(d.summary), confirmedAt: localIso(d.confirmedAt), createdAt: localIso(d.createdAt)!, updatedAt: localIso(d.updatedAt)!,
    proofs: d.proofs.map(p => ({
      ...p, submittedAt: localIso(p.submittedAt)!, verifiedAt: localIso(p.verifiedAt), reviewedAt: localIso(p.reviewedAt),
      verificationResult: p.verificationResult ? { ...p.verificationResult, amount: Number(p.verificationResult.amount ?? 0) } : undefined
    }))
  };
}

@Component({
  selector: 'app-payment-review',
  standalone: true,
  imports: [CommonModule, FormsModule, ThDatePipe],
  templateUrl: './payment-review.component.html',
  styleUrls: ['../../finance-shared/admin.css']
})
export class PaymentReviewComponent implements OnInit, OnDestroy {
  @Output() notify = new EventEmitter<string>();

  readonly store = inject(FinanceStore);
  private readonly api = inject(FinanceApi);
  /** แอปเป็น zoneless — หลังงาน async ต้องสั่งวาดหน้าจอใหม่เอง */
  private readonly cdr = inject(ChangeDetectorRef);
  readonly typeText = PAYMENT_TYPE_TEXT;

  loading = true;
  loadError = '';
  list: AdminPaymentRow[] = [];
  stats: ReviewStats = { pendingReview: 0, problems: 0, reviewedToday: 0, confirmedByAdminToday: 0 };

  search = '';
  statusFilter: Filter = 'ALL';
  typeFilter: PaymentType | 'ALL' = 'ALL';

  detail: AdminPaymentDetail | null = null;
  detailLoading = false;
  /** object URL ของรูปสลิป (โหลดผ่าน HttpClient เพื่อแนบ header ผู้ใช้) */
  slipImage = '';
  slipError = '';

  evidence = '';
  notes = '';
  reason = '';
  error = '';
  saving = false;
  pendingAction: 'CONFIRM' | 'REJECT' | null = null;

  ngOnInit(): void {
    this.reload();
  }

  ngOnDestroy(): void {
    this.revokeSlip();
  }

  async reload(selectId?: string): Promise<void> {
    this.loading = true;
    this.loadError = '';
    try {
      const [page, stats] = await Promise.all([this.api.adminPayments(), this.api.reviewStats()]);
      this.list = page.items.filter(r => r.attempts > 0).map(localRow);
      this.stats = stats;
      const id = selectId ?? this.detail?.summary.paymentId
        ?? this.list.find(r => this.awaiting(r.status))?.paymentId ?? this.list[0]?.paymentId;
      if (id) await this.loadDetail(id); else this.detail = null;
    } catch (e) {
      this.loadError = apiErrorMessage(e, 'โหลดรายการชำระเงินไม่สำเร็จ');
    } finally {
      this.loading = false;
      this.cdr.markForCheck();
    }
  }

  private async loadDetail(id: string): Promise<void> {
    this.detailLoading = true;
    this.cdr.markForCheck();
    try {
      this.detail = localDetail(await this.api.adminPayment(id));
      await this.loadSlip();
    } catch (e) {
      this.error = apiErrorMessage(e, 'โหลดรายละเอียดไม่สำเร็จ');
    } finally {
      this.detailLoading = false;
      this.cdr.markForCheck();
    }
  }

  private revokeSlip(): void {
    if (this.slipImage) URL.revokeObjectURL(this.slipImage);
    this.slipImage = '';
  }

  private async loadSlip(): Promise<void> {
    this.revokeSlip();
    this.slipError = '';
    const proof = this.latestProof;
    if (!proof?.slipUrl) return;
    try {
      this.slipImage = URL.createObjectURL(await this.api.blob(proof.slipUrl));
    } catch {
      this.slipError = 'โหลดรูปสลิปไม่สำเร็จ';
    }
  }

  awaiting(s: PaymentStatus): boolean {
    return s === 'PENDING_REVIEW' || s === 'PENDING';
  }

  get rows(): AdminPaymentRow[] {
    const q = this.search.trim().toLowerCase();
    return this.list.filter(p =>
      (this.statusFilter === 'ALL' || p.status === this.statusFilter || (this.statusFilter === 'PENDING_REVIEW' && p.status === 'PENDING')) &&
      (this.typeFilter === 'ALL' || p.paymentType === this.typeFilter) &&
      (!q || `${p.paymentId} ${p.bookingId} ${p.customerName}`.toLowerCase().includes(q)));
  }

  get latestProof(): AdminProof | undefined {
    const proofs = this.detail?.proofs ?? [];
    return proofs[proofs.length - 1];
  }

  get previousProofs(): AdminProof[] {
    return (this.detail?.proofs ?? []).slice(0, -1).reverse();
  }

  select(p: AdminPaymentRow): void {
    this.evidence = this.notes = this.reason = this.error = '';
    this.loadDetail(p.paymentId);
    setTimeout(() => document.getElementById('review-detail')?.scrollIntoView({ behavior: 'smooth', block: 'start' }));
  }

  statusText(p: { status: PaymentStatus; confirmationSource?: string | null }): string {
    if (p.status === 'CONFIRMED') return `ยืนยันแล้ว (${p.confirmationSource ?? 'API'})`;
    return ({ PENDING_REVIEW: 'รอตรวจสอบเพิ่มเติม', REJECTED: 'ไม่ผ่านการตรวจสอบ', PENDING: 'รอตรวจสอบอัตโนมัติ', WAIT_PAY: 'รอชำระเงิน' } as Record<PaymentStatus, string>)[p.status];
  }

  tone(status: PaymentStatus | string | undefined): string {
    return ({ CONFIRMED: 'ok', VERIFIED: 'ok', REJECTED: 'err', MISMATCH: 'err', ERROR: 'err', APPROVED: 'ok' } as Record<string, string>)[status ?? ''] ?? 'warn';
  }

  reviewer(id?: string): string {
    return !id || id === 'SYSTEM' ? 'ระบบอัตโนมัติ (API)' : this.store.userName(id);
  }

  open(action: 'CONFIRM' | 'REJECT'): void {
    this.error = '';
    const reason = this.reason.trim();
    if (action === 'REJECT' && !reason) {
      this.error = 'กรุณาระบุเหตุผลการปฏิเสธหลักฐานก่อนดำเนินการ เพื่อให้ลูกค้าสามารถส่งสลิปใหม่ได้ถูกต้อง';
      return;
    }
    if (action === 'REJECT' && reason.length < 5) {
      this.error = 'เหตุผลการปฏิเสธต้องยาวอย่างน้อย 5 ตัวอักษร';
      return;
    }
    if (action === 'CONFIRM' && !this.evidence.trim()) {
      this.error = 'กรุณาระบุหลักฐานการรับเงินจริง (เช่น เลขอ้างอิง Statement) ก่อนยืนยันการชำระเงิน';
      return;
    }
    this.pendingAction = action;
  }

  async execute(): Promise<void> {
    const d = this.detail;
    const action = this.pendingAction;
    if (!d || !action || this.saving) return;
    const id = d.summary.paymentId;
    this.saving = true;
    try {
      // หมายเหตุ: ช่อง "เหตุผล" ตอนยืนยันเก็บรวมไว้ในบันทึกของ admin
      const notes = [this.notes.trim(), action === 'CONFIRM' && this.reason.trim() ? `เหตุผล: ${this.reason.trim()}` : '']
        .filter(Boolean).join('\n') || undefined;
      if (action === 'CONFIRM') {
        await this.api.confirmPayment(id, { evidence: this.evidence.trim(), notes });
        this.notify.emit(`บันทึกการยืนยันรายการ ${id} เรียบร้อยแล้ว (confirmationSource = ADMIN)`);
      } else {
        await this.api.rejectPayment(id, { reason: this.reason.trim(), notes });
        this.notify.emit(`บันทึกรายการ ${id} เป็น REJECTED แล้ว และแจ้งให้ลูกค้าส่งหลักฐานใหม่`);
      }
      this.evidence = this.notes = this.reason = '';
      await this.reload(id);
    } catch (e) {
      this.error = apiErrorMessage(e, 'บันทึกผลการตรวจสอบไม่สำเร็จ');
    } finally {
      this.saving = false;
      this.pendingAction = null;
      this.cdr.markForCheck();
    }
  }
}
