import { DecimalPipe } from '@angular/common';
import { Component, inject, output, signal } from '@angular/core';
import { finalize } from 'rxjs';
import { BookingRow, Dispute, PortalApi } from '../../../core/api/portal-api.service';
import { apiError } from '../../../core/api/api-http';
import { FormsModule } from '@angular/forms';

@Component({
  selector: 'app-customer-dispute',
  imports: [DecimalPipe, FormsModule],
  templateUrl: './customer-dispute.component.html',
  styleUrl: './customer-dispute.component.css'
})
export class CustomerDisputeComponent {
  readonly back = output<void>();
  readonly categories = [
    { id: 'refund', label: 'ข้อพิพาทการคืนเงินมัดจำ', description: 'ยกเลิกตามเงื่อนไขหรือยอดชำระไม่ตรง', icon: 'receipt' },
    { id: 'service', label: 'คำร้องเรียนคุณภาพบริการ', description: 'บริการไม่ตรงตามที่ตกลงไว้', icon: 'alert' },
    { id: 'incident', label: 'รายงานเหตุสัตว์เลี้ยง', description: 'บาดเจ็บ แพ้ หรืออาการผิดปกติหลังรับบริการ', icon: 'ticket' }
  ];
  readonly api = inject(PortalApi);
  bookings: BookingRow[] = [];
  cases: Dispute[] = [];
  saving = false;
  error = '';

  ngOnInit(): void {
    this.api.history().subscribe({
      next: rows => this.bookings = rows,
      error: error => this.error = apiError(error, 'โหลดรายการจองไม่สำเร็จ')
    });
    this.loadCases();
  }

  private loadCases(): void {
    this.api.disputes().subscribe({
      next: rows => this.cases = rows,
      error: error => this.error = apiError(error, 'โหลดข้อพิพาทไม่สำเร็จ')
    });
  }
  readonly outcomes = ['คืนเงินมัดจำเต็มจำนวน', 'ขอคืนเงินบางส่วน', 'ให้ตรวจสอบและชี้แจง', 'ขอให้ติดตามอาการสัตว์เลี้ยง'];
  readonly files = signal<File[]>([]);
  readonly fileError = signal('');
  readonly submitted = signal(false);

  categoryId = this.categories[0].id;
  bookingId = '';
  eventDate = '';
  subject = '';
  detail = '';
  outcome = '';
  amount: number | null = null;

  get booking() { return this.bookings.find(booking => booking.id === this.bookingId); }

  pickFiles(input: HTMLInputElement): void {
    const selected = Array.from(input.files ?? []);
    input.value = '';
    if (!selected.length) return;
    if (selected.some(file => !/\.(jpe?g|png|pdf)$/i.test(file.name))) {
      this.fileError.set('กรุณาเลือกไฟล์ JPG, PNG หรือ PDF');
      return;
    }
    if (this.files().length + selected.length > 5) {
      this.fileError.set('แนบหลักฐานได้สูงสุด 5 ไฟล์');
      return;
    }
    this.files.update(files => [...files, ...selected]);
    this.fileError.set('');
  }

  removeFile(index: number): void {
    this.files.update(files => files.filter((_, itemIndex) => itemIndex !== index));
    this.fileError.set('');
  }

  submit(valid: boolean): void {
    if (!valid || !this.booking || !this.subject.trim() || !this.detail.trim()) return;
    if (this.saving) return;
    this.error = '';
    this.submitted.set(false);
    const payload = new FormData();
    payload.set('bookingId', this.bookingId);
    payload.set('category', this.categoryId);
    payload.set('subject', this.subject);
    payload.set('description', this.detail);
    payload.set('eventDate', this.eventDate);
    payload.set('outcome', this.outcome);
    if (this.amount !== null) payload.set('amount', String(this.amount));
    this.files().forEach(file => payload.append('files', file));
    this.saving = true;
    this.api.createDispute(payload).pipe(finalize(() => this.saving = false)).subscribe({
      next: () => {
        this.submitted.set(true);
        this.bookingId = this.eventDate = this.subject = this.detail = this.outcome = '';
        this.amount = null;
        this.files.set([]);
        this.loadCases();
      },
      error: error => this.error = apiError(error, 'ส่งคำร้องไม่สำเร็จ')
    });
  }
}
