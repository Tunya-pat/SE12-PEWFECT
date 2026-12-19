import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { AccountApi, Challenge, GoogleSignupStatus, Profile, Role, SignupRole } from '../../core/api/account-api.service';
import { apiError } from '../../core/api/api-http';
import { LoginComponent } from './login/login.component';
import { signupOptions } from './signup-options';

export type AuthScreen = 'choose' | 'login' | 'register' | 'otp' | 'googleOtp' | 'googleDetails' | 'reset' | 'newPassword';

@Component({
  selector: 'app-auth-flow', standalone: true,
  imports: [CommonModule, FormsModule, LoginComponent],
  templateUrl: './auth-flow.component.html',
  styleUrl: './auth-flow.component.css'
})
export class AuthFlowComponent {
  private readonly api = inject(AccountApi);
  private readonly destroyRef = inject(DestroyRef);
  readonly screen = input.required<AuthScreen>();
  readonly role = input.required<Role>();
  readonly screenChange = output<AuthScreen>();
  readonly roleChange = output<SignupRole>();
  readonly signedIn = output<Profile>();
  readonly homeRequested = output<void>();
  readonly notify = output<string>();
  readonly signupRoles = signupOptions;
  readonly otpPositions = [0, 1, 2, 3, 4, 5];
  readonly busy = signal(false);
  name = '';
  email = '';
  phone = '';
  password = '';
  otp = '';
  loginOtpPending = false;
  loginCode = '';
  newPassword = '';
  confirmPassword = '';
  consent = false;
  marketingConsent = false;
  recoverySent = false;
  reference = '';
  readonly secondsLeft = signal(0);
  readonly googleSignup = signal<GoogleSignupStatus | null>(null);
  readonly googleStatusError = signal<{ message: string; retry: boolean } | null>(null);
  private readonly statusReload = signal(0);
  private timer?: number;

  constructor() {
    this.destroyRef.onDestroy(() => window.clearInterval(this.timer));
    effect(onCleanup => {
      const screen = this.screen();
      this.googleSignup.set(null);
      this.googleStatusError.set(null);
      if (screen !== 'googleOtp' && screen !== 'googleDetails') return;
      this.statusReload();
      const statusRequest = this.api.googleSignupStatus().subscribe({
        next: status => {
          const step = status.verified ? 'googleDetails' : 'googleOtp';
          if (step !== screen) return this.go(step);
          this.googleSignup.set(status);
          if (!status.verified) this.startCountdown(status.challenge);
        },
        error: error => this.showGoogleStatusError(error)
      });
      onCleanup(() => {
        statusRequest.unsubscribe();
        window.clearInterval(this.timer);
      });
    });
  }

  get view() { return this.screen(); }
  get otpView(): boolean { return this.view === 'otp' || this.view === 'googleOtp'; }
  get googleSignupView(): boolean { return this.view === 'googleOtp' || this.view === 'googleDetails'; }
  get maskedOtpContact() {
    const [local, domain] = (this.view === 'googleOtp' ? this.googleSignup()?.email ?? '' : this.email).trim().split('@');
    return domain ? `${local.slice(0, 2)}•••@${domain}` : '';
  }
  get otpCountdown() {
    const seconds = this.secondsLeft();
    const minutes = Math.floor(seconds / 60).toString().padStart(2, '0');
    return `${minutes}:${(seconds % 60).toString().padStart(2, '0')}`;
  }

  notice(message: string) { this.notify.emit(message); }

  retryGoogleStatus(): void {
    this.googleStatusError.set(null);
    this.statusReload.update(attempt => attempt + 1);
  }

  go(screen: AuthScreen): void {
    if (screen !== 'otp' && screen !== 'googleOtp') window.clearInterval(this.timer);
    this.screenChange.emit(screen);
  }

  choose(role: SignupRole, screen: AuthScreen): void {
    this.roleChange.emit(role);
    this.go(screen);
  }

