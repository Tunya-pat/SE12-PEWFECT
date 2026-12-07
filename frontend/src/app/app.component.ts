import { Component, HostListener, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { SiteHeaderComponent } from './shared/site-header/site-header.component';
import { SiteFooterComponent } from './shared/site-footer/site-footer.component';
import { AuthDialogComponent } from './shared/auth-dialog/auth-dialog.component';
import { HomeComponent } from './features/home/home.component';
import { ServicesComponent } from './features/services/services.component';
import { HelpComponent } from './features/help/help.component';
import { MyBookingsComponent } from './features/customer/my-bookings/my-bookings.component';
import { AdminConsoleComponent } from './features/console/admin-console.component';
import { Dialog, Page, Service, SERVICES } from './models/site.model';
import { MockRole, MockUserService } from './mock/mock-user';

const PAGES: Page[] = ['home', 'services', 'help', 'bookings', 'admin', 'owner', 'shop'];

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, HomeComponent, MyBookingsComponent, AdminConsoleComponent, ServicesComponent, HelpComponent, SiteHeaderComponent, SiteFooterComponent, AuthDialogComponent],
  templateUrl: './app.component.html'
})
export class AppComponent implements OnInit {
  page: Page = 'home';
  dialog: Dialog = null;
  selectedService: Service | null = null;
  toast = '';
  /** เพิ่มค่าทุกครั้งที่ navigate เพื่อให้หน้า "รายการจองของฉัน" กลับไปที่รายการจองเสมอ */
  bookingsReset = 0;

  readonly services = SERVICES;
  private readonly mockUser = inject(MockUserService);

  /** หน้าฝั่งผู้ดูแลระบบ / เจ้าของแพลตฟอร์ม */
  get isConsole(): boolean {
    return this.page === 'admin' || this.page === 'owner' || this.page === 'shop';
  }

  /** เปิดหน้าตาม # ใน URL เช่น http://localhost:4200/#admin */
  ngOnInit(): void {
    this.readHash();
  }

  @HostListener('window:hashchange')
  readHash(): void {
    const page = location.hash.slice(1) as Page;
    if (PAGES.includes(page) && page !== this.page) this.navigate(page);
  }

  navigate(page: Page): void {
    this.page = page;
    // ⚠️ MOCK login: เลือกผู้ใช้ตามหน้าที่เปิด
    this.mockUser.use((page === 'admin' || page === 'owner' || page === 'shop' ? page : 'customer') as MockRole);
    if (location.hash.slice(1) !== page) history.replaceState(null, '', page === 'home' ? location.pathname : `#${page}`);
    this.bookingsReset++;
    this.selectedService = null;
    this.toast = '';
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  showService(service: Service): void {
    this.selectedService = service;
    this.page = 'services';
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  open(dialog: Exclude<Dialog, null>): void {
    this.dialog = dialog;
    this.toast = '';
  }
}
