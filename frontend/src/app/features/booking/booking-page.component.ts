import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { BookingApiService, DEMO, RoomNight, TimeSlot, fmtDate } from '../../core/api/booking.service';
import { Pet, PetApiService } from '../../core/api/pet.service';

type Mode = 'grooming' | 'boarding';

@Component({
  selector: 'app-booking-page',
  standalone: true,
  template: `
    <section class="wrap">
      <h2>จองบริการสัตว์เลี้ยง</h2>

      <div class="chips">
        <button class="chip" [class.on]="mode() === 'grooming'" (click)="setMode('grooming')">อาบน้ำ/ตัดขน</button>
        <button class="chip" [class.on]="mode() === 'boarding'" (click)="setMode('boarding')">ฝากเลี้ยง</button>
      </div>

      @if (mode() === 'grooming') {
        <h3>1. เลือกบริการ</h3>
        <div class="chips">
          @for (s of services; track s.id) {
            <button class="chip" [class.on]="s.id === serviceId()" (click)="pickService(s.id)">{{ s.name }} · {{ s.price }} บาท</button>
          }
        </div>
      } @else {
        <h3>1. เลือกห้อง</h3>
        <div class="chips">
          @for (r of rooms; track r.id) {
            <button class="chip" [class.on]="r.id === roomId()" (click)="pickRoom(r.id)">{{ r.name }} · {{ r.pricePerNight }} บาท/คืน</button>
          }
        </div>
      }

      <h3>2. เลือกสัตว์เลี้ยง</h3>
      @if (pets().length === 0) { <p class="muted">ยังไม่มีสัตว์เลี้ยง กรุณาเพิ่มที่เมนู "สัตว์เลี้ยง" ก่อน</p> }
      <select (change)="petId.set($any($event.target).value)">
        @for (p of pets(); track p.id) { <option [value]="p.id">{{ p.name }}</option> }
      </select>

      @if (mode() === 'grooming') {
        <h3>3. เลือกช่วงเวลา</h3>
        @if (slots().length === 0) { <p class="muted">ยังไม่มีช่วงเวลาว่างสำหรับบริการนี้</p> }
        <div class="slots">
          @for (s of slots(); track s.id) {
            <button class="slot" [class.on]="s.id === slotId()" (click)="slotId.set(s.id)">
              {{ fmt(s.startAt) }}<small>ว่าง {{ s.available }} คิว</small>
            </button>
          }
        </div>
      } @else {
        <h3>3. เลือกวันเข้า-ออก</h3>
        <div class="dates">
          <label>วันเข้า<input type="date" [min]="today" (change)="setCheckIn($any($event.target).value)"></label>
          <label>วันออก<input type="date" [min]="today" (change)="setCheckOut($any($event.target).value)"></label>
        </div>
        @if (nights() > 0) {
          <p [class.muted]="roomOk()">
            {{ nights() }} คืน · {{ roomOk() ? 'ห้องว่างครบทุกคืน' : 'ห้องไม่ว่างครบทุกคืน เลือกวันอื่น' }}
          </p>
        } @else if (checkIn() && checkOut()) {
          <p class="muted">วันออกต้องหลังวันเข้า</p>
        }
      }

      <h3>4. หมายเหตุ (ถ้ามี)</h3>
      <textarea rows="3" placeholder="เช่น แพ้แชมพูกลิ่นส้ม" (input)="note.set($any($event.target).value)"></textarea>

      <div class="total">รวม <b>{{ total() }}</b> บาท</div>
      <button class="btn" [disabled]="loading()" (click)="submit()">
        {{ loading() ? 'กำลังจอง...' : 'ยืนยันการจอง' }}
      </button>

      @if (message(); as m) { <p class="msg" [class.err]="m.type === 'err'" [attr.role]="m.type === 'err' ? 'alert' : 'status'">{{ m.text }}</p> }
    </section>
  `,
  styles: [`
    .wrap { max-width: 560px; margin: 0 auto; padding: 24px 16px; color: var(--bark, #453A30); }
    h3 { font-size: 16px; margin: 20px 0 8px; }
    .chips, .slots, .dates { display: flex; flex-wrap: wrap; gap: 8px; }
    .dates label { flex: 1; display: block; }
    .chip, .slot { border: 1px solid #E9DFCF; background: #fff; border-radius: 999px; padding: 8px 16px; font: inherit; color: inherit; cursor: pointer; }
    .slot { border-radius: 16px; display: flex; flex-direction: column; text-align: left; }
    .slot small { color: #7A6B5C; }
    .on { background: var(--oat, #D9C6A6); border-color: var(--oat, #D9C6A6); }
    select, textarea, input { width: 100%; font: inherit; padding: 10px 12px; border: 1px solid #E9DFCF; border-radius: 12px; background: #fff; color: inherit; }
    .total { margin: 20px 0 12px; font-size: 18px; }
    .btn { width: 100%; border: 0; border-radius: 999px; padding: 14px; font-weight: 600; font-size: 16px; font-family: inherit; background: var(--pumpkin, #D98345); color: var(--bark, #453A30); cursor: pointer; }
    .btn:disabled { opacity: .5; cursor: not-allowed; }
    .msg { margin-top: 12px; padding: 10px 14px; border-radius: 12px; background: #CFE3C5; }
    .msg.err { background: #F0C4BA; }
    .muted { color: #7A6B5C; }
  `],
})
export class BookingPageComponent {
  private api = inject(BookingApiService);
  readonly services = DEMO.services;
  readonly rooms = DEMO.rooms;
  private petApi = inject(PetApiService);
  pets = signal<Pet[]>([]);
  readonly fmt = fmtDate;
  readonly today = new Date().toISOString().slice(0, 10);