  completeLogin(): void {
    void this.run(async () => {
      const profile = await firstValueFrom(this.api.login(this.email.trim(), this.password));
      this.password = '';
      if ('challenge' in profile) {
        this.loginOtpPending = true;
        this.loginCode = '';
        this.notice('ส่งรหัสยืนยันไปยังอีเมลของคุณแล้ว');
      } else {
        this.signedIn.emit(profile);
      }
    }, 'เข้าสู่ระบบไม่สำเร็จ');
  }

  verifyLoginOtp(): void {
    if (!/^[0-9]{6}$/.test(this.loginCode)) return this.notice('กรุณากรอกรหัส OTP 6 หลัก');
    void this.run(async () => {
      const profile = await firstValueFrom(this.api.verifyLoginOtp(this.loginCode));
      this.loginOtpPending = false;
      this.loginCode = '';
      this.signedIn.emit(profile);
    }, 'ยืนยันการเข้าสู่ระบบไม่สำเร็จ');
  }

  resendLoginOtp(): void {
    void this.run(async () => {
      await firstValueFrom(this.api.resendLoginOtp());
      this.notice('ส่งรหัสยืนยันใหม่แล้ว');
    }, 'ขอรหัสใหม่ไม่สำเร็จ');
  }

  startGoogle(signup = false): void {
    if (signup && !this.consent) return this.notice('กรุณายอมรับข้อตกลงและนโยบายข้อมูลส่วนบุคคล');
    const options = signup ? { role: this.role() === 'shop' ? 'shop' as const : 'customer' as const,
      consent: this.consent, marketingConsent: this.marketingConsent } : undefined;
    void this.run(async () => {
      try {
        const authorization = new URL((await firstValueFrom(this.api.startGoogle(options))).url);
        const callback = authorization.searchParams.get('redirect_uri');
        if (callback && new URL(callback).origin !== window.location.origin) {
          return this.notice(`กรุณาเปิด Pawfect ที่ ${new URL(callback).origin} แล้วลองเชื่อมต่อ Google อีกครั้ง`);
        }
        window.location.assign(authorization);
      } catch (error) {
        if (error instanceof HttpErrorResponse) {
          if (error.status === 404) return this.notice('Backend ที่กำลังรันไม่มี Google API กรุณาเริ่ม Spring Boot จากโค้ดล่าสุด');
          if (error.status === 500 && (typeof error.error === 'string' || !error.error)) {
            return this.notice('Frontend เรียก Google API ไม่ได้ กรุณาตรวจสอบว่า Spring Boot ทำงานบนพอร์ต 8080');
          }
        }
        throw error;
      }
    }, 'เชื่อมต่อ Google ไม่สำเร็จ');
  }

  register(): void {
    if (!this.consent) return this.notice('กรุณายอมรับข้อตกลงและนโยบายข้อมูลส่วนบุคคล');
    void this.run(async () => {
      const challenge = await firstValueFrom(this.api.signup({
        fullName: this.name.trim(), email: this.email.trim(), phone: this.phone.trim(), password: this.password,
        role: this.role() === 'shop' ? 'shop' : 'customer', consent: this.consent, marketingConsent: this.marketingConsent
      }));
      this.password = '';
      this.startCountdown(challenge);
      this.go('otp');
    }, 'ส่งคำขอสมัครสมาชิกไม่สำเร็จ');
  }

  resendOtp(): void {
    const google = this.view === 'googleOtp';
    void this.run(async () => {
      this.startCountdown(await firstValueFrom(google ? this.api.resendGoogleSignup() : this.api.resendSignup()));
      this.notice('ส่งรหัส OTP ใหม่ทางอีเมลแล้ว');
    }, 'ขอรหัส OTP ใหม่ไม่สำเร็จ');
  }

  verifyOtp(): void {
    if (!/^[0-9]{6}$/.test(this.otp)) return this.notice('กรุณากรอกรหัส OTP 6 หลัก');
    const google = this.view === 'googleOtp';
    void this.run(async () => {
      if (google) {
        await firstValueFrom(this.api.verifyGoogleSignup(this.otp));
        this.otp = '';
        this.go('googleDetails');
        return;
      }
      this.signedIn.emit(await firstValueFrom(this.api.verifySignup(this.otp)));
    }, 'ยืนยันรหัส OTP ไม่สำเร็จ');
  }

