import { Component, ElementRef, EventEmitter, Input, OnChanges, OnDestroy, Output, SimpleChanges, ViewChild, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { DiaryService } from '../../../core/api/diary.service';
import { ChatLiveService } from '../../../core/api/chat-live.service';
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
  /** id พนักงานที่ใช้แก้/ลบโพสต์ (PLACEHOLDER จนกว่าจะมีระบบ login) */
  @Input() staffId: string | null = null;
  @Output() notify = new EventEmitter<string>();
  @ViewChild('fileInput') fileInput?: ElementRef<HTMLInputElement>;

  private readonly api = inject(DiaryService);
  /** ร้านโพสต์ไดอารี่ใหม่ → ไทม์ไลน์ที่เปิดอยู่ดึงใหม่ทันที ไม่ต้องรีเฟรชหน้า */
  private readonly liveSub = inject(ChatLiveService).bookingEvents.subscribe(id => {
    if (this.booking && (id === '*' || id === this.booking.bookingId)) this.load(true);
  });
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
  /** โพสต์ที่กำลังแก้ข้อความ / รอยืนยันลบ */
  editingId: string | null = null;
  editCaption = '';
  confirmDeleteId: string | null = null;
  busyId: string | null = null;
  entryError = '';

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

  ngOnDestroy(): void {
    this.liveSub.unsubscribe();
    this.clearPreview();
  }

  /** silent = อัปเดตเบื้องหลัง ไม่แสดง "กำลังโหลด" และไม่ล้างรายการถ้าดึงไม่สำเร็จ */
  load(silent = false): void {
    const bookingId = this.booking.bookingId;
    if (!silent) this.loading = true;
    this.api.list(bookingId).subscribe({
      next: list => {
        if (bookingId !== this.booking.bookingId) return; // เปลี่ยนรายการไปแล้วระหว่างรอ
        this.entries = list;
        this.loading = false;
      },
      error: () => {
        if (silent) return;
        this.entries = [];
        this.loading = false;
      }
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

  startEdit(entry: DiaryUpdate): void {
    this.editingId = entry.id;
    this.editCaption = entry.caption;
    this.confirmDeleteId = null;
    this.entryError = '';
  }

  cancelEdit(): void {
    this.editingId = null;
    this.entryError = '';
  }

  saveEdit(entry: DiaryUpdate): void {
    if (!this.staffId || this.busyId) return;
    const caption = this.editCaption.trim();
    if (!caption && !entry.mediaUrl) { this.entryError = 'โพสต์ที่ไม่มีรูป/วิดีโอต้องมีข้อความบรรยาย'; return; }
    this.busyId = entry.id;
    this.entryError = '';
    this.api.editCaption(this.booking.bookingId, entry.id, this.staffId, caption).subscribe({
      next: saved => {
        this.busyId = null;
        this.editingId = null;
        this.entries = this.entries.map(e => e.id === saved.id ? saved : e);
        this.notify.emit('แก้ไขไดอารี่แล้ว');
      },
      error: err => { this.busyId = null; this.entryError = apiErrorMessage(err); }
    });
  }

  askDelete(entry: DiaryUpdate): void {
    this.confirmDeleteId = entry.id;
    this.editingId = null;
    this.entryError = '';
  }

  confirmDelete(entry: DiaryUpdate): void {
    if (!this.staffId || this.busyId) return;
    this.busyId = entry.id;
    this.entryError = '';
    this.api.delete(this.booking.bookingId, entry.id, this.staffId).subscribe({
      next: () => {
        this.busyId = null;
        this.confirmDeleteId = null;
        this.entries = this.entries.filter(e => e.id !== entry.id);
        this.notify.emit('ลบโพสต์ไดอารี่แล้ว');
      },
      error: err => { this.busyId = null; this.entryError = apiErrorMessage(err); }
    });
  }

  private resetForm(): void {
    this.editingId = null;
    this.confirmDeleteId = null;
    this.entryError = '';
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
