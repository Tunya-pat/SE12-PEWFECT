import { Component, EventEmitter, HostListener, Input, OnChanges, Output, SimpleChanges, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { TrackingService } from '../../../core/api/tracking.service';
import { BookingSummary, ServiceStatus, ServiceStatusLog, StatusStep, apiErrorMessage } from '../../../models/tracking.model';

const SKIP_STEP_MESSAGE = 'ไม่สามารถข้ามขั้นตอนการบริการได้ กรุณาดำเนินการตามลำดับที่กำหนด';

/** U1 Update Service Status — แถบขั้นตอน + ปุ่มเปลี่ยนสถานะ (พนักงาน) + ประวัติสถานะ */
@Component({ selector: 'app-status-tracker', standalone: true, imports: [CommonModule], templateUrl: './status-tracker.component.html' })
export class StatusTrackerComponent implements OnChanges {
  @Input({ required: true }) booking!: BookingSummary;
  @Input() isStaff = false;
  @Output() changed = new EventEmitter<void>();
  @Output() notify = new EventEmitter<string>();

  private readonly api = inject(TrackingService);
  logs: ServiceStatusLog[] = [];
  saving = false;
  error = '';
  /** ขั้นที่รอให้พนักงานกดยืนยันในหน้าต่างถามซ้ำ */
  pending: StatusStep | null = null;

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['booking']) {
      this.error = '';
      this.api.statusLogs(this.booking.bookingId).subscribe({ next: logs => this.logs = logs, error: () => this.logs = [] });
    }
  }

  /** เวลาที่เข้าขั้นนี้ (จากประวัติสถานะ ถ้าเคยเข้าหลายครั้งใช้ครั้งล่าสุด) */
  stepTime(status: ServiceStatus): string | null {
    for (let i = this.logs.length - 1; i >= 0; i--) {
      if (this.logs[i].statusName === status) return this.logs[i].updatedAt;
    }
    return null;
  }

  /** วันนี้แสดงแค่เวลา เช่น "10:15 น." วันอื่นแสดงวันที่ด้วย เช่น "11 ธ.ค. 10:15 น." */
  stepTimeText(iso: string): string {
    const d = new Date(iso);
    const time = d.toLocaleTimeString('th-TH', { hour: '2-digit', minute: '2-digit' }) + ' น.';
    if (d.toDateString() === new Date().toDateString()) return time;
    return d.toLocaleDateString('th-TH', { day: 'numeric', month: 'short' }) + ' ' + time;
  }

  stepState(index: number): 'done' | 'current' | 'todo' {
    const current = this.booking.steps.findIndex(s => s.status === this.booking.currentStatus);
    if (current < 0) return 'todo';
    if (index < current || this.booking.currentStatus === 'COMPLETED') return 'done';
    return index === current ? 'current' : 'todo';
  }

  /** พนักงานกดขั้นใดก็ได้: ถ้าไม่ใช่ขั้นถัดไปแจ้งเตือนทันที ถ้าใช่ให้ถามยืนยันก่อน */
  requestUpdate(status: ServiceStatus): void {
    if (!this.isStaff || this.saving) return;
    this.error = '';
    if (status !== this.booking.nextStatus) {
      this.error = this.booking.currentStatus === 'COMPLETED'
        ? 'บริการนี้เสร็จสิ้นแล้ว ไม่สามารถเปลี่ยนสถานะได้'
        : SKIP_STEP_MESSAGE;
      return;
    }
    this.pending = this.booking.steps.find(s => s.status === status) ?? { status, label: status };
  }

  cancelPending(): void { this.pending = null; }

  @HostListener('document:keydown.escape')
  onEscape(): void { if (!this.saving) this.pending = null; }

  confirmPending(): void {
    if (this.pending) this.update(this.pending.status);
  }

  /** ส่งไป Backend (Backend ตรวจซ้ำอีกชั้นว่าไม่ได้ข้ามขั้น) */
  private update(status: ServiceStatus): void {
    if (!this.isStaff || this.saving) return;
    this.saving = true;
    this.error = '';
    this.api.updateStatus(this.booking.bookingId, status).subscribe({
      next: log => {
        this.saving = false;
        this.pending = null;
        this.notify.emit(`อัปเดตสถานะ "${log.statusLabel}" แล้ว และแจ้งลูกค้าในห้องแชท`);
        this.changed.emit();
      },
      error: err => { this.saving = false; this.pending = null; this.error = apiErrorMessage(err); }
    });
  }
}