  mode = signal<Mode>('grooming');
  petId = signal('');
  note = signal('');
  loading = signal(false);
  message = signal<{ type: 'ok' | 'err'; text: string } | null>(null);

  // อาบน้ำ/ตัดขน
  serviceId = signal(DEMO.services[0].id);
  slots = signal<TimeSlot[]>([]);
  slotId = signal<string | null>(null);
  service = computed(() => this.services.find((s) => s.id === this.serviceId())!);

  // ฝากเลี้ยง
  roomId = signal(DEMO.rooms[0].id);
  checkIn = signal('');
  checkOut = signal('');
  nightsData = signal<RoomNight[] | null>(null);
  room = computed(() => this.rooms.find((r) => r.id === this.roomId())!);
  nights = computed(() => {
    if (!this.checkIn() || !this.checkOut()) return 0;
    const n = Math.round((Date.parse(this.checkOut()) - Date.parse(this.checkIn())) / 86400000);
    return n > 0 ? n : 0;
  });
  // ห้องต้องมีข้อมูลครบทุกคืน และทุกคืนต้องเหลือ > 0
  roomOk = computed(() => {
    const d = this.nightsData();
    return !!d && this.nights() > 0 && d.length === this.nights() && d.every((x) => x.available > 0);
  });

  total = computed(() => (this.mode() === 'grooming' ? this.service().price : this.room().pricePerNight * this.nights()));
  canSubmit = computed(() => !!this.petId() && (this.mode() === 'grooming' ? !!this.slotId() : this.roomOk()));

  constructor() { this.loadSlots(); this.loadPets(); }

  setMode(m: Mode) { this.mode.set(m); this.message.set(null); }

  pickService(id: string) { this.serviceId.set(id); this.slotId.set(null); this.loadSlots(); }
  pickRoom(id: string) { this.roomId.set(id); this.checkRoom(); }
  setCheckIn(v: string) { this.checkIn.set(v); this.checkRoom(); }
  setCheckOut(v: string) { this.checkOut.set(v); this.checkRoom(); }

  loadPets() {
    this.petApi.list().subscribe({
      next: (p) => { this.pets.set(p); if (p.length > 0 && !this.petId()) this.petId.set(p[0].id); },
      error: () => this.message.set({ type: 'err', text: 'โหลดรายชื่อสัตว์เลี้ยงไม่สำเร็จ' }),
    });
  }

  loadSlots() {
    this.api.slots(DEMO.shopId, this.serviceId()).subscribe({
      next: (s) => this.slots.set(s),
      error: () => this.message.set({ type: 'err', text: 'โหลดช่วงเวลาไม่สำเร็จ ตรวจว่า Backend เปิดอยู่' }),
    });
  }

  checkRoom() {
    this.nightsData.set(null);
    if (this.nights() === 0) return;
    this.api.roomAvailability(this.roomId(), this.checkIn(), this.checkOut()).subscribe({
      next: (d) => this.nightsData.set(d),
      error: () => this.message.set({ type: 'err', text: 'ตรวจห้องว่างไม่สำเร็จ ตรวจว่า Backend เปิดอยู่' }),
    });
  }

  submit() {
    if (this.loading()) return;
    if (!this.canSubmit()) {
      const text = this.mode() === 'grooming' ? 'กรุณาเลือกช่วงเวลาที่ต้องการจอง'
        : !this.checkIn() || !this.checkOut() ? 'กรุณาเลือกวันเข้าและวันออกให้ครบ'
        : this.nights() === 0 ? 'วันออกต้องอยู่หลังวันเข้า'
        : 'กรุณาเลือกช่วงวันที่มีห้องว่างครบทุกคืน';
      this.message.set({ type: 'err', text });
      return;
    }
    this.loading.set(true);
    this.message.set(null);
    const req$ = this.mode() === 'grooming' ? this.bookGrooming() : this.bookBoarding();
    req$?.subscribe({
      next: () => {
        this.loading.set(false);
        this.message.set({ type: 'ok', text: 'ส่งคำขอจองแล้ว รอร้านยืนยัน' });
        this.slotId.set(null);
        this.loadSlots();
        this.checkRoom();
      },
      error: (e: HttpErrorResponse) => {
        this.loading.set(false);
        this.message.set({ type: 'err', text: e.status === 409 ? 'ช่วงเวลา/ห้องนี้เต็มแล้ว กรุณาเลือกใหม่' : 'จองไม่สำเร็จ ลองใหม่อีกครั้ง' });
        this.loadSlots();
        this.checkRoom();
      },
    });
  }

  private bookGrooming() {
    const slot = this.slots().find((s) => s.id === this.slotId());
    if (!slot) { this.loading.set(false); return null; }
    return this.api.create({
      userId: DEMO.userId, shopId: DEMO.shopId, note: this.note(),
      items: [{
        petId: this.petId(), bookingType: 'grooming', serviceId: this.serviceId(),
        timeSlotId: slot.id, startAt: slot.startAt, endAt: slot.endAt, unitPrice: this.service().price,
      }],
    });
  }

  private bookBoarding() {
    return this.api.createBoarding({
      userId: DEMO.userId, shopId: DEMO.shopId, note: this.note(), petId: this.petId(),
      roomTypeId: this.roomId(), checkIn: this.checkIn(), checkOut: this.checkOut(),
      pricePerNight: this.room().pricePerNight,
    });
  }
}
