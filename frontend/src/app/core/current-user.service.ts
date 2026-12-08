import { Injectable, InjectionToken, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { TrackingService } from './api/tracking.service';
import { DEMO } from './api/booking.service';
import { PlaceholderUser } from '../models/tracking.model';

export const TRACKING_ROLE = new InjectionToken<'CUSTOMER' | 'STAFF'>('Tracking demo role', {
  factory: () => 'CUSTOMER'
});

/**
 * PLACEHOLDER — ผู้ใช้ปัจจุบันของทั้งเว็บ (ใช้ร่วมกันระหว่างหน้าติดตามสถานะและกล่องแชทมุมขวาล่าง)
 * ตอนนี้ยังไม่มีระบบ login จึงเลือกจากผู้ใช้ตัวอย่าง เมื่อมีระบบสมาชิกแล้วให้ดึงจากผู้ใช้ที่เข้าสู่ระบบแทน
 */
@Injectable({ providedIn: 'root' })
export class CurrentUserService {
  private readonly api = inject(TrackingService);
  private loading: Promise<void> | null = null;

  readonly role = inject(TRACKING_ROLE);
  readonly trackingPath = this.role === 'STAFF' ? '/shop/tracking' : '/tracking';
  private readonly selectedUser = signal<PlaceholderUser | null>(null);
  readonly user = this.selectedUser.asReadonly();

  /** โหลดรายชื่อครั้งเดียว เรียกซ้ำได้ (คืน Promise เดิม) ค่าเริ่มต้นเป็นลูกค้าคนแรก */
  ensureLoaded(): Promise<void> {
    if (!this.loading) {
      this.loading = firstValueFrom(this.api.users()).then(users => {
        const user = this.role === 'STAFF'
          ? users.find(u => u.role === 'STAFF' && u.shopId)
          : users.find(u => u.role === 'CUSTOMER' && u.id === DEMO.userId)
            ?? users.find(u => u.role === 'CUSTOMER');
        this.selectedUser.set(user ?? null);
      }).catch(err => {
        this.loading = null; // ให้ลองใหม่ได้ครั้งหน้า
        throw err;
      });
    }
    return this.loading;
  }
}
