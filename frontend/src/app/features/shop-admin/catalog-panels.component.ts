import { DecimalPipe } from '@angular/common';
import { Component, Input, OnInit, inject, signal } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { apiError } from '../../core/api/api-error';
import { ShopApiService } from '../../core/api/shop.service';
import { UiStateService } from '../../core/ui-state.service';
import { RoomType, ServiceOffering } from '../../models/shop-admin.model';

/**
 * บริการอาบน้ำ/ตัดขนของร้าน — ระบบจองคิวอ้าง id ของรายการเหล่านี้ใน BookingItem.serviceId
 * (ดึงไปแสดงในหน้าจองได้จาก GET /api/shops/{shopId}/services?activeOnly=true)
 */
@Component({
  selector: 'app-service-catalog-panel',
  standalone: true,
  imports: [FormsModule, DecimalPipe],
  styleUrl: './shop-admin.css',
  template: `
    <div class="sa-card">
      <h2>บริการอาบน้ำ / ตัดขน</h2>
      @if (error()) { <div class="sa-notice bad">{{ error() }}</div> }

      @if (!items().length) {
        <p class="sa-empty">ยังไม่มีบริการ เพิ่มได้จากฟอร์มด้านล่าง</p>
      } @else {
        <div class="sa-table-wrap">
          <table class="sa-table">
            <thead><tr><th>บริการ</th><th class="num">ราคา</th><th class="num">นาที</th><th>สถานะ</th><th></th></tr></thead>
            <tbody>
              @for (s of items(); track s.id) {
                <tr>
                  <td><strong>{{ s.name }}</strong><div class="sa-muted">{{ s.description }}</div></td>
                  <td class="num">฿{{ s.price | number: '1.0-0' }}</td>
                  <td class="num">{{ s.durationMinutes }}</td>
                  <td>@if (s.active) { <span class="sa-pill ok">เปิดจอง</span> } @else { <span class="sa-pill">ปิด</span> }</td>
                  <td>
                    @if (confirmId() === s.id) {
                      <div class="sa-row-actions">
                        <button type="button" class="button-light sa-btn-sm" (click)="confirmId.set('')">ยกเลิก</button>
                        <button type="button" class="sa-btn-danger" (click)="remove(s)">ลบ</button>
                      </div>
                    } @else {
                      <div class="sa-row-actions">
                        <button type="button" class="button-light sa-btn-sm" (click)="edit(s)">แก้ไข</button>
                        <button type="button" class="button-light sa-btn-sm" (click)="confirmId.set(s.id ?? '')">ลบ</button>
                      </div>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }

      <form class="sa-form" #f="ngForm" (ngSubmit)="save(f)" novalidate style="margin-top:16px">
        <strong>{{ editingId ? 'แก้ไขบริการ' : 'เพิ่มบริการ' }}</strong>
        <div class="sa-grid">
          <label class="sa-field">ชื่อบริการ
            <input name="svcName" [(ngModel)]="form.name" required maxlength="120" #svcName="ngModel">
            @if (svcName.invalid && (svcName.touched || f.submitted)) { <span class="sa-err">กรุณากรอกชื่อบริการ</span> }
          </label>
          <label class="sa-field">ราคา (บาท)
            <input name="svcPrice" type="number" min="0" [(ngModel)]="form.price" required>
          </label>
          <label class="sa-field">ใช้เวลา (นาที)
            <input name="svcMinutes" type="number" min="0" step="5" [(ngModel)]="form.durationMinutes">
          </label>
        </div>
        <label class="sa-field">รายละเอียด
          <input name="svcDesc" [(ngModel)]="form.description" maxlength="500">
        </label>
        <label class="sa-check"><input type="checkbox" name="svcActive" [(ngModel)]="form.active"> เปิดให้จอง</label>
        <div class="sa-actions">
          @if (editingId) { <button type="button" class="button-light sa-btn-sm" (click)="reset()">ยกเลิกการแก้ไข</button> }
          <button type="submit" class="button-primary sa-btn-sm" [disabled]="saving()">{{ editingId ? 'บันทึก' : 'เพิ่มบริการ' }}</button>
        </div>
      </form>
    </div>
  `
})
export class ServiceCatalogPanelComponent implements OnInit {
  private readonly api = inject(ShopApiService);
  private readonly ui = inject(UiStateService);