  finishGoogleSignup(): void {
    if (!this.googleSignup()?.verified) return;
    if (this.password.length < 8 || this.password !== this.confirmPassword) {
      return this.notice('กรุณากรอกรหัสผ่านอย่างน้อย 8 ตัวอักษรให้ตรงกันทั้งสองช่อง');
    }
    void this.run(async () => {
      const profile = await firstValueFrom(this.api.completeGoogleSignup(this.name.trim(), this.phone.trim(), this.password));
      this.password = this.confirmPassword = '';
      this.signedIn.emit(profile);
    }, 'สมัครสมาชิกด้วย Google ไม่สำเร็จ');
  }

  beginRecovery(): void {
    this.recoverySent = false;
    this.otp = this.password = this.newPassword = this.confirmPassword = '';
    this.go('reset');
  }

  sendRecovery(emailInput: HTMLInputElement): void {
    if (!emailInput.validity.valid) {
      emailInput.focus();
      return this.notice(this.email.trim() ? 'กรุณากรอกอีเมลให้ถูกต้อง' : 'กรุณากรอกอีเมลเพื่อรับรหัสรีเซ็ต');
    }
    void this.run(async () => {
      await firstValueFrom(this.api.recover(this.email.trim()));
      this.otp = '';
      this.recoverySent = true;
      this.notice('หากอีเมลตรงกับบัญชี ระบบจะส่งรหัสรีเซ็ตให้');
    }, 'ขอรหัสรีเซ็ตไม่สำเร็จ');
  }

  confirmRecovery(): void {
    if (!this.recoverySent) return this.notice('กรุณากดส่งรหัสรีเซ็ตเพื่อรับรหัสทางอีเมลก่อน');
    if (!/^[0-9]{6}$/.test(this.otp)) return this.notice('กรุณากรอกรหัสรีเซ็ต 6 หลัก');
    void this.run(async () => {
      await firstValueFrom(this.api.verifyRecovery(this.otp));
      this.otp = '';
      this.go('newPassword');
    }, 'ยืนยันรหัสรีเซ็ตไม่สำเร็จ');
  }

  reset(): void {
    if (this.newPassword.length < 8 || this.newPassword !== this.confirmPassword) {
      return this.notice('กรุณากรอกรหัสผ่านอย่างน้อย 8 ตัวอักษรให้ตรงกันทั้งสองช่อง');
    }
    void this.run(async () => {
      await firstValueFrom(this.api.resetPassword(this.newPassword));
      this.newPassword = this.confirmPassword = '';
      this.go('login');
      this.notice('ตั้งรหัสผ่านใหม่แล้ว กรุณาเข้าสู่ระบบ');
    }, 'บันทึกรหัสผ่านใหม่ไม่สำเร็จ');
  }

  private startCountdown(challenge: Challenge): void {
    window.clearInterval(this.timer);
    this.reference = challenge.reference;
    this.otp = '';
    const deadline = Date.parse(challenge.expiresAt);
    const update = () => {
      const remaining = Math.max(0, Math.ceil((deadline - Date.now()) / 1000));
      this.secondsLeft.set(remaining);
      if (!remaining) window.clearInterval(this.timer);
    };
    this.timer = window.setInterval(update, 1000);
    update();
  }

  private showGoogleStatusError(error: unknown): void {
    const expired = error instanceof HttpErrorResponse && error.status === 410;
    this.googleSignup.set(null);
    this.googleStatusError.set({
      message: expired
        ? 'ขั้นตอนสมัครด้วย Google หมดอายุหรือไม่พบเซสชัน กรุณาเริ่มสมัครใหม่'
        : apiError(error, 'โหลดขั้นตอนสมัครด้วย Google ไม่สำเร็จ กรุณาลองอีกครั้ง'),
      retry: !expired
    });
  }

  private async run(action: () => Promise<void>, fallback: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    try {
      await action();
    } catch (error) {
      if (!this.destroyRef.destroyed) {
        if (this.googleSignupView && error instanceof HttpErrorResponse && error.status === 410) {
          this.showGoogleStatusError(error);
        } else {
          this.notice(apiError(error, fallback));
        }
      }
    } finally {
      this.busy.set(false);
    }
  }
}
