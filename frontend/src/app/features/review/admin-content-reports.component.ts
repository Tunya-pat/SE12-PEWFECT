import { Component, EventEmitter, Input, OnChanges, Output, inject } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ReviewService } from '../../core/api/review.service';
import { AdminReport, EVALUATION_CRITERIA, ReportTarget } from '../../models/review.model';
import { apiErrorMessage } from '../../models/tracking.model';

type Decision = 'KEPT' | 'HIDDEN' | 'REMOVED';
type Filter = 'PENDING' | 'HIDDEN' | 'DONE' | 'ALL';

/**
 * หน้าผู้ดูแลระบบ: รีวิวที่ถูกรายงาน (type=REVIEW) / ผลประเมินสัตว์เลี้ยงที่ถูกรายงาน (type=EVALUATION)
 * ใช้ข้อมูลจริงจากตาราง content_reports และหน้าตาเดียวกับหน้าแอดมินอื่น (admin-pages.component.css)
 */
@Component({
  selector: 'app-admin-content-reports',
  standalone: true,
  imports: [DatePipe, FormsModule],
  styleUrl: '../admin-pages/admin-pages.component.css',
  template: `
    <div class="page-stack">
      <!-- ตัวกรองสถานะแบบปุ่มแคปซูล (ใช้สีธีม Pumpkin & Oat) -->
      <div class="moderation-filter" role="group" aria-label="กรองสถานะ">
        @for (f of filters; track f.value) {
          <button type="button" class="filter-chip" [class.active]="filter === f.value" [attr.aria-pressed]="filter === f.value" (click)="filter = f.value">
            {{ f.label }} <span class="filter-count">{{ countOf(f.value) }}</span>
          </button>
        }
      </div>
      @if (error) { <section class="card"><p>{{ error }}</p></section> }
      @if (loading) { <section class="card"><p>กำลังโหลด...</p></section> }
      @for (item of visible; track item.id) {
        <section class="card review-card">
          <div class="card-heading">
            <div>
              <small class="accent">#{{ item.targetId.slice(-6).toUpperCase() }} • {{ scoreText(item) }}</small>
              <h2>{{ item.shopName }}@if (item.petName) { · น้อง{{ item.petName }} }</h2>
              <p>{{ type === 'REVIEW' ? 'ผู้รีวิว' : 'ผู้ประเมิน' }}: {{ item.authorName }} • #{{ item.bookingId }} • รายงานเมื่อ {{ item.createdAt | date: 'dd/MM/yyyy HH:mm' }}</p>
            </div>
            <span class="status" [class.warn]="item.status === 'PENDING'" [class.bad]="item.status === 'REMOVED' || item.status === 'HIDDEN'">{{ item.statusLabel }}</span>
          </div>
          <div class="info-box report-box">
            {{ type === 'REVIEW' ? 'ร้านค้ารายงาน' : 'เจ้าของสัตว์เลี้ยงรายงาน' }} ({{ item.reporterName }}): {{ item.reason }}@if (item.detail) { — {{ item.detail }} }
          </div>
          @if (type === 'EVALUATION') {
            <div class="info-box">
              @for (c of criteria; track c.key) { <small>{{ c.label }}: {{ item[c.key] ?? '-' }} / 5</small> }
            </div>
          }
          <!-- ข้อความที่ถูกรายงาน: ข้อความรีวิวของลูกค้า / บันทึกถึงเจ้าของที่พนักงานเขียนตอนประเมิน (ช่องไม่บังคับ) -->
          <blockquote class="info-box">
            <small>{{ type === 'REVIEW' ? 'ข้อความรีวิว' : 'บันทึกจากพนักงานถึงเจ้าของ' }}</small>
            @if (item.content) { "{{ item.content }}" } @else { <em>{{ type === 'REVIEW' ? 'ลูกค้าให้แค่ดาว ไม่ได้เขียนข้อความ' : 'พนักงานให้แค่คะแนน ไม่ได้เขียนบันทึก' }}</em> }
          </blockquote>

          @if (item.status === 'PENDING') {
            <label class="moderation-note-label">หมายเหตุถึงผู้เกี่ยวข้อง (ไม่บังคับ)
              <input [(ngModel)]="notes[item.id]" [name]="'note-' + item.id" maxlength="500" placeholder="เช่น ข้อความมีคำหยาบ ขัดนโยบายชุมชน">
            </label>
            <div class="button-row">
              <button class="subtle" [disabled]="busy === item.id" (click)="decide(item, 'KEPT')">{{ keepLabel }} (ยกคำร้อง)</button>
              <button class="subtle info-button" [disabled]="busy === item.id" (click)="decide(item, 'HIDDEN')">ซ่อน{{ noun }}ชั่วคราว</button>
              <button class="danger-button" [disabled]="busy === item.id" (click)="decide(item, 'REMOVED')">ลบ{{ noun }}</button>
            </div>
          } @else {
            <p>พิจารณาโดย {{ item.decidedByName || '-' }} · {{ item.decidedAt | date: 'dd/MM/yyyy HH:mm' }}@if (item.decisionNote) { · หมายเหตุ: {{ item.decisionNote }} }</p>
            @if (item.status === 'HIDDEN') {
              <!-- ซ่อนชั่วคราว → ยกเลิกการซ่อนได้ (ลบแล้วคืนไม่ได้) -->
              <label class="moderation-note-label">เหตุผลที่คืนการแสดงผล (ไม่บังคับ)
                <input [(ngModel)]="notes[item.id]" [name]="'restore-' + item.id" maxlength="500" placeholder="เช่น ลูกค้าแก้ไขแล้ว / ตรวจสอบเพิ่มเติมแล้วไม่ผิดนโยบาย">
              </label>
              <div class="button-row">
                <button class="action" [disabled]="busy === item.id" (click)="restore(item)">↺ คืนการแสดงผล{{ noun }}</button>
              </div>
            }
          }
        </section>
      } @empty {
        @if (!loading && !error) { <section class="card"><p>ไม่มี{{ noun }}ที่ถูกรายงานในสถานะนี้</p></section> }
      }
    </div>
  `
})
export class AdminContentReportsComponent implements OnChanges {
  @Input({ required: true }) type!: ReportTarget;
  @Output() notify = new EventEmitter<string>();
  /** จำนวนที่รอตรวจสอบ (ใช้แสดงป้ายบนหัวข้อหน้า) */
  @Output() pendingChange = new EventEmitter<number>();

