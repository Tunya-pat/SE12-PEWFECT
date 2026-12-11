import { Component, EventEmitter, Input, Output, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ReviewService } from '../../core/api/review.service';
import { OTHER_REASON, REPORT_REASONS, ReportTarget } from '../../models/review.model';
import { apiErrorMessage } from '../../models/tracking.model';

/** ปุ่ม "รายงาน" + ฟอร์มเลือกเหตุผล ส่งรีวิว/ผลประเมินให้ผู้ดูแลระบบตรวจสอบ */
@Component({
  selector: 'app-report-form',
  standalone: true,
  imports: [FormsModule],
  template: `
    @if (!open) {
      <button class="report-link" type="button" (click)="open = true">⚑ {{ type === 'REVIEW' ? 'รายงานรีวิวนี้' : 'รายงานผลประเมินนี้' }}</button>
    } @else {
      <form class="diary-form report-form" (ngSubmit)="send()">
        <label [attr.for]="'reason-' + targetId">เหตุผลที่รายงานถึงผู้ดูแลระบบ</label>
        <select [id]="'reason-' + targetId" name="reason" [(ngModel)]="reason">
          <option value="" disabled>-- เลือกเหตุผล --</option>
          @for (r of reasons; track r) { <option [value]="r">{{ r }}</option> }
        </select>
        <label [attr.for]="'detail-' + targetId">รายละเอียดเพิ่มเติม <small>{{ reason === other ? '(จำเป็น)' : '(ไม่บังคับ)' }}</small></label>
        <textarea [id]="'detail-' + targetId" name="detail" rows="2" maxlength="500" [(ngModel)]="detail"></textarea>
        @if (error) { <p class="form-error" role="alert">{{ error }}</p> }
        <div class="report-actions">
          <button class="button-light" type="button" (click)="cancel()" [disabled]="sending">ยกเลิก</button>
          <button class="button-primary" type="submit" [disabled]="sending">{{ sending ? 'กำลังส่ง...' : 'ส่งรายงาน' }}</button>
        </div>
      </form>
    }
  `
})
export class ReportFormComponent {
  @Input({ required: true }) type!: ReportTarget;
  @Input({ required: true }) targetId!: string;
  @Input({ required: true }) reporterId!: string;
  @Output() reported = new EventEmitter<void>();

  private readonly api = inject(ReviewService);
  readonly other = OTHER_REASON;
  open = false;
  reason = '';
  detail = '';
  sending = false;
  error = '';

  get reasons(): readonly string[] { return REPORT_REASONS[this.type]; }

  cancel(): void {
    this.open = false;
    this.reason = this.detail = this.error = '';
  }

  send(): void {
    if (this.sending) return;
    if (!this.reason) { this.error = 'กรุณาเลือกเหตุผลที่รายงาน'; return; }
    if (this.reason === OTHER_REASON && !this.detail.trim()) { this.error = 'กรุณาระบุรายละเอียดเมื่อเลือก "อื่น ๆ"'; return; }
    this.sending = true;
    this.error = '';
    this.api.report(this.type, this.targetId, this.reporterId, this.reason, this.detail.trim()).subscribe({
      next: () => { this.sending = false; this.cancel(); this.reported.emit(); },
      error: err => { this.sending = false; this.error = apiErrorMessage(err); }
    });
  }
}
