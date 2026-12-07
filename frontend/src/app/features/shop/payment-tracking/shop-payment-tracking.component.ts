import { ChangeDetectorRef, Component, HostListener, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ThDatePipe } from '../../../shared/pipes/th-date.pipe';
import { PAYMENT_TYPE_TEXT } from '../../finance-shared/finance.model';
import { BOOKING_STATUS_TEXT } from '../../../mock/booking-system.mock';
import { apiErrorMessage } from '../../../core/api/api-error';
import { BookingPaymentView, PaymentPart, SHOP_PAY_STATUS_TEXT, ShopPaymentService, ShopPayStatus } from '../shared/shop-payment.service';

type LoadState = 'loading' | 'ready' | 'error';

/** หน้าติดตามการชำระเงินของแต่ละการจอง สำหรับผู้แทนร้านค้า (อ่านอย่างเดียว) */
@Component({
  selector: 'app-shop-payment-tracking',
  standalone: true,
  imports: [CommonModule, FormsModule, ThDatePipe],
  templateUrl: './shop-payment-tracking.component.html',
  styleUrls: ['../../finance-shared/admin.css', '../shared/shop-finance.css']
})
export class ShopPaymentTrackingComponent implements OnInit {
  readonly service = inject(ShopPaymentService);
  /** แอปนี้เป็น zoneless — ข้อมูลที่มาแบบ async ต้องบอก Angular ให้วาดหน้าจอใหม่เอง */
  private readonly cdr = inject(ChangeDetectorRef);
  readonly statusText = SHOP_PAY_STATUS_TEXT;
  readonly bookingStatusText = BOOKING_STATUS_TEXT;
  readonly typeText = PAYMENT_TYPE_TEXT;
  readonly statuses: ShopPayStatus[] = ['PENDING', 'PENDING_REVIEW', 'CONFIRMED', 'REJECTED'];

  state: LoadState = 'loading';
  errorMessage = '';
  items: BookingPaymentView[] = [];

  search = '';
  dateFrom = '';
  dateTo = '';
  statusFilter: ShopPayStatus | 'ALL' = 'ALL';
  selected: BookingPaymentView | null = null;

  ngOnInit(): void {
    this.reload();
  }

  async reload(): Promise<void> {
    this.state = 'loading';
    this.selected = null;
    try {
      this.items = await this.service.load(this.service.representative.shopId);
      this.state = 'ready';
    } catch (e) {
      this.errorMessage = apiErrorMessage(e, 'ไม่สามารถโหลดข้อมูลการชำระเงินได้ชั่วคราว');
      this.state = 'error';
    }
    this.cdr.markForCheck();
  }

  count(s: ShopPayStatus): number {
    return this.items.filter(i => i.overall === s).length;
  }

  toggleStatus(s: ShopPayStatus): void {
    this.statusFilter = this.statusFilter === s ? 'ALL' : s;
  }

  get rows(): BookingPaymentView[] {
    const q = this.search.trim().toLowerCase();
    return this.items
      .filter(i => {
        const b = i.booking, day = b.appointmentAt.slice(0, 10);
        return (this.statusFilter === 'ALL' || i.overall === this.statusFilter) &&
          (!this.dateFrom || day >= this.dateFrom) && (!this.dateTo || day <= this.dateTo) &&
          (!q || `${b.bookingId} ${b.customerName} ${b.petName} ${b.service}`.toLowerCase().includes(q));
      })
      .sort((a, b) => b.booking.appointmentAt.localeCompare(a.booking.appointmentAt));
  }

  get hasFilters(): boolean {
    return !!(this.search || this.dateFrom || this.dateTo || this.statusFilter !== 'ALL');
  }

  clearFilters(): void {
    this.search = this.dateFrom = this.dateTo = '';
    this.statusFilter = 'ALL';
  }

  tone(s: ShopPayStatus): string {
    return { PENDING: '', PENDING_REVIEW: 'warn', CONFIRMED: 'ok', REJECTED: 'err' }[s];
  }

  open(item: BookingPaymentView): void {
    this.selected = item;
  }

  @HostListener('document:keydown.escape')
  close(): void {
    this.selected = null;
  }

  /** คำอธิบายสถานะของงวด สำหรับแผงรายละเอียด */
  partNote(part: PaymentPart, label: string): string {
    const proof = this.service.latestProof(part.payment);
    switch (part.status) {
      case 'CONFIRMED':
        return part.viaFull ? 'ลูกค้าชำระเต็มจำนวนในครั้งเดียว' :
          `ยืนยันโดย${part.payment?.confirmationSource === 'ADMIN' ? 'เจ้าหน้าที่ Pawfect' : 'ระบบตรวจสลิปอัตโนมัติ'}`;
      case 'PENDING_REVIEW':
        return `ลูกค้าส่งสลิป${label}แล้ว อยู่ระหว่างให้ทีมงาน Pawfect ตรวจสอบ${proof?.failureReason ? ' (' + proof.failureReason + ')' : ''} — ร้านค้าไม่ต้องดำเนินการ`;
      case 'REJECTED':
        return `สลิป${label}ไม่ผ่านการตรวจสอบ: ${proof?.rejectionReason ?? 'ข้อมูลในสลิปไม่ถูกต้อง'} — ลูกค้าต้องส่งหลักฐานใหม่ผ่านระบบ`;
      default:
        return `ลูกค้ายังไม่ได้ชำระ${label}ผ่านระบบ`;
    }
  }

  /** สรุปภาพรวมที่อธิบายให้ร้านเข้าใจว่าต้องทำอะไร/ไม่ต้องทำอะไร */
  summary(i: BookingPaymentView): string {
    if (i.overall === 'CONFIRMED') return 'การจองนี้ชำระครบทั้งมัดจำและยอดคงเหลือแล้ว';
    if (i.overall === 'REJECTED') return 'มีสลิปที่ไม่ผ่านการตรวจสอบ ลูกค้าต้องส่งหลักฐานใหม่ผ่านระบบ Pawfect ร้านค้าไม่สามารถรับชำระหรือยืนยันแทนได้';
    if (i.overall === 'PENDING_REVIEW') return 'สลิปอยู่ระหว่างตรวจสอบโดยทีมงาน Pawfect โปรดรอผลก่อนถือว่ายอดนั้นชำระแล้ว';
    if (i.partiallyPaid) return `ยืนยันมัดจำแล้ว แต่ยังมียอดคงเหลือ ฿${i.balance.amount.toLocaleString()} ที่ยังไม่ได้ชำระ — ยังไม่ถือว่าการจองนี้ชำระครบ`;
    return 'ลูกค้ายังไม่ได้ชำระเงินมัดจำ คิวนี้ยังไม่ถือว่ายืนยันการชำระ';
  }

  method(i: BookingPaymentView): string {
    const p = i.balance.payment ?? i.deposit.payment;
    return p?.attemptCount ? 'โอนผ่านบัญชีธนาคาร / PromptPay (แนบสลิป)' : '–';
  }

  verification(part: PaymentPart): string {
    const proof = this.service.latestProof(part.payment);
    if (!proof) return 'ยังไม่มีการส่งสลิป';
    const by = proof.reviewStatus === 'APPROVED' ? ' • ยืนยันโดยเจ้าหน้าที่' : proof.reviewStatus === 'PENDING' ? ' • รอเจ้าหน้าที่ตรวจ' : '';
    return `${proof.verificationStatus ?? 'PENDING'} (ส่งครั้งที่ ${proof.attemptNo})${by}`;
  }
}
