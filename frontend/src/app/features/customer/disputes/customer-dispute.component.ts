import { DecimalPipe } from '@angular/common';
import { Component, output, signal } from '@angular/core';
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
  readonly bookings = [
    { id: 'BK-261204', shop: 'Paw & Bubbles Studio', pet: 'น้องโมจิ (Golden Retriever)', payment: 'PAY-88438', amount: 850 },
    { id: 'BK-261180', shop: 'Happy Paws Hotel', pet: 'น้องมีมี่ (Scottish Fold)', payment: 'PAY-88391', amount: 1200 }
  ];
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
    this.submitted.set(true);
  }
}
