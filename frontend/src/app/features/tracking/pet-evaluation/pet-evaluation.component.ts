import { Component, DestroyRef, EventEmitter, Input, OnChanges, Output, SimpleChanges, inject } from '@angular/core';
import { DatePipe } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ReviewService } from '../../../core/api/review.service';
import { ChatLiveService } from '../../../core/api/chat-live.service';
import { BookingEvaluationState, EVALUATION_CRITERIA, EvaluationScores } from '../../../models/review.model';
import { BookingSummary, PlaceholderUser, apiErrorMessage } from '../../../models/tracking.model';
import { ReportFormComponent } from '../../review/report-form.component';
import { ScorePickerComponent } from '../../review/score-picker.component';
import { StarsComponent } from '../../review/stars.component';

const EMPTY_SCORES: EvaluationScores = { behaviorScore: 0, friendlinessScore: 0, healthScore: 0 };

/** ประเมินสัตว์เลี้ยง (พนักงาน) / ดูผลประเมินของการจองนี้ (เจ้าของ) พร้อมลิงก์ไปหน้าโปรไฟล์สัตว์เลี้ยง */
@Component({
  selector: 'app-pet-evaluation',
  standalone: true,
  imports: [DatePipe, FormsModule, RouterLink, ReportFormComponent, ScorePickerComponent, StarsComponent],
  templateUrl: './pet-evaluation.component.html'
})
export class PetEvaluationComponent implements OnChanges {
  @Input({ required: true }) booking!: BookingSummary;
  @Input() isStaff = false;
  @Input() user: PlaceholderUser | null = null;
  @Output() notify = new EventEmitter<string>();

  private readonly api = inject(ReviewService);
  /** อีกฝ่ายเขียนรีวิว/ตอบกลับ/ประเมิน หรือสถานะเปลี่ยน → ดึงข้อมูลใหม่ทันทีโดยไม่ต้องรีเฟรชหน้า */
  private readonly liveSub = inject(ChatLiveService).bookingEvents
    .pipe(takeUntilDestroyed(inject(DestroyRef)))
    .subscribe(id => { if (this.booking && (id === '*' || id === this.booking.bookingId)) this.load(); });
  readonly criteria = EVALUATION_CRITERIA;
  state: BookingEvaluationState | null = null;
  loading = false;
  scores: EvaluationScores = { ...EMPTY_SCORES };
  note = '';
  saving = false;
  error = '';

  /** ลิงก์โปรไฟล์สัตว์เลี้ยง: พนักงานอยู่ใต้ /shop */
  get profileLink(): string[] | null {
    const petId = this.state?.petId;
    if (!petId) return null;
    return this.isStaff ? ['/shop/pets', petId] : ['/my-pets', petId];
  }

  ngOnChanges(changes: SimpleChanges): void {
    const prev = changes['booking']?.previousValue as BookingSummary | undefined;
    if (changes['booking'] && (prev?.bookingId !== this.booking.bookingId || prev?.currentStatus !== this.booking.currentStatus)) {
      if (prev?.bookingId !== this.booking.bookingId) this.resetForm();
      this.load();
    }
  }

  load(): void {
    this.loading = true;
    this.api.evaluationState(this.booking.bookingId).subscribe({
      next: state => { this.state = state; this.loading = false; },
      error: err => { this.state = null; this.loading = false; this.error = apiErrorMessage(err); }
    });
  }

  get canEvaluate(): boolean {
    return this.isStaff && !!this.state?.serviceCompleted && !this.state.evaluation;
  }

  setScore(key: keyof EvaluationScores, value: number): void {
    this.scores = { ...this.scores, [key]: value };
    this.error = '';
  }

  submit(): void {
    if (!this.user || this.saving) return;
    // 1.1 ตรวจคะแนนก่อนส่ง (Backend ตรวจซ้ำอีกชั้น)
    const missing = this.criteria.find(c => this.scores[c.key] < 1 || this.scores[c.key] > 5);
    if (missing) { this.error = `กรุณาให้คะแนน "${missing.label}" 1–5`; return; }
    this.saving = true;
    this.error = '';
    this.api.evaluate(this.booking.bookingId, this.user.id, this.scores, this.note.trim()).subscribe({
      next: evaluation => {
        this.saving = false;
        this.state = { ...this.state!, evaluation };
        this.resetForm();
        this.notify.emit(`บันทึกผลประเมินน้อง${this.booking.petName}แล้ว เจ้าของจะเห็นในหน้าโปรไฟล์สัตว์เลี้ยง`);
      },
      error: err => { this.saving = false; this.error = apiErrorMessage(err); this.load(); }
    });
  }

  onReported(): void {
    if (this.state?.evaluation) this.state = { ...this.state, evaluation: { ...this.state.evaluation, reportPending: true } };
    this.notify.emit('ส่งรายงานผลประเมินให้ผู้ดูแลระบบแล้ว ระบบจะแจ้งผลการพิจารณาให้ทราบ');
  }

  private resetForm(): void {
    this.scores = { ...EMPTY_SCORES };
    this.note = '';
    this.error = '';
  }
}