  @Input({ required: true }) shopId!: string;

  readonly items = signal<ServiceOffering[]>([]);
  readonly error = signal('');
  readonly saving = signal(false);
  readonly confirmId = signal('');
  editingId = '';
  form: ServiceOffering = this.blank();

  ngOnInit(): void { this.load(); }

  private blank(): ServiceOffering {
    return { name: '', description: '', price: 0, durationMinutes: 60, active: true };
  }

  load(): void {
    this.api.services(this.shopId).subscribe({
      next: s => this.items.set(s),
      error: e => this.error.set(apiError(e, 'โหลดบริการไม่สำเร็จ'))
    });
  }

  edit(s: ServiceOffering): void {
    this.editingId = s.id ?? '';
    this.form = { ...s };
  }

  reset(): void {
    this.editingId = '';
    this.form = this.blank();
  }

  save(f: NgForm): void {
    if (f.invalid) return;
    this.saving.set(true);
    this.error.set('');
    const wasEditing = !!this.editingId;
    const request = wasEditing
      ? this.api.updateService(this.shopId, this.editingId, this.form)
      : this.api.createService(this.shopId, this.form);
    request.subscribe({
      next: () => {
        this.saving.set(false);
        this.ui.notify(wasEditing ? 'บันทึกบริการแล้ว' : 'เพิ่มบริการแล้ว');
        this.reset();
        f.resetForm(this.form);
        this.load();
      },
      error: e => {
        this.saving.set(false);
        this.error.set(apiError(e, 'บันทึกบริการไม่สำเร็จ'));
      }
    });
  }

  remove(s: ServiceOffering): void {
    this.api.deleteService(this.shopId, s.id ?? '').subscribe({
      next: () => { this.confirmId.set(''); this.load(); },
      error: e => this.error.set(apiError(e, 'ลบบริการไม่สำเร็จ'))
    });
  }
}

/**
 * ประเภทห้องฝากเลี้ยงของร้าน — ระบบจองคิวอ้าง id ใน BookingItem.roomTypeId และ RoomNight.roomTypeId
 * (ดึงไปแสดงในหน้าจองได้จาก GET /api/shops/{shopId}/room-types?activeOnly=true)
 */
