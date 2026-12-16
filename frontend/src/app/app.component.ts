import { ChatDockComponent } from './shared/chat-dock/chat-dock.component';
import { StaffChatDockComponent } from './shared/chat-dock/staff-chat-dock.component';
import { finalize, Observable, timeout } from 'rxjs';
import { CommonModule, Location } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { adminGroups, adminHeadings, adminIcons, adminSubtitles } from './features/admin-pages/admin-navigation';
import { Announcement, BookingRow, Closure, Pet, PortalApi, Review, ShopTransfer, Verification } from './core/api/portal-api.service';
import { AdminSupportComponent } from './features/admin-pages/admin-support.component';
import { AdminPagesComponent } from './features/admin-pages/admin-pages.component';
import { AuthFlowComponent, AuthScreen } from './features/auth/auth-flow.component';
import { AccountApi, Preferences, Profile, ProfileInput, Role, SignupRole } from './core/api/account-api.service';
import { apiError } from './core/api/api-http';
import { HelpCenterComponent } from './features/help-center/help-center.component';
import { CustomerDashboardComponent } from './features/customer-dashboard/customer-dashboard.component';
import { CustomerDisputeComponent } from './features/customer/disputes/customer-dispute.component';
import { SiteHeaderComponent } from './shared/site-header/site-header.component';
import { ShopNavigationDestination } from './shared/shop-navigation';
import { SiteFooterComponent } from './shared/site-footer/site-footer.component';
import { ShopSidebarComponent } from './shared/shop-sidebar/shop-sidebar.component';
import { RememberMenuGroupDirective } from './shared/remember-menu-group.directive';
import { ShopDetailsComponent } from './features/shop/details/shop-details.component';
import { AdminConsoleComponent } from './features/console/admin-console.component';
import { ShopPaymentTrackingComponent } from './features/shop/payment-tracking/shop-payment-tracking.component';
import { ShopPayoutsComponent } from './features/shop/payouts/shop-payouts.component';
import { ShopPromotionsComponent } from './features/shop/promotions/shop-promotions.component';
import { AdminFinanceView, adminAccountTab, adminFinancePaths, adminPaths, defaultAdminTab, pagePaths, resolvePage, shopDashboardPath, shopRegistrationPaths, View } from './page-paths';

const authScreens: readonly View[] = ['choose', 'login', 'register', 'otp', 'googleOtp', 'googleDetails', 'reset', 'newPassword'];
const shopOnlyViews: readonly View[] = ['shopDetails', 'verify', 'shopPayments', 'shopPayouts','shopPromotions'];
const protectedViews: readonly View[] = ['myAccount', 'account', 'customerDispute', 'admin', 'staff', ...shopOnlyViews];
const googleErrors: Record<string, string> = {
  expired: 'หมดเวลาหรือเซสชัน Google ไม่ตรงกัน กรุณาเริ่มใหม่',
  cancelled: 'ยกเลิกการเชื่อมต่อ Google แล้ว',
  signup_required: 'กรุณาเลือกประเภทบัญชีแล้วกดสมัครด้วย Google',
  email_exists: 'อีเมลนี้มีบัญชี Pawfect แล้ว กรุณาเข้าสู่ระบบด้วยวิธีเดิม',
  blocked: 'บัญชีนี้ไม่สามารถเข้าสู่ระบบด้วย Google ได้',
  unverified_email: 'Google ยังยืนยันอีเมลของบัญชีนี้ไม่ได้',
  database_unavailable: 'ยืนยันกับ Google แล้ว แต่ Backend อ่านหรือบันทึกบัญชีไม่ได้ กรุณาตรวจสอบ MongoDB',
  otp_throttled: 'กรุณารอ 30 วินาทีก่อนขอรหัส OTP ใหม่',
  otp_unavailable: 'ระบบส่งรหัส OTP ไม่พร้อมใช้งาน กรุณาลองสมัครใหม่อีกครั้ง',
  google_rejected: 'Google ปฏิเสธการยืนยันบัญชี กรุณาเริ่มใหม่ หากยังพบให้ตรวจสอบ OAuth Client ใน Backend',
  google_unavailable: 'Backend ติดต่อบริการ Google ไม่สำเร็จ กรุณาลองอีกครั้ง',
  failed: 'เชื่อมต่อ Google ไม่สำเร็จ กรุณาลองอีกครั้ง'
};

