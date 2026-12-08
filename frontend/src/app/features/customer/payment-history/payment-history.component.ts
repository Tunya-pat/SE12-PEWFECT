import { Component, EventEmitter, inject, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Booking, Payment, PAYMENT_TYPE_LABEL, PaymentType, SERVICE_TYPE_LABEL, ServiceType } from '../shared/booking.model';
import { BookingStore } from '../shared/booking.store';
import { ThDatePipe } from '../../../shared/pipes/th-date.pipe';

interface HistoryRow { booking: Booking; payment: Payment; }

@Component({
  selector: 'app-payment-history',
  standalone: true,
  imports: [CommonModule, FormsModule, ThDatePipe],
  templateUrl: './payment-history.component.html',
  styleUrls: ['../shared/bookings.css']
})
export class PaymentHistoryComponent {
  @Output() openBooking = new EventEmitter<string>();

  readonly store = inject(BookingStore);
  readonly typeLabel = PAYMENT_TYPE_LABEL;
  readonly serviceLabel = SERVICE_TYPE_LABEL;
  readonly serviceTypes = Object.keys(SERVICE_TYPE_LABEL) as ServiceType[];
  readonly paymentTypes = Object.keys(PAYMENT_TYPE_LABEL) as PaymentType[];

  search = '';
  serviceFilter: ServiceType | 'all' = 'all';
  typeFilter: PaymentType | 'all' = 'all';
  selectedPaymentId = '';

  get rows(): HistoryRow[] {
    const q = this.search.trim().toLowerCase();
    return this.store.confirmedPayments().filter(({ booking, payment }) =>
      (this.serviceFilter === 'all' || booking.serviceType === this.serviceFilter) &&
      (this.typeFilter === 'all' || payment.type === this.typeFilter) &&
      (!q || `${booking.id} ${booking.shop} ${booking.service}`.toLowerCase().includes(q)));
  }

  get selected(): HistoryRow | undefined {
    const rows = this.rows;
    return rows.find(r => r.payment.id === this.selectedPaymentId) ?? rows[0];
  }
}
