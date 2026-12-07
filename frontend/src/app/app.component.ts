import { finalize, Observable, timeout } from 'rxjs';
import { CommonModule, Location } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { adminGroups, adminHeadings, adminIcons, adminSubtitles } from './features/admin-pages/admin-navigation';
import { customerHistory, shopHistory, verificationDocumentPreviews } from './features/account/account-preview';
import { AdminPagesComponent } from './features/admin-pages/admin-pages.component';
import { AuthFlowComponent, AuthScreen } from './features/auth/auth-flow.component';
import { AccountApi, Preferences, Profile, ProfileInput, Role, SignupRole } from './core/api/account-api.service';
import { apiError } from './core/api/api-http';
import { HelpCenterComponent } from './features/help-center/help-center.component';
import { CustomerDashboardComponent } from './features/customer-dashboard/customer-dashboard.component';

import { adminPaths, defaultAdminTab, pagePaths, resolvePage, shopDashboardPath, shopRegistrationPaths, View } from './page-paths';

const authScreens: readonly View[] = ['choose', 'login', 'register', 'otp', 'googleOtp', 'googleDetails', 'reset', 'newPassword'];
const protectedViews: readonly View[] = ['myAccount', 'account', 'verify', 'admin'];
const googleErrors: Record<string, string> = {
  expired: 'หมดเวลาหรือเซสชัน Google ไม่ตรงกัน กรุณาเริ่มใหม่',
  cancelled: 'ยกเลิกการเชื่อมต่อ Google แล้ว',
  signup_required: 'กรุณาเลือกประเภทบัญชีแล้วกดสมัครด้วย Google',
  email_exists: 'อีเมลนี้มีบัญชี Pewfect แล้ว กรุณาเข้าสู่ระบบด้วยวิธีเดิม',
  blocked: 'บัญชีนี้ไม่สามารถเข้าสู่ระบบด้วย Google ได้',
  unverified_email: 'Google ยังยืนยันอีเมลของบัญชีนี้ไม่ได้',
  database_unavailable: 'ยืนยันกับ Google แล้ว แต่ Backend อ่านหรือบันทึกบัญชีไม่ได้ กรุณาตรวจสอบ MongoDB',
  otp_throttled: 'กรุณารอ 30 วินาทีก่อนขอรหัส OTP ใหม่',
  otp_unavailable: 'ระบบส่งรหัส OTP ไม่พร้อมใช้งาน กรุณาลองสมัครใหม่อีกครั้ง',
  google_rejected: 'Google ปฏิเสธการยืนยันบัญชี กรุณาเริ่มใหม่ หากยังพบให้ตรวจสอบ OAuth Client ใน Backend',
  google_unavailable: 'Backend ติดต่อบริการ Google ไม่สำเร็จ กรุณาลองอีกครั้ง',
  failed: 'เชื่อมต่อ Google ไม่สำเร็จ กรุณาลองอีกครั้ง'
};

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, FormsModule, AdminPagesComponent, AuthFlowComponent, HelpCenterComponent, CustomerDashboardComponent],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css'
})
export class AppComponent {
  private readonly accounts = inject(AccountApi);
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
  changedPassword = '';
  accountBusy = false;
  adminTab = defaultAdminTab;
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
  get name() { return this.profile?.fullName ?? ''; }
  get email() { return this.profile?.email ?? ''; }
  get phone() { return this.profile?.phone ?? ''; }

  readonly adminIcons = adminIcons;
  readonly adminGroups = adminGroups;
  readonly customerHistory = customerHistory;
  readonly shopHistory = shopHistory;
  readonly verificationDocuments = verificationDocumentPreviews.map(document => ({ ...document }));
  verificationSubmitted = false;

  get adminHeading(): string { return adminHeadings[this.adminTab] ?? this.adminTab; }
  get adminSubtitle(): string { return adminSubtitles[this.adminTab] ?? ''; }

