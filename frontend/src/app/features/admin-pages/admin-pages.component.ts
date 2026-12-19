import { CommonModule } from '@angular/common';
import { Component, EventEmitter, Input, OnChanges, Output, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable, finalize } from 'rxjs';
import { Announcement, Audit, BookingRow, ClosureRequest, Dispute, Incident, Overview, PayoutRow, PortalApi, ReviewReport, Staff, Verification } from '../../core/api/portal-api.service';
import { apiError } from '../../core/api/api-http';
import { AdminSupportComponent } from './admin-support.component';
import { AdminUsersComponent } from './admin-users.component';
import { AdminContentReportsComponent } from '../review/admin-content-reports.component';

@Component({
  selector: 'app-admin-pages',
  imports: [CommonModule, FormsModule, AdminSupportComponent, AdminUsersComponent, AdminContentReportsComponent],
  templateUrl: './admin-pages.component.html',
  styleUrl: './admin-pages.component.css'
})
export class AdminPagesComponent implements OnChanges {
  readonly api = inject(PortalApi);
  @Input({ required: true }) tab = '';
  @Output() navigate = new EventEmitter<string>();
  @Output() notify = new EventEmitter<string>();
  overview?: Overview;
  shops: Verification[] = [];
  disputes: Dispute[] = [];
  incidents: Incident[] = [];
  reviews: ReviewReport[] = [];
  closures: ClosureRequest[] = [];
  bookings: BookingRow[] = [];
  payouts: PayoutRow[] = [];
  logs: Audit[] = [];
  announcements: Announcement[] = [];
  staff: Staff[] = [];
  settings: Record<string, string> = {};
  commissionEffectiveDate = '';
  selected = 0;
  note = '';
  decision = '';
  amount?: number;
  q = '';
  filter = '';
  error = '';
  busy = false;
  loading = false;
  showPayoutSummary = false;
  pendingTrackingReviews = 0;
  pendingEvaluations = 0;
  draft = { title: '', content: '', audience: 'all', scheduled: '' };
  employee = { name: '', email: '', phone: '', password: '', active: true, permissions: [] as string[] };
  readonly permissions = [{ key: 'tickets', label: 'Support Tickets' }, { key: 'faq', label: 'จัดการ FAQ' }];
  readonly settingFields = [
    { key: 'commissionPercent', label: 'ค่าธรรมเนียมแพลตฟอร์ม (%)' },
    { key: 'depositPercent', label: 'เงินมัดจำ (%)' },
    { key: 'cancelHours', label: 'ระยะเวลายกเลิก (ชั่วโมง)' },
    { key: 'minPayout', label: 'ยอดขั้นต่ำสำหรับโอนให้ร้าน (บาท)' },
    { key: 'shopVerificationRequired', label: 'กำหนดให้ร้านยืนยันตัวตน', flag: true },
    { key: 'maintenance', label: 'สถานะบำรุงรักษา', flag: true }
  ];

  get pendingShops() { return this.shops.filter(row => row.verification?.status === 'PENDING').length; }
  get pendingDisputes() { return this.disputes.filter(row => row.caseData.status === 'OPEN').length; }
  get urgentIncidents() { return this.incidents.filter(row => row.incident.status === 'OPEN').length; }
  get pendingReviews() {
    return this.pendingTrackingReviews + this.reviews.filter(row => row.report.status !== 'RESOLVED').length;
  }
  get filteredLogs() {
    const q = this.filter.trim().toLowerCase();
    return this.logs.filter(log => [log.action, log.targetType, log.targetId, log.actorId, log.metadata?.actorName]
      .some(value => value?.toLowerCase().includes(q)));
  }
  get paidTotal() {
    return this.bookings.flatMap(row => row.payments).filter(row => row.status === 'CONFIRMED').reduce((sum, row) => sum + Number(row.amount), 0);
  }

  ngOnChanges(): void {
    this.select(0);
    this.q = this.filter = '';
    this.showPayoutSummary = false;
    this.reload();
  }

  select(index: number): void {
    this.selected = index;
    this.note = this.decision = '';
    this.amount = undefined;
  }

