import { Component, DestroyRef, EventEmitter, Input, OnChanges, OnDestroy, Output, SimpleChanges, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ReviewService } from '../../../core/api/review.service';
import { ChatLiveService } from '../../../core/api/chat-live.service';
import { BookingReviewState, RATING_LABEL, Review } from '../../../models/review.model';
import { BookingSummary, PlaceholderUser, apiErrorMessage } from '../../../models/tracking.model';
import { ReviewCardComponent } from '../../review/review-card.component';
import { ScorePickerComponent } from '../../review/score-picker.component';
import { StarsComponent } from '../../review/stars.component';

const MAX_PHOTOS = 3;
const MAX_PHOTO_SIZE = 10 * 1024 * 1024;
const PHOTO_EXTENSIONS = ['jpg', 'jpeg', 'png'];

/** รีวิวและให้คะแนนร้าน (เจ้าของสัตว์เลี้ยง) / อ่านและตอบกลับรีวิว (พนักงาน) ของการจองที่เลือก */
@Component({
  selector: 'app-review-panel',
  standalone: true,
  imports: [DatePipe, FormsModule, ReviewCardComponent, ScorePickerComponent, StarsComponent],
  templateUrl: './review-panel.component.html'
})
export class ReviewPanelComponent implements OnChanges, OnDestroy {
  @Input({ required: true }) booking!: BookingSummary;
  @Input() isStaff = false;
  @Input() user: PlaceholderUser | null = null;
  @Output() notify = new EventEmitter<string>();

  private readonly api = inject(ReviewService);
  /** อีกฝ่ายเขียนรีวิว/ตอบกลับ/ประเมิน หรือสถานะเปลี่ยน → ดึงข้อมูลใหม่ทันทีโดยไม่ต้องรีเฟรชหน้า */
  private readonly liveSub = inject(ChatLiveService).bookingEvents
    .pipe(takeUntilDestroyed(inject(DestroyRef)))
    .subscribe(id => { if (this.booking && (id === '*' || id === this.booking.bookingId)) this.load(); });
  readonly ratingLabel = RATING_LABEL;
  state: BookingReviewState | null = null;
  loading = false;
  rating = 0;
  comment = '';
  /** รูปประกอบรีวิวที่เลือกไว้ (ไม่บังคับ สูงสุด 3 รูป) พร้อมลิงก์ตัวอย่าง */
  photos: { file: File; preview: string }[] = [];
  readonly maxPhotos = MAX_PHOTOS;
  /** ตอนแก้รีวิว: รูปเดิมที่ยังเก็บไว้ */
  keptPhotos: string[] = [];
  /** กำลังแก้รีวิวที่เขียนไปแล้ว */
  editing = false;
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

  ngOnDestroy(): void { this.clearPhotos(); }

  /** เพิ่มรูปจากหน้าต่างเลือกไฟล์ (เลือกหลายรูปพร้อมกันได้) รวมแล้วไม่เกิน 3 รูป */
  pickPhotos(event: Event): void {
    const input = event.target as HTMLInputElement;
    const files = Array.from(input.files ?? []);
    input.value = ''; // ให้เลือกไฟล์เดิมซ้ำได้หลังลบออก
    this.error = '';
    for (const file of files) {
      const ext = file.name.split('.').pop()?.toLowerCase() ?? '';
      if (!PHOTO_EXTENSIONS.includes(ext)) { this.error = 'แนบได้เฉพาะไฟล์รูปภาพ (JPG, PNG)'; continue; }
      if (file.size > MAX_PHOTO_SIZE) { this.error = 'รูปมีขนาดใหญ่เกินไป (สูงสุดรูปละ 10 MB)'; continue; }
      if (this.totalPhotos >= MAX_PHOTOS) { this.error = `แนบรูปได้สูงสุด ${MAX_PHOTOS} รูป`; break; }
      this.photos.push({ file, preview: URL.createObjectURL(file) });
    }
  }

  get totalPhotos(): number { return this.photos.length + this.keptPhotos.length; }

  /** ลูกค้าแก้รีวิวของตัวเองได้ภายใน 7 วัน (รีวิวที่ถูกผู้ดูแลซ่อนแก้ไม่ได้) */
  canEdit(review: Review): boolean {
    return !this.isStaff && review.customerId === this.user?.id && review.visibility === 'VISIBLE'
      && Date.now() < Date.parse(review.editableUntil);
  }

  startEdit(review: Review): void {
    this.resetForm();
    this.editing = true;
    this.rating = review.rating;
    this.comment = review.comment;
    this.keptPhotos = [...review.photoUrls];
  }

  cancelEdit(): void {
    this.resetForm();
  }

  removeKept(url: string): void {
    this.keptPhotos = this.keptPhotos.filter(u => u !== url);
    this.error = '';
  }

  removePhoto(index: number): void {
    URL.revokeObjectURL(this.photos[index].preview);
    this.photos.splice(index, 1);
    this.error = '';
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
    const files = this.photos.map(p => p.file);
    const wasEditing = this.editing;
    const request = wasEditing
      ? this.api.editReview(this.booking.bookingId, this.user.id, this.rating, this.comment.trim(), this.keptPhotos, files)
      : this.api.writeReview(this.booking.bookingId, this.user.id, this.rating, this.comment.trim(), files);
    request.subscribe({
      next: posted => {
        this.posting = false;
        this.state = { ...this.state!, review: posted.review, shopRating: posted.shopRating };
        this.resetForm();
        this.notify.emit(wasEditing ? 'แก้ไขรีวิวแล้ว'
          : `ขอบคุณสำหรับรีวิว! คะแนนเฉลี่ยของร้านตอนนี้ ${posted.shopRating.averageRating.toFixed(1)} ดาว`);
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
    this.editing = false;
    this.keptPhotos = [];
    this.clearPhotos();
  }

  private clearPhotos(): void {
    this.photos.forEach(p => URL.revokeObjectURL(p.preview));
    this.photos = [];
  }
}