  private readonly api = inject(ReviewService);
  readonly criteria = EVALUATION_CRITERIA;
  reports: AdminReport[] = [];
  filter: Filter = 'PENDING';
  readonly filters: { value: Filter; label: string }[] = [
    { value: 'PENDING', label: 'รอตรวจสอบ' },
    { value: 'HIDDEN', label: 'ซ่อนชั่วคราวอยู่' },
    { value: 'DONE', label: 'พิจารณาแล้ว' },
    { value: 'ALL', label: 'ทั้งหมด' }
  ];
  notes: Record<string, string> = {};
  loading = false;
  busy = '';
  error = '';

  get noun(): string { return this.type === 'REVIEW' ? 'รีวิว' : 'ผลประเมิน'; }
  get keepLabel(): string { return this.type === 'REVIEW' ? 'คงรีวิวไว้' : 'คงผลประเมินไว้'; }

  get visible(): AdminReport[] {
    if (this.filter === 'ALL') return this.reports;
    if (this.filter === 'HIDDEN') return this.reports.filter(r => r.status === 'HIDDEN');
    return this.reports.filter(r => this.filter === 'PENDING' ? r.status === 'PENDING' : r.status !== 'PENDING');
  }

  ngOnChanges(): void { this.load(); }

  load(): void {
    this.loading = true;
    this.error = '';
    this.api.adminReports(this.type).subscribe({
      next: list => { this.reports = list; this.loading = false; this.emitPending(); },
      error: err => { this.loading = false; this.error = apiErrorMessage(err, 'โหลดรายการไม่สำเร็จ — ต้องเข้าสู่ระบบด้วยบัญชีผู้ดูแลระบบ'); }
    });
  }

  scoreText(item: AdminReport): string {
    if (item.rating !== null) return `${item.rating} / 5 ดาว`;
    const scores = [item.behaviorScore, item.friendlinessScore, item.healthScore].filter((s): s is number => s !== null);
    return scores.length ? `เฉลี่ย ${(scores.reduce((a, b) => a + b, 0) / scores.length).toFixed(1)} / 5` : '-';
  }

  decide(item: AdminReport, decision: Decision): void {
    if (this.busy) return;
    this.busy = item.id;
    this.api.decide(item.id, decision, this.notes[item.id] ?? '').subscribe({
      next: updated => {
        this.busy = '';
        this.reports = this.reports.map(r => r.id === updated.id ? updated : r);
        this.emitPending();
        this.notify.emit(`บันทึกผล "${updated.statusLabel}" แล้ว และแจ้งผู้เกี่ยวข้องเรียบร้อย`);
      },
      error: err => { this.busy = ''; this.notify.emit(apiErrorMessage(err)); this.load(); }
    });
  }

  countOf(f: Filter): number {
    if (f === 'ALL') return this.reports.length;
    if (f === 'DONE') return this.reports.filter(r => r.status !== 'PENDING').length;
    return this.reports.filter(r => r.status === f).length;
  }

  restore(item: AdminReport): void {
    if (this.busy) return;
    this.busy = item.id;
    this.api.restore(item.id, this.notes[item.id] ?? '').subscribe({
      next: updated => {
        this.busy = '';
        this.reports = this.reports.map(r => r.id === updated.id ? updated : r);
        this.notes[item.id] = '';
        this.notify.emit(`คืนการแสดงผล${this.noun}แล้ว และแจ้งเจ้าของ${this.noun}เรียบร้อย`);
      },
      error: err => { this.busy = ''; this.notify.emit(apiErrorMessage(err)); this.load(); }
    });
  }

  private emitPending(): void {
    this.pendingChange.emit(this.reports.filter(r => r.status === 'PENDING').length);
  }
}
