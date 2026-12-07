import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive } from '@angular/router';
import { filter, map } from 'rxjs';
import { UiStateService } from '../../core/ui-state.service';

/** ตัวเลือกหน้าสำหรับทดสอบ (แถบ "✥ หน้า:" ใต้เมนู) */
export const TEST_PAGES = [
  { path: '/', label: '1. หน้าแรก (Landing Page)' },
  { path: '/services', label: '2. บริการทั้งหมด' },
  { path: '/booking', label: 'จองบริการ' },
  { path: '/my-bookings', label: 'การจองของฉัน' },
  { path: '/my-payments', label: 'การชำระเงินของฉัน' },
  { path: '/tracking', label: 'ติดตามสถานะ & ไดอารี่' },
  { path: '/help', label: '3. ศูนย์ช่วยเหลือ' },
  // ----- S5 การชำระเงิน: หน้าของผู้ดูแลระบบ / เจ้าของแพลตฟอร์ม / ร้านค้า -----
  { path: '/admin', label: 'ผู้ดูแลระบบ (Admin)' },
  { path: '/owner', label: 'เจ้าของแพลตฟอร์ม (Owner)' },
  { path: '/shop', label: 'ร้านค้า (Shop)' }
];

@Component({ selector: 'app-site-header', standalone: true, imports: [RouterLink, RouterLinkActive], templateUrl: './site-header.component.html' })
export class SiteHeaderComponent {
  readonly ui = inject(UiStateService);
  private readonly router = inject(Router);
  readonly testPages = TEST_PAGES;
  /** path ปัจจุบัน (ตัด query/#) ใช้เลือกค่าใน dropdown ให้ตรงกับหน้าที่เปิดอยู่ */
  readonly currentPath = toSignal(this.router.events.pipe(
    filter(e => e instanceof NavigationEnd),
    map(() => this.basePath())
  ), { initialValue: this.basePath() });

  private basePath(): string {
    const path = this.router.url.split(/[?#]/)[0];
    return TEST_PAGES.find(p => p.path !== '/' && path.startsWith(p.path))?.path ?? (path === '/' ? '/' : '');
  }

  goTo(path: string): void {
    this.router.navigateByUrl(path);
  }
}
