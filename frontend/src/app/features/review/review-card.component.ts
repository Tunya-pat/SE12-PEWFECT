import { Component, EventEmitter, Input, Output, inject } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ReviewService } from '../../core/api/review.service';
import { RATING_LABEL, Review, ReviewReply } from '../../models/review.model';
import { apiErrorMessage } from '../../models/tracking.model';
import { ReportFormComponent } from './report-form.component';
import { MediaViewerComponent } from '../tracking/media-viewer/media-viewer.component';
import { StarsComponent } from './stars.component';

/** รีวิว 1 รายการ + คำตอบของร้าน และฟอร์มตอบกลับสำหรับพนักงาน (ขั้น 4 Reply to review) */
@Component({
  selector: 'app-review-card',
  standalone: true,
  imports: [DatePipe, FormsModule, ReportFormComponent, StarsComponent, MediaViewerComponent],
  template: `
    <article class="review-item">
      <header class="review-item-head">
        <div>
          <strong>{{ review.customerName }}</strong>
          @if (review.petName) { <small> · น้อง{{ review.petName }}</small> }
          <div><app-stars [value]="review.rating" /> <small class="review-rating-label">{{ ratingLabel[review.rating] }}</small></div>
        </div>
        <time>{{ review.createdAt | date: 'dd/MM/yyyy HH:mm' }}@if (review.editedAt) { <small> · แก้ไขแล้ว</small> }</time>
      </header>
      @if (review.visibility !== 'VISIBLE') {
        <p class="moderation-note">⚑ รีวิวนี้{{ review.visibilityLabel }} — ไม่แสดงต่อสาธารณะและไม่นับในคะแนนเฉลี่ยร้าน</p>
      }
      @if (review.visibility !== 'REMOVED') {
        <p class="review-comment">{{ review.comment || '(ไม่มีข้อความรีวิว)' }}</p>
        @if (review.photoUrls.length) {
          <div class="review-photos">
            @for (url of review.photoUrls; track url; let i = $index) {
              <button class="media-thumb" type="button" (click)="viewing = url" [attr.aria-label]="'เปิดดูรูปรีวิวที่ ' + (i + 1)">
                <img [src]="url" [alt]="'รูปประกอบรีวิวที่ ' + (i + 1)" loading="lazy" />
              </button>
            }
          </div>
        }
      }
      @if (viewing) {
        <app-media-viewer [url]="viewing" [caption]="'รีวิวจาก ' + review.customerName" (close)="viewing = null" />
      }

      @if (review.reply; as reply) {
        <div class="review-reply">
          <strong>ร้านตอบกลับ</strong> <small>· {{ reply.staffName }} · {{ reply.createdAt | date: 'dd/MM/yyyy HH:mm' }}@if (reply.editedAt) { · แก้ไขแล้ว }</small>
          @if (editingReply) {
            <form class="diary-form review-reply-form" (ngSubmit)="saveReply()">
              <textarea [id]="'edit-reply-' + review.id" name="editMessage" rows="2" maxlength="1000" [(ngModel)]="message"
                aria-label="แก้ไขคำตอบ"></textarea>
              @if (error) { <p class="form-error" role="alert">{{ error }}</p> }
              <div class="diary-entry-actions">
                <button class="button-light" type="button" (click)="editingReply = false; error = ''" [disabled]="sending">ยกเลิก</button>
                <button class="button-primary" type="submit" [disabled]="sending">{{ sending ? 'กำลังบันทึก...' : 'บันทึก' }}</button>
              </div>
            </form>
          } @else {
            <p>{{ reply.message }}</p>
            @if (staffId) {
              <button class="link-button" type="button" (click)="startEditReply(reply)">แก้ไขคำตอบ</button>
            }
          }
        </div>
      } @else if (staffId && review.visibility === 'VISIBLE') {
        <form class="diary-form review-reply-form" (ngSubmit)="send()">
          <label [attr.for]="'reply-' + review.id">ตอบกลับรีวิวนี้</label>
          <textarea [id]="'reply-' + review.id" name="message" rows="2" maxlength="1000" [(ngModel)]="message"
            placeholder="เช่น ขอบคุณที่ไว้วางใจร้านของเรา แล้วพบกันใหม่นะครับ"></textarea>
          @if (error) { <p class="form-error" role="alert">{{ error }}</p> }
          <button class="button-primary" type="submit" [disabled]="sending">{{ sending ? 'กำลังส่ง...' : 'ส่งคำตอบ' }}</button>
          <p class="tracking-hint">ระบบจะแจ้งเตือนเจ้าของสัตว์เลี้ยงเมื่อร้านตอบกลับ</p>
        </form>
      }

      @if (staffId && review.visibility === 'VISIBLE') {
        @if (review.reportPending) {
          <p class="report-pending">⚑ รายงานรีวิวนี้แล้ว — รอผู้ดูแลระบบตรวจสอบ</p>
        } @else {
          <app-report-form type="REVIEW" [targetId]="review.id" [reporterId]="staffId" (reported)="onReported()" />
        }
      }
    </article>
  `
})
export class ReviewCardComponent {
  @Input({ required: true }) review!: Review;
  /** มีค่าเมื่อผู้ดูเป็นพนักงานของร้าน (แสดงฟอร์มตอบกลับ) */
  @Input() staffId: string | null = null;
  @Output() replied = new EventEmitter<ReviewReply>();
  @Output() reported = new EventEmitter<void>();
  @Output() replyEdited = new EventEmitter<ReviewReply>();

  private readonly api = inject(ReviewService);
  readonly ratingLabel = RATING_LABEL;
  message = '';
  /** รูปรีวิวที่เปิดดูขนาดใหญ่อยู่ */
  viewing: string | null = null;
  sending = false;
  error = '';

  onReported(): void {
    this.review = { ...this.review, reportPending: true };
    this.reported.emit();
  }

  editingReply = false;

  startEditReply(reply: ReviewReply): void {
    this.message = reply.message;
    this.error = '';
    this.editingReply = true;
  }

  saveReply(): void {
    const text = this.message.trim();
    if (!text) { this.error = 'กรุณาพิมพ์ข้อความตอบกลับ'; return; }
    if (!this.staffId || this.sending) return;
    this.sending = true;
    this.error = '';
    this.api.editReply(this.review.id, this.staffId, text).subscribe({
      next: reply => {
        this.sending = false;
        this.editingReply = false;
        this.message = '';
        this.review = { ...this.review, reply };
        this.replyEdited.emit(reply);
      },
      error: err => { this.sending = false; this.error = apiErrorMessage(err); }
    });
  }

  send(): void {
    const text = this.message.trim();
    if (!text) { this.error = 'กรุณาพิมพ์ข้อความตอบกลับ'; return; }
    if (!this.staffId || this.sending) return;
    this.sending = true;
    this.error = '';
    this.api.reply(this.review.id, this.staffId, text).subscribe({
      next: reply => {
        this.sending = false;
        this.message = '';
        this.review = { ...this.review, reply };
        this.replied.emit(reply);
      },
      error: err => { this.sending = false; this.error = apiErrorMessage(err); }
    });
  }
}
