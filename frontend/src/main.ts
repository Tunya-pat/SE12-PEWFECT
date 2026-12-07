import { provideZoneChangeDetection } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';
import { provideHttpClient } from '@angular/common/http';
import { provideRouter, withComponentInputBinding, withInMemoryScrolling } from '@angular/router';
import { AppComponent } from './app/app.component';
import { routes } from './app/app.routes';

bootstrapApplication(AppComponent, { providers: [
  // Angular 21 ไม่ใช้ zone.js เป็นค่าเริ่มต้น บรรทัดนี้เปิดให้หน้าจออัปเดตเองหลังโหลดข้อมูลจาก API
  provideZoneChangeDetection({ eventCoalescing: true }),
  provideHttpClient(),
  // withComponentInputBinding: ค่าใน URL เช่น :slug, :bookingId ส่งเข้า @Input ของหน้าได้ตรง ๆ
  // withInMemoryScrolling: เปลี่ยนหน้าแล้วเลื่อนขึ้นบนสุด กด Back แล้วกลับตำแหน่งเดิม และเลื่อนไปที่ #id เมื่อ URL มี fragment
  provideRouter(routes, withComponentInputBinding(), withInMemoryScrolling({ scrollPositionRestoration: 'enabled', anchorScrolling: 'enabled' }))
] })
  .catch(error => console.error(error));
