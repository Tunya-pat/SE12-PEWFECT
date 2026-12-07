import { Component, ElementRef, EventEmitter, Input, OnChanges, OnDestroy, Output, SimpleChanges, ViewChild, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { DiaryService } from '../../../core/api/diary.service';
import { BookingSummary, DiaryUpdate, apiErrorMessage, isVideo } from '../../../models/tracking.model';
import { MediaViewerComponent } from '../media-viewer/media-viewer.component';

const ALLOWED_EXTENSIONS = ['jpg', 'jpeg', 'png', 'mp4'];
const MAX_SIZE = 50 * 1024 * 1024;
const UNSUPPORTED = 'ไม่รองรับรูปแบบไฟล์นี้ ระบบรองรับเฉพาะไฟล์รูปภาพ (JPG, PNG) และวิดีโอ (MP4)';

/** U2 Upload Diary Post (พนักงาน) + U3 View Diary History (ลูกค้า) */
@Component({ selector: 'app-diary-timeline', standalone: true, imports: [CommonModule, FormsModule, MediaViewerComponent], templateUrl: './diary-timeline.component.html' })
export class DiaryTimelineComponent implements OnChanges, OnDestroy {
  @Input({ required: true }) booking!: BookingSummary;
  @Input() isStaff = false;
  @Output() notify = new EventEmitter<string>();
  @ViewChild('fileInput') fileInput?: ElementRef<HTMLInputElement>;

  private readonly api = inject(DiaryService);
  readonly isVideo = isVideo;

  entries: DiaryUpdate[] = [];
  loading = false;
  caption = '';
  file: File | null = null;
  preview: string | null = null;
  posting = false;
  error = '';
  /** รูปที่เปิดดูขนาดใหญ่อยู่ (null = ไม่ได้เปิด) */
  viewing: DiaryUpdate | null = null;

  /** โพสต์ได้เฉพาะตอนเช็คอินแล้วและยังไม่เสร็จสิ้น */
  get canPost(): boolean {
    return this.isStaff && !!this.booking.currentStatus && this.booking.currentStatus !== 'COMPLETED';
  }

  ngOnChanges(changes: SimpleChanges): void {
    const prev = changes['booking']?.previousValue as BookingSummary | undefined;
    if (changes['booking'] && prev?.bookingId !== this.booking.bookingId) {
      this.resetForm();
      this.load();
    }
  }

  ngOnDestroy(): void { this.clearPreview(); }

  load(): void {
    this.loading = true;
    this.api.list(this.booking.bookingId).subscribe({
      next: list => { this.entries = list; this.loading = false; },
      error: () => { this.entries = []; this.loading = false; }
    });
  }

  pickFile(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0] ?? null;
    this.error = '';
    this.clearPreview();
    this.file = null;
    if (!file) return;
    const ext = file.name.split('.').pop()?.toLowerCase() ?? '';
    if (!ALLOWED_EXTENSIONS.includes(ext)) { this.error = UNSUPPORTED; input.value = ''; return; }
    if (file.size > MAX_SIZE) { this.error = 'ไฟล์มีขนาดใหญ่เกินไป (สูงสุด 50 MB)'; input.value = ''; return; }
    this.file = file;
    this.preview = URL.createObjectURL(file);
  }

  /** เอาไฟล์ที่เลือกไว้ออก (ยังไม่ได้โพสต์) */
  removeFile(): void {
    this.file = null;
    this.error = '';
    this.clearPreview();
    if (this.fileInput) this.fileInput.nativeElement.value = '';
  }

  submit(form: HTMLFormElement): void {
    if (!this.file && !this.caption.trim()) { this.error = 'กรุณาแนบรูป/วิดีโอ หรือพิมพ์ข้อความบรรยาย'; return; }
    this.posting = true;
    this.error = '';
    this.api.post(this.booking.bookingId, this.caption.trim(), this.file).subscribe({
      next: entry => {
        this.entries = [entry, ...this.entries];
        this.posting = false;
        this.resetForm();
        form.reset();
        this.notify.emit('โพสต์ไดอารี่แล้ว ลูกค้าจะเห็นในไทม์ไลน์และได้รับแจ้งในห้องแชท');
      },
      error: err => { this.posting = false; this.error = apiErrorMessage(err); }
    });
  }

  private resetForm(): void {
    this.caption = '';
    this.file = null;
    this.error = '';
    this.clearPreview();
  }

  private clearPreview(): void {
    if (this.preview) URL.revokeObjectURL(this.preview);
    this.preview = null;
  }
}