/** โครงหน้าเว็บ: เมนู + เนื้อหาตาม URL (<router-outlet>) + ส่วนท้าย ดูตาราง URL ที่ app.routes.ts */
@Component({
  selector: 'app-account-portal',
  standalone: true,
  imports: [CommonModule, FormsModule, AdminPagesComponent, AuthFlowComponent, HelpCenterComponent,
    CustomerDashboardComponent, CustomerDisputeComponent, AdminSupportComponent, SiteHeaderComponent, SiteFooterComponent,
    ShopSidebarComponent, RememberMenuGroupDirective,
    ShopDetailsComponent, AdminConsoleComponent, ChatDockComponent, StaffChatDockComponent, ShopPromotionsComponent
    ,ShopPaymentTrackingComponent, ShopPayoutsComponent],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css'
})
export class AppComponent {
  private readonly accounts = inject(AccountApi);
  private readonly portal = inject(PortalApi);
  private readonly location = inject(Location);
  private readonly destroyRef = inject(DestroyRef);
  private toastTimer?: number;
  private returnToHelp = false;
  private readonly googleStatus: string | null;
  private afterLoginPath?: string;
  sessionStatus: 'loading' | 'ready' | 'unavailable' = 'loading';
  view: View | null = null;
  role: Role = 'customer';
  signupRole: SignupRole = 'customer';
  profile: Profile | null = null;
  profileForm: ProfileInput = { fullName: '', phone: '', address: '' };
  preferences: Preferences = { serviceNotifications: false, marketingConsent: false };
  currentPassword = '';
  otpSettingPassword = '';
  otpSetupPending = false;
  otpSetupCode = '';
  loginOtpEnabled?: boolean;
  changedPassword = '';
  accountBusy = false;
  adminTab = defaultAdminTab;
  adminMenuExpanded = false;
  adminFinanceView: AdminFinanceView | null = null;
  adminPayoutId = '';
  toast = '';

