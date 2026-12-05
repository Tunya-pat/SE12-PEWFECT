import { Component, Input, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { TrackingService } from '../../core/api/tracking.service';
import { UiStateService } from '../../core/ui-state.service';
import { BookingSummary, PlaceholderUser, SERVICE_TYPE_LABEL, apiErrorMessage } from '../../models/tracking.model';
import { StatusTrackerComponent } from './status-tracker/status-tracker.component';
import { DiaryTimelineComponent } from './diary-timeline/diary-timeline.component';
import { ChatBoxComponent } from './chat-box/chat-box.component';

/**
 * หน้าติดตามสถานะฝากเลี้ยง + ไดอารี่ + แชท (ลูกค้าและพนักงานใช้หน้าเดียวกัน ต่างกันที่สิทธิ์)
 * URL: /tracking (เลือกรายการแรกให้อัตโนมัติ) และ /tracking/bookings/:bookingId (เปิดรายการจองนั้นตรง ๆ)
 */
@Component({
  selector: 'app-tracking',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, StatusTrackerComponent, DiaryTimelineComponent, ChatBoxComponent],
  templateUrl: './tracking.component.html'
})
export class TrackingComponent implements OnInit {
  private readonly api = inject(TrackingService);
  private readonly router = inject(Router);
  readonly ui = inject(UiStateService);
  readonly serviceLabel = SERVICE_TYPE_LABEL;

  users: PlaceholderUser[] = [];
  user: PlaceholderUser | null = null;
  bookings: BookingSummary[] = [];
  selected: BookingSummary | null = null;
  loading = true;
  error = '';
  /** มี bookingId ใน URL แต่ไม่อยู่ในรายการของผู้ใช้ที่เลือก */
  notFoundId = '';
  private routeBookingId = '';

  /** รับ :bookingId จาก URL อัตโนมัติ (withComponentInputBinding ใน main.ts) */
  @Input() set bookingId(value: string | undefined) {
    this.routeBookingId = value ?? '';
    if (!this.loading) this.applySelection();
  }

  get isStaff(): boolean { return this.user?.role === 'STAFF'; }

  ngOnInit(): void {
    this.api.users().subscribe({
      next: users => {
        this.users = users;
        this.user = users.find(u => u.role === 'CUSTOMER') ?? users[0] ?? null;
        this.loadBookings();
      },
      error: err => { this.loading = false; this.error = apiErrorMessage(err, 'เชื่อมต่อ Backend ไม่สำเร็จ — ตรวจว่าเปิด Spring Boot ที่พอร์ต 8080 แล้ว'); }
    });
  }

  changeUser(user: PlaceholderUser): void {
    this.user = user;
    this.selected = null;
    // เปลี่ยนมุมมองแล้วกลับไป /tracking เพราะรายการจองเดิมอาจไม่ใช่ของผู้ใช้คนนี้
    if (this.routeBookingId) this.router.navigate(['/tracking']);
    this.loadBookings();
  }

  /** เรียกหลังพนักงานเปลี่ยนสถานะ เพื่อดึงสถานะล่าสุดมาแสดงทั้งรายการและรายละเอียด */
  loadBookings(): void {
    if (!this.user) { this.loading = false; return; }
    const filter = this.isStaff ? { shopId: this.user.shopId ?? undefined } : { customerId: this.user.id };
    this.loading = true;
    this.api.bookings(filter).subscribe({
      next: list => {
        this.bookings = list;
        this.loading = false;
        this.error = '';
        this.applySelection();
      },
      error: err => { this.loading = false; this.error = apiErrorMessage(err); }
    });
  }

  /** เลือกรายการตาม URL ถ้ามี ไม่งั้นคงรายการเดิม หรือรายการแรก */
  private applySelection(): void {
    const list = this.bookings;
    this.notFoundId = '';
    if (this.routeBookingId) {
      this.selected = list.find(b => b.bookingId === this.routeBookingId) ?? null;
      if (!this.selected) this.notFoundId = this.routeBookingId;
      return;
    }
    this.selected = list.find(b => b.bookingId === this.selected?.bookingId) ?? list[0] ?? null;
  }

  statusTone(b: BookingSummary): string {
    if (!b.currentStatus) return 'idle';
    return b.currentStatus === 'COMPLETED' ? 'done' : 'active';
  }
}
