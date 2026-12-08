import { Injectable, signal } from '@angular/core';
import { Dialog } from '../models/site.model';

/**
 * สถานะ UI ที่ใช้ร่วมกันทุกหน้า (ข้อความแจ้งเตือนและหน้าต่างเข้าสู่ระบบ)
 * หน้าที่แสดงผ่าน <router-outlet> ส่ง @Output ขึ้นไปหา AppComponent ไม่ได้ จึงเรียกผ่าน service นี้แทน
 */
@Injectable({ providedIn: 'root' })
export class UiStateService {
  readonly toast = signal('');
  readonly dialog = signal<Dialog>(null);

  notify(message: string): void { this.toast.set(message); }

  openDialog(dialog: Exclude<Dialog, null>): void {
    this.dialog.set(dialog);
    this.toast.set('');
  }

  closeDialog(): void { this.dialog.set(null); }
}
