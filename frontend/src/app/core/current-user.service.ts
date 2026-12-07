import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { TrackingService } from './api/tracking.service';
import { PlaceholderUser } from '../models/tracking.model';

/**
 * PLACEHOLDER — ผู้ใช้ปัจจุบันของทั้งเว็บ (ใช้ร่วมกันระหว่างหน้าติดตามสถานะและกล่องแชทมุมขวาล่าง)
 * ตอนนี้ยังไม่มีระบบ login จึงเลือกจากผู้ใช้ตัวอย่าง เมื่อมีระบบสมาชิกแล้วให้ดึงจากผู้ใช้ที่เข้าสู่ระบบแทน
 */
@Injectable({ providedIn: 'root' })
export class CurrentUserService {
  private readonly api = inject(TrackingService);
  private loading: Promise<void> | null = null;

  readonly users = signal<PlaceholderUser[]>([]);
  readonly user = signal<PlaceholderUser | null>(null);

  /** โหลดรายชื่อครั้งเดียว เรียกซ้ำได้ (คืน Promise เดิม) ค่าเริ่มต้นเป็นลูกค้าคนแรก */
  ensureLoaded(): Promise<void> {
    if (!this.loading) {
      this.loading = firstValueFrom(this.api.users()).then(users => {
        this.users.set(users);
        if (!this.user()) this.user.set(users.find(u => u.role === 'CUSTOMER') ?? users[0] ?? null);
      }).catch(err => {
        this.loading = null; // ให้ลองใหม่ได้ครั้งหน้า
        throw err;
      });
    }
    return this.loading;
  }

  setUser(user: PlaceholderUser): void { this.user.set(user); }
}
