import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';

export type Role = 'customer' | 'shop' | 'admin' | 'staff';
export type SignupRole = 'customer' | 'shop';

export interface Preferences {
  serviceNotifications: boolean;
  marketingConsent: boolean;
}

export interface ProfileInput {
  fullName: string;
  phone: string;
  address: string;
}

export interface Profile extends ProfileInput {
  id: string;
  role: Role;
  email: string;
  createdAt: string;
  preferences: Preferences;
  profileImageUrl: string | null;
}

export interface SignupInput {
  fullName: string;
  email: string;
  phone: string;
  password: string;
  role: SignupRole;
  consent: boolean;
  marketingConsent: boolean;
}

export interface Challenge {
  reference: string;
  expiresAt: string;
}

export interface GoogleSignupStatus {
  email: string;
  challenge: Challenge;
  verified: boolean;
}

@Injectable({ providedIn: 'root' })
export class AccountApi {
  private readonly http = inject(HttpClient);
  private readonly url = '/api/account';

  me() { return this.http.get<Profile>(`${this.url}/me`); }
  login(email: string, password: string) { return this.http.post<Profile | { challenge: Challenge }>(`${this.url}/login`, { email, password }); }
  verifyLoginOtp(code: string) { return this.http.post<Profile>(`${this.url}/login/otp`, { code }); }
  resendLoginOtp() { return this.http.post<Challenge>(`${this.url}/login/otp/resend`, {}); }
  loginOtpStatus() { return this.http.get<{ enabled: boolean }>(`${this.url}/me/login-otp`); }
  requestLoginOtpSetup(password: string) {
    return this.http.post<Challenge>(`${this.url}/me/login-otp/challenge`, { password, enabled: true });
  }
  setLoginOtp(password: string, enabled: boolean, code?: string) {
    return this.http.put<{ enabled: boolean }>(`${this.url}/me/login-otp`, { password, enabled, code });
  }
  startGoogle(signup?: { role: SignupRole; consent: boolean; marketingConsent: boolean }) {
    return this.http.post<{ url: string }>(`${this.url}/google/start`, signup ?? {});
  }
  googleSignupStatus() { return this.http.get<GoogleSignupStatus>(`${this.url}/google/signup`); }
  resendGoogleSignup() { return this.http.post<Challenge>(`${this.url}/google/signup/resend`, {}); }
  verifyGoogleSignup(code: string) { return this.http.post<void>(`${this.url}/google/signup/verify`, { code }); }
  completeGoogleSignup(fullName: string, phone: string, password: string) {
    return this.http.post<Profile>(`${this.url}/google/signup/complete`, { fullName, phone, password });
  }
  logout() { return this.http.post<void>(`${this.url}/logout`, {}); }
  signup(input: SignupInput) { return this.http.post<Challenge>(`${this.url}/signup`, input); }
  resendSignup() { return this.http.post<Challenge>(`${this.url}/signup/resend`, {}); }
  verifySignup(code: string) { return this.http.post<Profile>(`${this.url}/signup/verify`, { code }); }
  recover(email: string) { return this.http.post<Challenge>(`${this.url}/recovery`, { email }); }
  verifyRecovery(code: string) { return this.http.post<void>(`${this.url}/recovery/verify`, { code }); }
  resetPassword(password: string) { return this.http.post<void>(`${this.url}/recovery/password`, { password }); }
  updateProfile(input: ProfileInput) { return this.http.put<Profile>(`${this.url}/me`, input); }
  uploadProfileImage(file: File) {
    const data = new FormData();
    data.append('file', file);
    return this.http.put<{ profileImageUrl: string }>(`${this.url}/me/profile-image`, data);
  }
  updatePreferences(input: Preferences) { return this.http.put<Preferences>(`${this.url}/me/preferences`, input); }
  changePassword(currentPassword: string, password: string) {
    return this.http.put<void>(`${this.url}/me/password`, { currentPassword, password });
  }
}