  reload(): void {
    this.error = '';
    switch (this.tab) {
      case 'แดชบอร์ด (Analytics)': this.read(this.api.overview(), result => this.overview = result); break;
      case 'อนุมัติร้านค้า (Shops)': this.read(this.api.verifications(), result => this.shops = result); break;
      case 'จัดการผู้ใช้งาน (Users)': this.read(this.api.closures(), result => this.closures = result); break;
      case 'จัดการข้อพิพาท': this.read(this.api.disputes(), result => this.disputes = result); break;
      case 'รายงานเหตุการณ์สัตว์เลี้ยง': this.read(this.api.incidents(), result => this.incidents = result); break;
      case 'รีวิวที่ถูกรายงาน': this.read(this.api.reviews(), result => this.reviews = result); break;
      case 'การจองและธุรกรรม': this.search(); break;
      case 'Audit Logs':
      case 'รายละเอียดและตั้งค่าบัญชี': this.read(this.api.audit(), result => this.logs = result); break;
      case 'ประกาศส่วนกลาง': this.read(this.api.announcements(), result => this.announcements = result); break;
      case 'สิทธิ์เจ้าหน้าที่': this.read(this.api.staff(), result => this.staff = result); break;
      case 'ตั้งค่าระบบ (Platform)': this.read(this.api.settings(), result => this.settings =
        Object.fromEntries(result.map(item => [item.settingKey, item.settingValue]))); break;
    }
  }

  search(): void { this.read(this.api.transactions(this.q), result => this.bookings = result); }

  togglePayouts(): void {
    this.showPayoutSummary = !this.showPayoutSummary;
    if (this.showPayoutSummary) this.read(this.api.payouts(), result => this.payouts = result);
  }

  update(area: 'verifications' | 'disputes' | 'incidents' | 'reviews', id: string, action: string): void {
    this.write(this.api.action(area, id, action, this.note, action === 'REJECT' ? undefined : this.amount), () => {
      this.note = this.decision = '';
      this.amount = undefined;
      this.reload();
    });
  }

  decideClosure(id: string, action: 'APPROVE' | 'REJECT'): void {
    this.write(this.api.decideClosure(id, action), () => this.reload());
  }

  publish(): void {
    const { title, content, audience, scheduled } = this.draft;
    this.write(this.api.publish({ title, content, audience, scheduledAt: scheduled ? new Date(scheduled).toISOString() : undefined }), () => {
      this.draft = { title: '', content: '', audience: 'all', scheduled: '' };
      this.reload();
    });
  }

  changeGrant(grants: string[], key: string, enabled: boolean): void {
    const index = grants.indexOf(key);
    if (enabled && index === -1) grants.push(key);
    if (!enabled && index !== -1) grants.splice(index, 1);
  }

  createStaff(): void {
    this.write(this.api.createStaff(this.employee), () => {
      this.employee = { name: '', email: '', phone: '', password: '', active: true, permissions: [] };
      this.navigate.emit('สิทธิ์เจ้าหน้าที่');
    });
  }

  saveStaff(staff: Staff, active: boolean): void {
    this.write(this.api.saveStaff(staff.id, active, staff.permissions), () => this.reload());
  }

  saveSetting(key: string): void {
    this.write(this.api.saveSetting(key, this.settings[key], key === 'commissionPercent' ? this.commissionEffectiveDate : undefined), saved => this.settings[key] = saved.settingValue);
  }

  private read<T>(request: Observable<T>, receive: (value: T) => void): void {
    this.loading = true;
    this.error = '';
    request.pipe(finalize(() => this.loading = false)).subscribe({
      next: receive, error: error => this.error = apiError(error, 'โหลดข้อมูลไม่สำเร็จ')
    });
  }

  private write<T>(request: Observable<T>, receive: (value: T) => void): void {
    if (this.busy) return;
    this.busy = true;
    this.error = '';
    request.pipe(finalize(() => this.busy = false)).subscribe({
      next: value => { receive(value); this.notify.emit('บันทึกข้อมูลแล้ว'); },
      error: error => this.error = apiError(error, 'บันทึกข้อมูลไม่สำเร็จ')
    });
  }
}
