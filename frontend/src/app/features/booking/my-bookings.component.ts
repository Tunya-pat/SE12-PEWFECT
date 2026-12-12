import { Component, inject, signal } from '@angular/core';
import { Booking, BookingApiService, DEMO, STATUS_UI, fmtDate } from '../../core/api/booking.service';
import { Pet, PetApiService } from '../../core/api/pet.service';

@Component({
  selector: 'app-my-bookings',
  standalone: true,
  template: `
    <section class="wrap">
      <h2>การจองของฉัน</h2>
      @if (bookings().length === 0) { <p class="muted">ยังไม่มีการจอง</p> }
      @for (b of bookings(); track b.id) {
        <article class="card">
          <header>
            <span class="badge" [style.background]="ui[b.status].bg">{{ ui[b.status].label }}</span>
            <small class="muted">{{ fmt(b.createdAt) }}</small>
          </header>
          @for (it of b.items; track $index) {
            <p>{{ petName(it.petId) }} · {{ it.bookingType === 'boarding' ? 'ฝากเลี้ยง' : 'อาบน้ำ/ตัดขน' }}
              @if (it.checkIn) { <br><small class="muted">เข้า {{ it.checkIn }} → ออก {{ it.checkOut }}</small> }
              @else if (it.startAt) { <br><small class="muted">{{ fmt(it.startAt) }}</small> }</p>
          }
          <p><b>{{ b.totalPrice }}</b> บาท</p>
          @if (b.rejectReason) { <p class="muted">เหตุผลที่ร้านปฏิเสธ: {{ b.rejectReason }}</p> }
          @if (b.status === 'PENDING' || b.status === 'CONFIRMED') {
            <button class="cancel" (click)="cancel(b)">ยกเลิกการจอง</button>
          }
        </article>
      }
      @if (error()) { <p class="err">{{ error() }}</p> }
    </section>
  `,
  styles: [`
    .wrap { max-width: 560px; margin: 0 auto; padding: 24px 16px; color: var(--bark, #453A30); }
    .card { background: #fff; border: 1px solid #E9DFCF; border-radius: 20px; padding: 16px; margin-bottom: 12px; box-shadow: 0 6px 18px rgba(69,58,48,.08); }
    header { display: flex; justify-content: space-between; align-items: center; }
    .badge { border-radius: 999px; padding: 4px 12px; font-size: 13px; font-weight: 600; color: #2B2621; }
    .cancel { border: 2px solid var(--pumpkin, #D98345); background: transparent; color: #A85A1C; border-radius: 999px; padding: 8px 18px; font-weight: 600; font-size: 14px; font-family: inherit; cursor: pointer; }
    .muted { color: #7A6B5C; } .err { background: #F0C4BA; padding: 10px 14px; border-radius: 12px; }
  `],
})
export class MyBookingsComponent {
  private api = inject(BookingApiService);
  readonly ui = STATUS_UI;
  readonly fmt = fmtDate;
  bookings = signal<Booking[]>([]);
  private petApi = inject(PetApiService);
  pets = signal<Pet[]>([]);
  error = signal('');

  constructor() { this.load(); this.petApi.list().subscribe((p) => this.pets.set(p)); }

  petName(id: string) { return this.pets().find((p) => p.id === id)?.name ?? 'สัตว์ที่ถูกลบแล้ว'; }

  load() {
    this.api.mine(DEMO.userId).subscribe({
      next: (b) => this.bookings.set(b),
      error: () => this.error.set('โหลดรายการจองไม่สำเร็จ ตรวจว่า Backend เปิดอยู่'),
    });
  }

  cancel(b: Booking) {
    this.api.changeStatus(b.id, 'CANCELLED', DEMO.userId, 'ลูกค้ายกเลิก').subscribe({
      next: () => this.load(),
      error: () => this.error.set('ยกเลิกไม่สำเร็จ'),
    });
  }
}