  constructor() {
    const historyChanges = this.location.subscribe(() => this.syncLocation());
    this.destroyRef.onDestroy(() => historyChanges.unsubscribe());
    const query = new URLSearchParams(window.location.search);
    const access = query.get('access');
    const google = query.get('google');
    this.googleStatus = google;
    if (google) {
      this.showPath(google === 'signup_required' ? pagePaths.choose : pagePaths.login, true);
      if (google !== 'success') this.notice(Object.hasOwn(googleErrors, google) ? googleErrors[google] : googleErrors['failed']);
    } else if (access === 'staff' || access === 'shop') {
      this.showPath(pagePaths.login, true);
    } else {
      this.syncLocation();
    }
    this.restoreSession();
    this.portal.platformStatus().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: status => this.maintenanceNotice = status.maintenance,
      error: () => this.maintenanceNotice = false
    });
  }

  restoreSession(): void {
    const google = this.googleStatus;
    this.sessionStatus = 'loading';
    this.accounts.me().pipe(timeout(10000), takeUntilDestroyed(this.destroyRef)).subscribe({
      next: profile => {
        this.sessionStatus = 'ready';
        if (this.view === 'login') {
          this.completeLogin(profile, true);
        } else {
          this.applyProfile(profile);
          if (!google) this.syncLocation();
          this.reloadAccountData();
        }
      },
      error: (error: unknown) => {
        if (!(error instanceof HttpErrorResponse) || error.status !== 401) {
          this.sessionStatus = 'unavailable';
          return;
        }
        this.sessionStatus = 'ready';
        this.syncLocation();
        if (google === 'success') this.notice('โหลดบัญชีหลังเข้าสู่ระบบด้วย Google ไม่สำเร็จ');
      }
    });
  }

  get authView(): AuthScreen | null { return this.view && authScreens.includes(this.view) ? this.view as AuthScreen : null; }
  get signedIn() { return this.profile !== null; }
  get publicView() { return this.view === 'help' || (this.view === 'dashboard' && this.role === 'customer'); }
  get customerFooterVisible(): boolean {
    return this.role === 'customer' && (
      this.view === 'dashboard' || this.view === 'myAccount' || this.view === 'account' ||
      this.view === 'help' || this.view === 'customerDispute' ||
      (this.authView !== null && this.signupRole === 'customer')
    );
  }
  get shopFooterVisible(): boolean {
    if (this.role === 'shop' && this.view !== null) {
      return this.view === 'dashboard' || this.view === 'account' || this.view === 'help' ||
        shopOnlyViews.includes(this.view);
    }
    return this.role === 'customer' && this.authView !== null && this.signupRole === 'shop';
  }
  get workspaceView(): boolean {
    return this.view === 'admin' || this.view === 'account' ||
      (this.role === 'shop' && (this.view === 'dashboard' || this.view === 'verify' || this.view === 'shopDetails'));
  }
  get name() { return this.profile?.fullName ?? ''; }
  get email() { return this.profile?.email ?? ''; }
  get phone() { return this.profile?.phone ?? ''; }

  readonly adminIcons = adminIcons;
  readonly adminGroups = adminGroups;
  readonly adminAccountTab = adminAccountTab;
  readonly adminPermissions = [
    { title: 'อนุมัติร้านค้าและจัดการบัญชีผู้ใช้', detail: 'ตรวจสอบเอกสาร อนุมัติ และระงับบัญชี' },
    { title: 'ข้อพิพาทและรายงานเหตุสัตว์เลี้ยง', detail: 'พิจารณาข้อพิพาทและติดตามเหตุการณ์' },
    { title: 'Audit Logs และตั้งค่าระบบ', detail: 'ดูประวัติการดำเนินการและตั้งค่านโยบาย' },
    { title: 'ประกาศส่วนกลางและ FAQ', detail: 'เผยแพร่ประกาศและปรับปรุงคำถามที่พบบ่อย' }
  ];
  readonly adminCaseTabs = ['จัดการข้อพิพาท', 'รายงานเหตุการณ์สัตว์เลี้ยง'] as const;
  accountHistory: BookingRow[] = [];
  showBookingHistory = false;
  shopTransfers: ShopTransfer[] = [];
  reviews: Review[] = [];
  reviewBooking = '';
  reviewDraft = { rating: 5, content: '' };
  get reviewableBookings() {
    return this.accountHistory.filter(booking => booking.status === 'COMPLETED' && !this.reviews.some(review => review.id === booking.id));
  }

  sendReview(): void {
    if (!this.reviewBooking || !this.reviewDraft.content.trim()) return;
    this.performAccountAction(this.portal.saveReview(this.reviewBooking, this.reviewDraft), review => {
      this.reviews = [review, ...this.reviews];
      this.reviewBooking = '';
      this.reviewDraft = { rating: 5, content: '' };
      this.notice('บันทึกรีวิวแล้ว');
    }, 'ส่งรีวิวไม่สำเร็จ');
  }

  pets: Pet[] = [];
  petEditor = false;
  petEditId = '';
  petDraft = { name: '', species: '' };
  closure?: Closure;
  verification: Verification = {};
  verificationDraft = { registrationNumber: '', signatory: '' };
  announcements: Announcement[] = [];
  staffGrants: string[] = [];
  staffMode: 'tickets' | 'faq' = 'tickets';
  accountDataError = '';
  maintenanceNotice = false;
  readonly verificationFiles: (File | undefined)[] = Array.from({ length: 4 });
  readonly verificationDocuments = ['ใบทะเบียนพาณิชย์ / ใบอนุญาต', 'สำเนาบัตรประชาชนเจ้าของร้าน',
    'รูปถ่ายหน้าร้านและพื้นที่บริการ', 'หน้าสมุดบัญชีธนาคารรับโอนรายได้'];

  get activeAdminMenu(): string {
    return this.adminTab === this.adminCaseTabs[1] ? this.adminCaseTabs[0] : this.adminTab;
  }
  get adminHeading(): string { return adminHeadings[this.activeAdminMenu] ?? this.activeAdminMenu; }
  get adminSubtitle(): string { return adminSubtitles[this.adminTab] ?? ''; }

  navigateShop(destination: ShopNavigationDestination): void {
    this.go(destination);
  }

  openAccountSection(id: string): void {
    const target = this.role === 'customer' ? 'myAccount' : 'account';
    if (this.view !== target) this.go(target);
    requestAnimationFrame(() => document.getElementById(id)?.scrollIntoView({behavior:'smooth', block:'start'}));
  }
  selectVerificationFile(index: number, event: Event): void {
    const input = event.target as HTMLInputElement;
    const selected = input.files?.[0];
    if (!selected) return;
    if (!/\.(pdf|jpe?g|png)$/i.test(selected.name) || selected.size > 5 * 1024 * 1024) {
      input.value = '';
      return this.notice('รองรับ PDF, JPG และ PNG ขนาดไม่เกิน 5 MB');
    }
    this.verificationFiles[index] = selected;
  }

  submitVerification(): void {
    const files = this.verificationFiles.filter((file): file is File => Boolean(file));
    if (files.length !== this.verificationDocuments.length) return this.notice('กรุณาแนบเอกสารให้ครบ 4 รายการ');
    this.performAccountAction(this.portal.verify(this.verificationDraft.registrationNumber.trim(), this.verificationDraft.signatory.trim(), files), () => {
      this.verificationFiles.fill(undefined);
      this.loadAccountData(this.portal.verification(), data => this.applyVerification(data));
      this.notice('ส่งเอกสารยืนยันร้านแล้ว');
    }, 'ส่งเอกสารไม่สำเร็จ');
  }

  private applyVerification(data: Verification): void {
    this.verification = data;
    this.verificationDraft = { registrationNumber: data.verification?.registrationNumber ?? '',
      signatory: data.verification?.signatory ?? '' };
  }

  editPet(pet?: Pet): void {
    this.petEditor = true;
    this.petEditId = pet?.id ?? '';
    this.petDraft = { name: pet?.name ?? '', species: pet?.species ?? '' };
  }

  savePet(): void {
    this.performAccountAction(this.portal.savePet(this.petEditId, this.petDraft), () => {
      this.petEditor = false;
      this.loadAccountData(this.portal.pets(), pets => this.pets = pets);
      this.notice('บันทึกข้อมูลสัตว์เลี้ยงแล้ว');
    }, 'บันทึกข้อมูลสัตว์เลี้ยงไม่สำเร็จ');
  }

  closeAccount(confirmation: string): void {
    if (confirmation !== 'DELETE') return this.notice('กรุณาพิมพ์ DELETE เพื่อยืนยัน');
    this.performAccountAction(this.portal.requestClosure(), closure => {
      this.closure = closure;
      this.notice('ส่งคำขอปิดบัญชีแล้ว');
    }, 'ส่งคำขอปิดบัญชีไม่สำเร็จ');
  }

  toggleLoginOtp(): void {
    if (!this.otpSettingPassword || this.loginOtpEnabled === undefined) return;
    if (!this.loginOtpEnabled && !this.otpSetupPending) {
      this.performAccountAction(this.accounts.requestLoginOtpSetup(this.otpSettingPassword), () => {
        this.otpSetupPending = true;
        this.notice('ส่งรหัสยืนยันไปยังอีเมลแอดมินแล้ว');
      }, 'ส่งรหัสยืนยันไม่สำเร็จ');
      return;
    }
    this.performAccountAction(this.accounts.setLoginOtp(this.otpSettingPassword, !this.loginOtpEnabled,
      this.loginOtpEnabled ? undefined : this.otpSetupCode), value => {
      this.loginOtpEnabled = value.enabled;
      this.otpSetupPending = false;
      this.otpSetupCode = this.otpSettingPassword = '';
      this.notice(value.enabled ? 'เปิดการยืนยันสองขั้นตอนแล้ว' : 'ปิดการยืนยันสองขั้นตอนแล้ว');
    }, 'บันทึกการยืนยันสองขั้นตอนไม่สำเร็จ');
  }

  revokeSessions(): void {
    this.performAccountAction(this.portal.revokeSessions(), () => this.notice('ออกจากระบบบนอุปกรณ์อื่นแล้ว'),
      'ออกจากระบบบนอุปกรณ์อื่นไม่สำเร็จ');
  }

  reloadAccountData(): void {
    if (!this.profile) return;
    this.accountDataError = '';
    if (this.view === 'myAccount' || (this.view === 'account' && this.role !== 'customer' && this.role !== 'shop')) {
      this.loadAccountData(this.portal.history(), value => this.accountHistory = value);
    }
    if (this.view === 'myAccount') {
      this.loadAccountData(this.portal.myReviews(), value => this.reviews = value);
      if (this.role === 'customer') this.loadAccountData(this.portal.pets(), value => this.pets = value);
    }
    if (this.view === 'account') {
      this.loadAccountData(this.portal.closure(), value => this.closure = value);
    }
    if (this.view === 'shopPayments') this.loadAccountData(this.portal.history(), value => this.accountHistory = value);
    if (this.view === 'shopPayouts') this.loadAccountData(this.portal.shopPayouts(), value => this.shopTransfers = value);
    if (this.view === 'verify') this.loadAccountData(this.portal.verification(), value => this.applyVerification(value));
    if (this.view === 'dashboard' || this.view === 'myAccount') {
      this.loadAccountData(this.portal.publicAnnouncements(), value => this.announcements = value);
    }
    if (this.view === 'admin' && this.adminTab === adminAccountTab) {
      this.loadAccountData(this.accounts.loginOtpStatus(), value => this.loginOtpEnabled = value.enabled);
    }
    if (this.view === 'staff') {
      this.loadAccountData(this.portal.staffPermissions(), value => {
        this.staffGrants = value;
        this.staffMode = value.includes('tickets') ? 'tickets' : 'faq';
      });
    }
  }

  private loadAccountData<T>(request: Observable<T>, receive: (value: T) => void): void {
    const profileId = this.profile?.id;
    request.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: value => { if (this.profile?.id === profileId) receive(value); },
      error: error => {
        if (this.profile?.id === profileId) this.accountDataError = apiError(error, 'โหลดข้อมูลบัญชีไม่สำเร็จ');
      }
    });
  }
  selectAdminTab(tab: string): void {
    const path = adminPaths[tab];
    if (path) this.showPath(path);
  }

  openAdminFinance(target: { view: AdminFinanceView; payoutId?: string }): void {
    this.showPath(adminFinancePaths[target.view], false, target.payoutId);
  }

  go(view: View): void {
    if (view === 'login') this.returnToHelp = this.view === 'help';
    if (view === 'dashboard') return this.showPath(this.dashboardPath);
    if (view === 'admin') return this.selectAdminTab(this.adminTab);
    if (this.signupRole === 'shop' && (view === 'register' || view === 'otp')) {
      return this.showPath(shopRegistrationPaths[view]);
    }
    const googleStep = (view === 'googleOtp' || view === 'googleDetails') &&
      (this.view === 'googleOtp' || this.view === 'googleDetails');
    this.showPath(pagePaths[view], googleStep);
  }

  private get dashboardPath(): string {
    if (this.profile?.role === 'admin') return pagePaths.admin;
    if (this.profile?.role === 'staff') return pagePaths.staff;
    if (this.profile?.role === 'shop') return shopDashboardPath;
    return pagePaths.dashboard;
  }

  private syncLocation(): void {
    const path = window.location.pathname.replace(/\/+$/, '') || '/';
    this.showPath(path, true, new URLSearchParams(window.location.search).get('payoutId') ?? undefined);
  }

  private showPath(requestedPath: string, replace = false, payoutId?: string): void {
    const destination = resolvePage(requestedPath);
    const requiresAccount = requestedPath === shopDashboardPath || (destination && protectedViews.includes(destination));
    let path = destination ? requestedPath : this.dashboardPath;
    if (requiresAccount && !this.profile) {
      if (this.sessionStatus !== 'ready') {
        this.updateLocation(payoutId && (path === adminFinancePaths.record || path === adminFinancePaths.history)
          ? path + '?' + new URLSearchParams({ payoutId })
          : path, replace);
        this.view = null;
        return;
      }
      this.afterLoginPath = requestedPath;
      path = pagePaths.login;
    } else if (destination === 'dashboard' || (destination === 'admin' && this.role !== 'admin') ||
        (destination === 'staff' && this.role !== 'staff') ||
        (destination === 'customerDispute' && this.role !== 'customer') ||
        (destination && shopOnlyViews.includes(destination) && this.role !== 'shop')) {
      path = this.dashboardPath;
    } else if (this.role === 'admin' && (destination === 'account' || destination === 'myAccount')) {
      path = adminPaths[adminAccountTab];
    } else if (destination === 'myAccount' && this.role !== 'customer') {
      path = pagePaths.account;
    }

    const view = resolvePage(path)!;
    const financeView = (Object.keys(adminFinancePaths) as AdminFinanceView[]).find(key => adminFinancePaths[key] === path);
    const selectedId = financeView === 'record' || financeView === 'history' ? payoutId ?? '' : '';
    const url = selectedId ? path + '?' + new URLSearchParams({ payoutId: selectedId }) : path;
    const changed = this.updateLocation(url, replace) || view !== this.view;
    this.adminFinanceView = financeView ?? null;
    this.adminPayoutId = selectedId;
    if (!authScreens.includes(view)) {
      this.afterLoginPath = undefined;
      this.returnToHelp = false;
    }
    const wasAdminAccount = this.view === 'admin' && this.adminTab === adminAccountTab;
    if (view === 'admin') {
      const tabPath = financeView === 'record' || financeView === 'history' ? adminFinancePaths.prepare 
        : financeView === 'policy-schedule' || financeView === 'policy-history' ? adminFinancePaths.policy
        : path;
      this.adminTab = Object.keys(adminPaths).find(tab => adminPaths[tab] === tabPath) ?? defaultAdminTab;
    }
    if (view === 'register' || view === 'otp') {
      this.signupRole = path === shopRegistrationPaths[view] ? 'shop' : 'customer';
    }
    if (this.profile && ((view === 'account' && this.view !== 'account') ||
      (view === 'admin' && this.adminTab === adminAccountTab && !wasAdminAccount))) {
      this.applyProfile(this.profile);
      this.currentPassword = this.changedPassword = '';
    }
    this.view = view;
    if (changed) {
      this.reloadAccountData();
      this.toast = '';
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }
  }

  private updateLocation(path: string, replace: boolean): boolean {
    if (window.location.pathname + window.location.search === path) return false;
    if (replace) this.location.replaceState(path);
    else this.location.go(path);
    return true;
  }

  notice(message: string): void {
    window.clearTimeout(this.toastTimer);
    this.toast = message;
    this.toastTimer = window.setTimeout(() => this.toast = '', 3000);
  }

  logout(): void {
    this.performAccountAction(this.accounts.logout(), () => {
      this.profile = null;
      this.role = 'customer';
      this.accountHistory = [];
      this.shopTransfers = [];
      this.reviews = [];
      this.pets = [];
      this.announcements = [];
      this.closure = undefined;
      this.applyVerification({});
      this.staffGrants = [];
      this.verificationFiles.fill(undefined);
      this.loginOtpEnabled = undefined;
      this.otpSetupPending = false;
      this.otpSetupCode = this.otpSettingPassword = '';
      this.currentPassword = this.changedPassword = '';
      this.go('login');
    }, 'ออกจากระบบไม่สำเร็จ');
  }

  completeLogin(profile: Profile, replace = false): void {
    this.applyProfile(profile);
    this.adminTab = defaultAdminTab;
    const landing = profile.role === 'admin' || profile.role === 'staff'
      ? this.dashboardPath
      : this.afterLoginPath ?? (this.returnToHelp ? pagePaths.help :
        profile.role === 'customer' ? pagePaths.myAccount : this.dashboardPath);
    this.afterLoginPath = undefined;
    this.returnToHelp = false;
    this.showPath(landing, replace);
  }

  uploadProfileImage(input: HTMLInputElement): void {
    const file = input.files?.[0];
    input.value = '';
    if (!file || !this.profile || this.accountBusy) return;
    if (!file.size || file.size > 2 * 1024 * 1024) return this.notice('เลือกรูปขนาดไม่เกิน 2 MB');

    const id = this.profile.id;
    this.performAccountAction(this.accounts.uploadProfileImage(file), ({ profileImageUrl }) => {
      if (this.profile?.id !== id) return;
      this.profile = { ...this.profile, profileImageUrl };
      this.notice('บันทึกรูปโปรไฟล์แล้ว');
    }, 'บันทึกรูปโปรไฟล์ไม่สำเร็จ');
  }

  saveProfile(): void {
    this.performAccountAction(this.accounts.updateProfile(this.profileForm), profile => {
      this.applyProfile(profile);
      this.notice('บันทึกข้อมูลส่วนตัวแล้ว');
    }, 'บันทึกข้อมูลส่วนตัวไม่สำเร็จ');
  }

  savePreferences(): void {
    this.performAccountAction(this.accounts.updatePreferences(this.preferences), preferences => {
      if (this.profile) this.profile = { ...this.profile, preferences };
      this.preferences = { ...preferences };
      this.notice('อัปเดตความยินยอมแล้ว');
    }, 'อัปเดตความยินยอมไม่สำเร็จ');
  }

  changePassword(): void {
    const minLength = this.role === 'admin' ? 10 : 8;
    if (!this.currentPassword || this.changedPassword.length < minLength) {
      return this.notice(`กรุณากรอกรหัสผ่านปัจจุบันและรหัสผ่านใหม่อย่างน้อย ${minLength} ตัวอักษร`);
    }
    this.performAccountAction(this.accounts.changePassword(this.currentPassword, this.changedPassword), () => {
      this.currentPassword = this.changedPassword = '';
      this.notice('เปลี่ยนรหัสผ่านแล้ว');
    }, 'เปลี่ยนรหัสผ่านไม่สำเร็จ');
  }

  private applyProfile(profile: Profile): void {
    this.profile = profile;
    this.role = profile.role;
    this.profileForm = { fullName: profile.fullName, phone: profile.phone ?? '', address: profile.address ?? '' };
    this.preferences = { ...profile.preferences };
  }

  private performAccountAction<T>(request: Observable<T>, done: (value: T) => void, fallback: string): void {
    if (this.accountBusy) return;
    this.accountBusy = true;
    request.pipe(finalize(() => this.accountBusy = false)).subscribe({
      next: done,
      error: error => {
        if (error.status === 401) {
          this.profile = null;
          this.role = 'customer';
          this.go('login');
        }
        this.notice(apiError(error, fallback));
      }
    });
  }
}
