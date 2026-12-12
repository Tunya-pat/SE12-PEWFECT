import { Component, DestroyRef, Input, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { TrackingService } from '../../core/api/tracking.service';
import { ChatLiveService } from '../../core/api/chat-live.service';
import { UiStateService } from '../../core/ui-state.service';
import { CurrentUserService } from '../../core/current-user.service';
import { BookingSummary, PlaceholderUser, SERVICE_TYPE_LABEL, apiErrorMessage } from '../../models/tracking.model';
import { StatusTrackerComponent } from './status-tracker/status-tracker.component';
import { DiaryTimelineComponent } from './diary-timeline/diary-timeline.component';
import { PetEvaluationComponent } from './pet-evaluation/pet-evaluation.component';
import { ReviewPanelComponent } from './review-panel/review-panel.component';

/** แท็บของหน้าพนักงาน: รอดำเนินการ (ยังไม่อัปเดต/เช็คอินแล้วรอคิว) / กำลังดำเนินการ / เสร็จสิ้น */
export type TrackingTab = 'pending' | 'active' | 'done';

/** สำรองไว้เผื่อการเชื่อมต่อเรียลไทม์หลุด (ปกติสถานะ/ไดอารี่อัปเดตทันทีผ่าน ChatLiveService) */
const FALLBACK_REFRESH_MS = 30_000;
/** ใบจองที่ร้านไม่ต้องดูแลแล้ว ไม่ต้องแสดงในคิวของพนักงาน */
const HIDDEN_FOR_STAFF = ['CANCELLED', 'REJECTED'];

@Component({
  selector: 'app-tracking',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, StatusTrackerComponent, DiaryTimelineComponent, PetEvaluationComponent, ReviewPanelComponent],
  templateUrl: './tracking.component.html',
  styles: [`
    .tracking-context {
      background: var(--color-secondary-soft);
      border-radius: var(--radius-button);
      color: var(--color-text);
      display: inline-block;
      font-weight: 600;
      margin: 0 0 22px;
      padding: 6px 12px;
    }
  `]
})
export class TrackingComponent implements OnInit {
  private readonly api = inject(TrackingService);
  private readonly live = inject(ChatLiveService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  readonly ui = inject(UiStateService);
  private readonly current = inject(CurrentUserService);
  readonly serviceLabel = SERVICE_TYPE_LABEL;

  readonly trackingPath = this.current.trackingPath;
  get user(): PlaceholderUser | null { return this.current.user(); }
  bookings: BookingSummary[] = [];
  selected: BookingSummary | null = null;
  loading = true;
  error = '';
  /** มี bookingId ใน URL แต่ไม่อยู่ในรายการของบัญชีตัวอย่างของหน้านี้ */
  notFoundId = '';
  private routeBookingId = '';

  readonly isStaff = this.current.role === 'STAFF';

  // ---- หน้าพนักงาน: แท็บ + ค้นหา ----
  readonly tabs: { key: TrackingTab; label: string }[] = [
    { key: 'pending', label: 'รอดำเนินการ' },
    { key: 'active', label: 'กำลังดำเนินการ' },
    { key: 'done', label: 'เสร็จสิ้น' }
  ];
  tab: TrackingTab = (sessionStorage.getItem('pewfect.tracking.tab') as TrackingTab | null) ?? 'pending';
  query = '';

  /** รับ :bookingId จาก URL อัตโนมัติ (withComponentInputBinding ใน main.ts) */
  @Input() set bookingId(value: string | undefined) {
    this.routeBookingId = value ?? '';
    if (!this.loading) this.applySelection(true);
  }

  ngOnInit(): void {
    this.current.ensureLoaded().then(
      () => {
        if (this.destroyRef.destroyed) return;
        this.loadBookings();
        this.startLiveUpdates();
      },
      err => { this.loading = false; this.error = apiErrorMessage(err, 'เชื่อมต่อ Backend ไม่สำเร็จ — ตรวจว่าเปิด Spring Boot ที่พอร์ต 8080 แล้ว'); }
    );
  }

  /**
   * ดึงรายการจองพร้อมสถานะล่าสุด
   * silent = อัปเดตเบื้องหลัง (เรียลไทม์/สำรอง) ไม่แสดง "กำลังโหลด" และไม่ทำให้หน้ากระพริบ
   */
  loadBookings(silent = false): void {
    const user = this.user;
    if (!user) {
      this.loading = false;
      this.error = this.isStaff ? 'ยังไม่มีบัญชีพนักงานตัวอย่างที่ผูกกับร้าน' : 'ยังไม่มีบัญชีลูกค้าตัวอย่าง';
      return;
    }
    const filter = this.isStaff ? { shopId: user.shopId ?? undefined } : { customerId: user.id };
    if (!silent) this.loading = true;
    this.api.bookings(filter).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: list => {
        this.bookings = this.isStaff ? list.filter(b => !HIDDEN_FOR_STAFF.includes(b.bookingStatus ?? '')) : list;
        this.loading = false;
        this.error = '';
        this.applySelection(!silent);
      },
      error: err => {
        if (silent) return; // อัปเดตเบื้องหลังพลาด ไม่ต้องล้างหน้าที่แสดงอยู่
        this.loading = false;
        this.error = apiErrorMessage(err);
      }
    });
  }

  /** ร้านอัปเดตสถานะ/โพสต์ไดอารี่ → Backend ส่ง bookingId มาทาง SSE → ดึงข้อมูลใหม่ทันที */
  private startLiveUpdates(): void {
    const user = this.user;
    if (!user) return;
    this.live.connect(user.id);
    this.live.bookingEvents.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(bookingId => {
      if (bookingId === '*' || this.bookings.some(b => b.bookingId === bookingId)) this.loadBookings(true);
    });
    const timer = setInterval(() => {
      if (document.visibilityState === 'visible' && !this.loading) this.loadBookings(true);
    }, FALLBACK_REFRESH_MS);
    this.destroyRef.onDestroy(() => clearInterval(timer));
  }

  /**
   * เลือกรายการตาม URL ถ้าไม่มีใน URL ให้กลับไปที่รายการที่เลือกดูล่าสุด (จำไว้ในเบราว์เซอร์)
   * ถ้าไม่เคยเลือกเลยจะไม่เลือกให้เอง
   */
  private applySelection(fromNavigation = false): void {
    const list = this.bookings;
    this.notFoundId = '';
    if (this.routeBookingId) {
      this.selected = list.find(b => b.bookingId === this.routeBookingId) ?? null;
      if (this.selected) {
        this.rememberSelection(this.selected.bookingId);
        // เปิดจากลิงก์/รายการที่จำไว้: สลับไปแท็บของรายการนั้นให้เห็นในรายการทางซ้าย
        if (fromNavigation && this.isStaff) this.tab = this.tabOf(this.selected);
      } else {
        this.notFoundId = this.routeBookingId;
        if (this.lastSelection() === this.routeBookingId) this.rememberSelection(null);
      }
      return;
    }
    const remembered = this.lastSelection();
    if (remembered && list.some(b => b.bookingId === remembered)) {
      this.router.navigate([this.trackingPath, 'bookings', remembered], { replaceUrl: true });
      return;
    }
    if (remembered) this.rememberSelection(null); // รายการที่จำไว้ไม่มีแล้ว
    this.selected = null;
  }

  private get storageKey(): string {
    return `pewfect.tracking.last.${this.current.role}.${this.user?.id ?? ''}`;
  }

  private lastSelection(): string | null {
    try { return localStorage.getItem(this.storageKey); } catch { return null; }
  }

  private rememberSelection(bookingId: string | null): void {
    try {
      if (bookingId) localStorage.setItem(this.storageKey, bookingId);
      else localStorage.removeItem(this.storageKey);
    } catch { /* เบราว์เซอร์ปิด storage ไว้: ไม่ต้องจำ */ }
  }

  tabOf(b: BookingSummary): TrackingTab {
    if (!b.currentStatus || b.currentStatus === 'WAITING') return 'pending';
    return b.currentStatus === 'COMPLETED' ? 'done' : 'active';
  }

  setTab(tab: TrackingTab): void {
    this.tab = tab;
    sessionStorage.setItem('pewfect.tracking.tab', tab);
  }

  /** ค้นหาจากชื่อสัตว์ ชนิดสัตว์ ชื่อเจ้าของ รหัสการจอง ชื่อบริการ หรือสถานะ */
  private matches(b: BookingSummary): boolean {
    const q = this.query.trim().toLowerCase();
    if (!q) return true;
    return [b.petName, b.petSpecies, b.customerName, b.bookingId, b.serviceLabel, b.currentStatusLabel]
      .some(v => !!v && v.toLowerCase().includes(q));
  }

  /** รายการที่แสดงทางซ้าย: ลูกค้าเห็นทั้งหมด พนักงานเห็นตามแท็บและคำค้น */
  get visibleBookings(): BookingSummary[] {
    if (!this.isStaff) return this.bookings;
    return this.bookings.filter(b => this.tabOf(b) === this.tab && this.matches(b));
  }

  count(tab: TrackingTab): number {
    return this.bookings.filter(b => this.tabOf(b) === tab && this.matches(b)).length;
  }

  /** เปิดห้องแชทของการจองนี้ในกล่องแชทมุมขวาล่าง (แทนกล่องแชทใหญ่ที่เคยอยู่ในหน้านี้) */
  openChat(b: BookingSummary): void {
    this.live.openRoomRequests.next(b.bookingId);
  }

  trackById(_: number, b: BookingSummary): string { return b.bookingId; }

  statusTone(b: BookingSummary): string {
    if (!b.currentStatus) return 'idle';
    return b.currentStatus === 'COMPLETED' ? 'done' : 'active';
  }
}
