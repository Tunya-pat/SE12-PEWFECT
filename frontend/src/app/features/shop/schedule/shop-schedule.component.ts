import { DatePipe } from '@angular/common';
import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { defer, finalize, switchMap } from 'rxjs';
import { TrackingService } from '../../../core/api/tracking.service';
import { CurrentUserService } from '../../../core/current-user.service';
import { apiErrorMessage, BookingSummary, SERVICE_TYPE_LABEL } from '../../../models/tracking.model';

@Component({
  selector: 'app-shop-schedule',
  imports: [DatePipe, RouterLink],
  templateUrl: './shop-schedule.component.html',
  styles: [`
    .schedule-table {
      overflow-x: auto;
      border: 1px solid var(--color-border);
      border-radius: var(--radius-card);
      background: var(--color-card);
    }

    table { width: 100%; min-width: 720px; border-collapse: collapse; text-align: left; }
    th, td { padding: 14px 16px; }
    th { background: var(--color-secondary-soft); white-space: nowrap; }
    td { border-top: 1px solid var(--color-border); }
    td:last-child { white-space: nowrap; }
  `]
})
export class ShopScheduleComponent implements OnInit {
  private readonly current = inject(CurrentUserService);
  private readonly tracking = inject(TrackingService);
  private readonly destroyRef = inject(DestroyRef);

  readonly bookings = signal<BookingSummary[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly serviceLabel = SERVICE_TYPE_LABEL;
  readonly trackingPath = this.current.trackingPath;

  ngOnInit(): void {
    this.loadBookings();
  }

  loadBookings(): void {
    this.loading.set(true);
    this.error.set('');

    defer(() => this.current.ensureLoaded()).pipe(
      switchMap(() => {
        const shopId = this.current.user()?.shopId;
        if (!shopId) throw new Error('ยังไม่มีบัญชีพนักงานตัวอย่างที่ผูกกับร้าน');
        return this.tracking.bookings({ shopId });
      }),
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: bookings => this.bookings.set([...bookings].sort((a, b) => {
        const first = a.bookedFor ? Date.parse(a.bookedFor) : Infinity;
        const second = b.bookedFor ? Date.parse(b.bookedFor) : Infinity;
        return (first - second) || 0;
      })),
      error: error => this.error.set(apiErrorMessage(error, error instanceof Error
        ? error.message
        : 'โหลดตารางคิวไม่สำเร็จ'))
    });
  }
}