  openAccountSection(id: string): void {
    const target = id === 'member-pets-heading' ? 'myAccount' : 'account';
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
    const doc = this.verificationDocuments[index];
    doc.filename = selected.name;
    doc.approved = false;
  }
  submitVerification(): void {
    if (!this.verificationDocuments[0].filename) return this.notice('กรุณาเลือกใบทะเบียนพาณิชย์หรือใบอนุญาตฉบับใหม่');
    this.verificationSubmitted = true;
    this.notice('บันทึกคำขอยืนยันร้านในตัวอย่าง UI แล้ว');
  }
  selectAdminTab(tab: string): void {
    const path = adminPaths[tab];
    if (path) this.showPath(path);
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
    if (this.profile?.role === 'shop') return shopDashboardPath;
    return pagePaths.dashboard;
  }

  private syncLocation(): void {
    const path = window.location.pathname.replace(/\/+$/, '') || '/';
    this.showPath(path, true);
  }

  private showPath(requestedPath: string, replace = false): void {
    const destination = resolvePage(requestedPath);
    const requiresAccount = requestedPath === shopDashboardPath || (destination && protectedViews.includes(destination));
    let path = destination ? requestedPath : this.dashboardPath;
    if (requiresAccount && !this.profile) {
      if (this.sessionStatus !== 'ready') {
        this.updateLocation(path, replace);
        this.view = null;
        return;
      }
      this.afterLoginPath = requestedPath;
      path = pagePaths.login;
    } else if (destination === 'dashboard' || (destination === 'admin' && this.role !== 'admin') ||
        (destination === 'verify' && this.role !== 'shop')) {
      path = this.dashboardPath;
    } else if (destination === 'myAccount' && this.role !== 'customer') {
      path = pagePaths.account;
    }

    const view = resolvePage(path)!;
    const changed = this.updateLocation(path, replace) || view !== this.view;
    if (!authScreens.includes(view)) {
      this.afterLoginPath = undefined;
      this.returnToHelp = false;
    }
    if (view === 'admin') {
      this.adminTab = Object.keys(adminPaths).find(tab => adminPaths[tab] === path) ?? defaultAdminTab;
    }
    if (view === 'register' || view === 'otp') {
      this.signupRole = path === shopRegistrationPaths[view] ? 'shop' : 'customer';
    }
    if (view === 'account' && this.profile && this.view !== 'account') {
      this.applyProfile(this.profile);
      this.currentPassword = this.changedPassword = '';
    }
    this.view = view;
    if (changed) {
      this.toast = '';
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }
  }

  private updateLocation(path: string, replace: boolean): boolean {
    if (window.location.pathname === path && !window.location.search) return false;
    if (replace) this.location.replaceState(path);
    else this.location.go(path);
    return true;
  }

  notice(message: string): void {
    window.clearTimeout(this.toastTimer);
    this.toast = message;
    this.toastTimer = window.setTimeout(() => this.toast = '', 4500);
  }

  logout(): void {
    this.performAccountAction(this.accounts.logout(), () => {
      this.profile = null;
      this.role = 'customer';
      this.currentPassword = this.changedPassword = '';
      this.go('login');
    }, 'ออกจากระบบไม่สำเร็จ');
  }

  completeLogin(profile: Profile, replace = false): void {
    this.applyProfile(profile);
    this.adminTab = defaultAdminTab;
    const landing = this.afterLoginPath ?? (this.returnToHelp ? pagePaths.help :
      profile.role === 'customer' ? pagePaths.myAccount : this.dashboardPath);
    this.afterLoginPath = undefined;
    this.returnToHelp = false;
    this.showPath(landing, replace);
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
    if (!this.currentPassword || this.changedPassword.length < 8) {
      return this.notice('กรุณากรอกรหัสผ่านปัจจุบันและรหัสผ่านใหม่อย่างน้อย 8 ตัวอักษร');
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
