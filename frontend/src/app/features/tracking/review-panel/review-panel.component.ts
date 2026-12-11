import { Component, EventEmitter, Input, OnChanges, Output, SimpleChanges, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ReviewService } from '../../../core/api/review.service';
import { BookingReviewState, RATING_LABEL } from '../../../models/review.model';
import { BookingSummary, PlaceholderUser, apiErrorMessage } from '../../../models/tracking.model';
import { ReviewCardComponent } from '../../review/review-card.component';
import { ScorePickerComponent } from '../../review/score-picker.component';
import { StarsComponent } from '../../review/stars.component';

/** รีวิวและให้คะแนนร้าน (เจ้าของสัตว์เลี้ยง) / อ่านและตอบกลับรีวิว (พนักงาน) ของการจองที่เลือก */
@Component({
  selector: 'app-review-panel',
  standalone: true,
  imports: [FormsModule, ReviewCardComponent, ScorePickerComponent, StarsComponent],
  templateUrl: './review-panel.component.html'
})
export class ReviewPanelComponent implements OnChanges {
  @Input({ required: true }) booking!: BookingSummary;
  @Input() isStaff = false;
  @Input() user: PlaceholderUser | null = null;
  @Output() notify = new EventEmitter<string>();

  private readonly api = inject(ReviewService);
  readonly ratingLabel = RATING_LABEL;
  state: BookingReviewState | null = null;
  loading = false;
  rating = 0;
  comment = '';
  posting = false;
  error = '';

  ngOnChanges(changes: SimpleChanges): void {
    const prev = changes['booking']?.previousValue as BookingSummary | undefined;
    // โหลดใหม่เมื่อเปลี่ยนการจอง หรือสถานะบริการเปลี่ยน (เช่น พนักงานกด "เสร็จสิ้น")
    if (changes['booking'] && (prev?.bookingId !== this.booking.bookingId || prev?.currentStatus !== this.booking.currentStatus)) {
      if (prev?.bookingId !== this.booking.bookingId) this.resetForm();
      this.load();
    }
  }

  load(): void {
    this.loading = true;
    this.api.reviewState(this.booking.bookingId).subscribe({
      next: state => { this.state = state; this.loading = false; },
      error: err => { this.state = null; this.loading = false; this.error = apiErrorMessage(err); }
    });
  }

  get canWrite(): boolean {
    return !this.isStaff && !!this.state?.serviceCompleted && !this.state.review;
  }

  submit(): void {
    if (!this.user || this.posting) return;
    if (!this.rating) { this.error = 'กรุณาให้คะแนนร้าน 1–5 ดาว'; return; }
    this.posting = true;
    this.error = '';
    this.api.writeReview(this.booking.bookingId, this.user.id, this.rating, this.comment.trim()).subscribe({
      next: posted => {
        this.posting = false;
        this.state = { ...this.state!, review: posted.review, shopRating: posted.shopRating };
        this.resetForm();
        this.notify.emit(`ขอบคุณสำหรับรีวิว! คะแนนเฉลี่ยของร้านตอนนี้ ${posted.shopRating.averageRating.toFixed(1)} ดาว`);
      },
      error: err => {
        this.posting = false;
        this.error = apiErrorMessage(err);
        this.load(); // เช่น รีวิวไปแล้วจากอีกแท็บ → แสดงรีวิวที่มีอยู่
      }
    });
  }

  onReplied(): void {
    this.notify.emit('ส่งคำตอบแล้ว ระบบแจ้งเตือนเจ้าของสัตว์เลี้ยงเรียบร้อย');
  }

  onReported(): void {
    this.notify.emit('ส่งรายงานรีวิวให้ผู้ดูแลระบบแล้ว ระบบจะแจ้งผลการพิจารณาให้ทราบ');
  }

  private resetForm(): void {
    this.rating = 0;
    this.comment = '';
    this.error = '';
  }
}