@Component({
  selector: 'app-room-type-panel',
  standalone: true,
  imports: [FormsModule, DecimalPipe],
  styleUrl: './shop-admin.css',
  template: `
    <div class="sa-card">
      <h2>ห้องฝากเลี้ยง</h2>
      @if (error()) { <div class="sa-notice bad">{{ error() }}</div> }

      @if (!items().length) {
        <p class="sa-empty">ยังไม่มีประเภทห้อง เพิ่มได้จากฟอร์มด้านล่าง</p>
      } @else {
        <div class="sa-table-wrap">
          <table class="sa-table">
            <thead><tr><th>ประเภทห้อง</th><th class="num">ต่อคืน</th><th class="num">จำนวนห้อง</th><th>สถานะ</th><th></th></tr></thead>
            <tbody>
              @for (r of items(); track r.id) {
                <tr>
                  <td><strong>{{ r.name }}</strong><div class="sa-muted">{{ r.description }}</div></td>
                  <td class="num">฿{{ r.pricePerNight | number: '1.0-0' }}</td>
                  <td class="num">{{ r.roomCount }}</td>
                  <td>@if (r.active) { <span class="sa-pill ok">เปิดจอง</span> } @else { <span class="sa-pill">ปิด</span> }</td>
                  <td>
                    @if (confirmId() === r.id) {
                      <div class="sa-row-actions">
                        <button type="button" class="button-light sa-btn-sm" (click)="confirmId.set('')">ยกเลิก</button>
                        <button type="button" class="sa-btn-danger" (click)="remove(r)">ลบ</button>
                      </div>
                    } @else {
                      <div class="sa-row-actions">
                        <button type="button" class="button-light sa-btn-sm" (click)="edit(r)">แก้ไข</button>
                        <button type="button" class="button-light sa-btn-sm" (click)="confirmId.set(r.id ?? '')">ลบ</button>
                      </div>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }

      <form class="sa-form" #f="ngForm" (ngSubmit)="save(f)" novalidate style="margin-top:16px">
        <strong>{{ editingId ? 'แก้ไขประเภทห้อง' : 'เพิ่มประเภทห้อง' }}</strong>
        <div class="sa-grid">
          <label class="sa-field">ชื่อประเภทห้อง
            <input name="roomName" [(ngModel)]="form.name" required maxlength="120" #roomName="ngModel">
            @if (roomName.invalid && (roomName.touched || f.submitted)) { <span class="sa-err">กรุณากรอกชื่อประเภทห้อง</span> }
          </label>
          <label class="sa-field">ราคาต่อคืน (บาท)
            <input name="roomPrice" type="number" min="0" [(ngModel)]="form.pricePerNight" required>
          </label>
          <label class="sa-field">จำนวนห้อง
            <input name="roomCount" type="number" min="0" step="1" [(ngModel)]="form.roomCount">
          </label>
        </div>
        <label class="sa-field">รายละเอียด
          <input name="roomDesc" [(ngModel)]="form.description" maxlength="500">
        </label>
        <label class="sa-check"><input type="checkbox" name="roomActive" [(ngModel)]="form.active"> เปิดให้จอง</label>
        <div class="sa-actions">
          @if (editingId) { <button type="button" class="button-light sa-btn-sm" (click)="reset()">ยกเลิกการแก้ไข</button> }
          <button type="submit" class="button-primary sa-btn-sm" [disabled]="saving()">{{ editingId ? 'บันทึก' : 'เพิ่มประเภทห้อง' }}</button>
        </div>
      </form>
    </div>
  `
})
export class RoomTypePanelComponent implements OnInit {
  private readonly api = inject(ShopApiService);
  private readonly ui = inject(UiStateService);

  @Input({ required: true }) shopId!: string;

  readonly items = signal<RoomType[]>([]);
  readonly error = signal('');
  readonly saving = signal(false);
  readonly confirmId = signal('');
  editingId = '';
  form: RoomType = this.blank();

  ngOnInit(): void { this.load(); }

  private blank(): RoomType {
    return { name: '', description: '', pricePerNight: 0, roomCount: 1, active: true };
  }

  load(): void {
    this.api.roomTypes(this.shopId).subscribe({
      next: r => this.items.set(r),
      error: e => this.error.set(apiError(e, 'โหลดประเภทห้องไม่สำเร็จ'))
    });
  }

  edit(r: RoomType): void {
    this.editingId = r.id ?? '';
    this.form = { ...r };
  }

  reset(): void {
    this.editingId = '';
    this.form = this.blank();
  }

  save(f: NgForm): void {
    if (f.invalid) return;
    this.saving.set(true);
    this.error.set('');
    const wasEditing = !!this.editingId;
    const request = wasEditing
      ? this.api.updateRoomType(this.shopId, this.editingId, this.form)
      : this.api.createRoomType(this.shopId, this.form);
    request.subscribe({
      next: () => {
        this.saving.set(false);
        this.ui.notify(wasEditing ? 'บันทึกประเภทห้องแล้ว' : 'เพิ่มประเภทห้องแล้ว');
        this.reset();
        f.resetForm(this.form);
        this.load();
      },
      error: e => {
        this.saving.set(false);
        this.error.set(apiError(e, 'บันทึกประเภทห้องไม่สำเร็จ'));
      }
    });
  }

  remove(r: RoomType): void {
    this.api.deleteRoomType(this.shopId, r.id ?? '').subscribe({
      next: () => { this.confirmId.set(''); this.load(); },
      error: e => this.error.set(apiError(e, 'ลบประเภทห้องไม่สำเร็จ'))
    });
  }
}
