import { Component, DestroyRef, Input, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { TrackingService } from '../../core/api/tracking.service';
import { UiStateService } from '../../core/ui-state.service';
import { CurrentUserService } from '../../core/current-user.service';
import { BookingSummary, PlaceholderUser, SERVICE_TYPE_LABEL, apiErrorMessage } from '../../models/tracking.model';
import { StatusTrackerComponent } from './status-tracker/status-tracker.component';
import { DiaryTimelineComponent } from './diary-timeline/diary-timeline.component';
import { ChatBoxComponent } from './chat-box/chat-box.component';
import { PetEvaluationComponent } from './pet-evaluation/pet-evaluation.component';
import { ReviewPanelComponent } from './review-panel/review-panel.component';

@Component({
  selector: 'app-tracking',
  standalone: true,
  imports: [CommonModule, RouterLink, StatusTrackerComponent, DiaryTimelineComponent, ChatBoxComponent, PetEvaluationComponent, ReviewPanelComponent],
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

  /** รับ :bookingId จาก URL อัตโนมัติ (withComponentInputBinding ใน main.ts) */
  @Input() set bookingId(value: string | undefined) {
    this.routeBookingId = value ?? '';
    if (!this.loading) this.applySelection();
  }

  readonly isStaff = this.current.role === 'STAFF';

  ngOnInit(): void {
    this.current.ensureLoaded().then(
      () => { if (!this.destroyRef.destroyed) this.loadBookings(); },
      err => { this.loading = false; this.error = apiErrorMessage(err, 'เชื่อมต่อ Backend ไม่สำเร็จ — ตรวจว่าเปิด Spring Boot ที่พอร์ต 8080 แล้ว'); }
    );
  }

  /** เรียกหลังพนักงานเปลี่ยนสถานะ เพื่อดึงสถานะล่าสุดมาแสดงทั้งรายการและรายละเอียด */
  loadBookings(): void {
    const user = this.user;
    if (!user) {
      this.loading = false;
      this.error = this.isStaff ? 'ยังไม่มีบัญชีพนักงานตัวอย่างที่ผูกกับร้าน' : 'ยังไม่มีบัญชีลูกค้าตัวอย่าง';
      return;
    }
    const filter = this.isStaff ? { shopId: user.shopId ?? undefined } : { customerId: user.id };
    this.loading = true;
    this.api.bookings(filter).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: list => {
        this.bookings = list;
        this.loading = false;
        this.error = '';
        this.applySelection();
      },
      error: err => { this.loading = false; this.error = apiErrorMessage(err); }
    });
  }

  /** เลือกรายการตาม URL ถ้ามี ไม่งั้นคงรายการเดิม (ไม่เลือกรายการแรกให้เอง ผู้ใช้เลือกเอง) */
  private applySelection(): void {
    const list = this.bookings;
    this.notFoundId = '';
    if (this.routeBookingId) {
      this.selected = list.find(b => b.bookingId === this.routeBookingId) ?? null;
      if (!this.selected) this.notFoundId = this.routeBookingId;
      return;
    }
    this.selected = list.find(b => b.bookingId === this.selected?.bookingId) ?? null;
  }

  statusTone(b: BookingSummary): string {
    if (!b.currentStatus) return 'idle';
    return b.currentStatus === 'COMPLETED' ? 'done' : 'active';
  }
}
