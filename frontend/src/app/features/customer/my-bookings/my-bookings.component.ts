import { Component, EventEmitter, inject, Input, OnChanges, Output } from '@angular/core';
import { PaymentType } from '../shared/booking.model';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Booking, BookingView, PAYMENT_STATUS_LABEL, PaymentStatus } from '../shared/booking.model';
import { BookingStore } from '../shared/booking.store';
import { ThDatePipe } from '../../../shared/pipes/th-date.pipe';
import { PaySlipComponent } from '../pay-slip/pay-slip.component';
import { PaymentStatusComponent } from '../payment-status/payment-status.component';
import { PaymentHistoryComponent } from '../payment-history/payment-history.component';

@Component({
  selector: 'app-my-bookings',
  standalone: true,
  imports: [CommonModule, FormsModule, ThDatePipe, PaySlipComponent, PaymentStatusComponent, PaymentHistoryComponent],
  templateUrl: './my-bookings.component.html',
  styleUrls: ['../shared/bookings.css']
})
export class MyBookingsComponent implements OnChanges {
  /** เปลี่ยนค่าทุกครั้งที่กดเมนู "รายการจองของฉัน" ที่ header เพื่อกลับมาหน้ารายการจอง */
  @Input() resetToken = 0;
  @Output() notify = new EventEmitter<string>();

  readonly store = inject(BookingStore);
  readonly statusLabel = PAYMENT_STATUS_LABEL;
  readonly tabs: { key: Exclude<BookingView, 'list'>; label: string }[] = [
    { key: 'pay', label: 'ชำระเงิน & ส่งสลิป' },
    { key: 'status', label: 'ติดตามสถานะ' },
    { key: 'history', label: 'ประวัติการชำระเงิน' }
  ];
  readonly titles: Record<BookingView, string> = {
    list: 'รายการจองของฉัน',
    pay: 'ชำระเงินและส่งหลักฐาน',
    status: 'ติดตามสถานะการชำระเงิน',
    history: 'ประวัติการชำระเงิน'
  };
  readonly subtitles: Record<BookingView, string> = {
    list: 'เลือกรายการจองเพื่อตรวจสอบรายละเอียดและชำระเงิน',
    pay: 'ขั้นตอน: ตรวจสอบข้อมูล → โอนเงิน → อัปโหลดสลิป',
    status: 'ติดตามความคืบหน้าการตรวจสอบสลิปของแต่ละรายการจอง',
    history: 'รายการชำระเงินที่ได้รับการยืนยันแล้ว คลิกแต่ละรายการเพื่อดูรายละเอียด'
  };

  view: BookingView = 'list';
  selectedId = '';
  search = '';
  statusFilter: PaymentStatus | 'all' = 'all';

  /** ทุกครั้งที่เข้าเมนูนี้ ให้กลับไปหน้ารายการและโหลดข้อมูลล่าสุดจาก backend */
  ngOnChanges(): void {
    this.view = 'list';
    this.store.load();
  }

  /** ยอดที่ต้องชำระตอนนี้ (งวดแรก = มัดจำ, หลังยืนยันมัดจำ = ยอดคงเหลือ) */
  dueNow(b: Booking): number {
    const type: PaymentType = b.server?.allowedTypes.includes('BALANCE') ? 'BALANCE' : 'DEPOSIT';
    return this.store.amountDue(b, type);
  }

  dueLabel(b: Booking): string {
    return b.server?.allowedTypes.includes('BALANCE') ? 'ยอดคงเหลือที่ต้องชำระตอนนี้' : 'ยอดมัดจำที่ต้องชำระตอนนี้';
  }

  get filtered(): Booking[] {
    const q = this.search.trim().toLowerCase();
    return this.store.bookings.filter(b =>
      (this.statusFilter === 'all' || b.paymentStatus === this.statusFilter) &&
      (!q || `${b.id} ${b.service} ${b.shop}`.toLowerCase().includes(q)));
  }

  /** รายการที่แสดงในแผงด้านขวา (ถ้ารายการที่เลือกถูกกรองออก จะแสดงรายการแรกแทน) */
  get selected(): Booking | undefined {
    const list = this.filtered;
    return list.find(b => b.id === this.selectedId) ?? list[0];
  }

  go(view: BookingView, bookingId?: string): void {
    if (bookingId) this.selectedId = bookingId;
    this.view = view;
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  clearFilters(): void {
    this.search = '';
    this.statusFilter = 'all';
  }
}
