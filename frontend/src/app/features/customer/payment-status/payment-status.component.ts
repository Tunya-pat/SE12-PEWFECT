import { Component, EventEmitter, inject, Input, OnChanges, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Booking, Payment, PaymentType, PAYMENT_STATUS_LABEL, PAYMENT_TYPE_LABEL } from '../shared/booking.model';
import { BookingStore } from '../shared/booking.store';
import { ThDatePipe } from '../../../shared/pipes/th-date.pipe';

const ORDER: Record<Booking['paymentStatus'], number> = { REJECTED: 0, WAIT_PAY: 1, PENDING: 2, CONFIRMED: 3 };

/** สีของแต่ละขั้นใน timeline: done = ผ่านแล้ว, warn = กำลังดำเนินการ, error = ไม่ผ่าน, todo = ยังไม่ถึง */
export type StepTone = 'done' | 'warn' | 'error' | 'todo';
export interface TrackStep { title: string; sub: string; icon: string; tone: StepTone; }

@Component({
  selector: 'app-payment-status',
  standalone: true,
  imports: [CommonModule, FormsModule, ThDatePipe],
  templateUrl: './payment-status.component.html',
  styleUrls: ['../shared/bookings.css']
})
export class PaymentStatusComponent implements OnChanges {
  /** รหัสการจองที่ต้องการให้แสดงเมื่อเข้าหน้านี้ */
  @Input() highlightId = '';
  @Output() pay = new EventEmitter<string>();

  readonly store = inject(BookingStore);
  readonly statusLabel = PAYMENT_STATUS_LABEL;
  readonly typeLabel = PAYMENT_TYPE_LABEL;

  selectedId = '';

  ngOnChanges(): void {
    if (this.highlightId) this.selectedId = this.highlightId;
  }

  /** รายการที่ต้องดำเนินการขึ้นก่อน (ไม่ผ่าน → รอชำระ → รอตรวจ → ยืนยันแล้ว) */
  get bookings(): Booking[] {
    return [...this.store.bookings].sort((a, b) => ORDER[a.paymentStatus] - ORDER[b.paymentStatus]);
  }

  get booking(): Booking | undefined {
    return this.store.find(this.selectedId) ?? this.bookings[0];
  }

  /** หลักฐานทุกครั้ง เรียงจากล่าสุด พร้อมลำดับครั้งที่ส่ง */
  attempts(b: Booking): { no: number; payment: Payment }[] {
    return b.payments.map((payment, i) => ({ no: i + 1, payment })).reverse();
  }

  /** ประเภทการชำระของรอบนี้: ใช้ของสลิปล่าสุด ถ้ายังไม่ส่งถือเป็นมัดจำ */
  roundType(b: Booking): PaymentType {
    return this.store.latestPayment(b)?.type ?? 'DEPOSIT';
  }

  roundAmount(b: Booking): number {
    return this.store.latestPayment(b)?.amount ?? this.store.deposit(b);
  }

  time(iso?: string): string {
    return iso ? `${iso.slice(11, 16)} น.` : '';
  }

  steps(b: Booking): TrackStep[] {
    const p = this.store.latestPayment(b);
    const s = b.paymentStatus;
    return [
      p && s !== 'WAIT_PAY'
        ? { title: '1. ส่งหลักฐานแล้ว', sub: this.time(p.submittedAt), icon: '⇪', tone: 'done' }
        : { title: '1. ส่งหลักฐาน', sub: 'ยังไม่ได้ส่งสลิป', icon: '⇪', tone: 'warn' },
      {
        title: '2. ตรวจสอบสลิป', icon: '⌕',
        ...({
          WAIT_PAY: { sub: 'รอส่งสลิป', tone: 'todo' },
          PENDING: { sub: 'กำลังตรวจสอบ', tone: 'warn' },
          CONFIRMED: { sub: 'ตรวจสอบยอดถูกต้อง', tone: 'done' },
          REJECTED: { sub: 'ตรวจพบข้อมูลไม่ตรง', tone: 'done' }
        } as const)[s]
      },
      {
        title: '3. ผลการตรวจสอบ',
        ...({
          WAIT_PAY: { sub: 'รอดำเนินการ', icon: '…', tone: 'todo' },
          PENDING: { sub: 'รอผลการตรวจสอบ', icon: '⏳', tone: 'warn' },
          CONFIRMED: { sub: p?.reviewedAt ? `ยืนยันเมื่อ ${this.time(p.reviewedAt)}` : 'ผ่านการตรวจสอบ', icon: '✓', tone: 'done' },
          REJECTED: { sub: 'ไม่ผ่านการตรวจสอบ', icon: '!', tone: 'error' }
        } as const)[s]
      },
      s === 'CONFIRMED'
        ? { title: '4. ยืนยันคิวบริการ', sub: `พร้อมรับบริการ ${b.time} น.`, icon: '🐾', tone: 'done' }
        : { title: '4. ยืนยันคิวบริการ', sub: s === 'PENDING' ? 'รอผลยืนยัน' : 'รอดำเนินการ', icon: '🐾', tone: 'todo' }
    ];
  }
}
