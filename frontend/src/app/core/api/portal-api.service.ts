import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';

export interface Pet { id: string; name: string; species: string }
export interface BookingRow {
  id: string; shopId: string; shop: string; customer: string; pet: string; date: string;
  amount: number; status: string; payments: { id: string; amount: number; status: string }[];
}
export interface ShopDetails {
  id?: string | null;
  name: string; description: string; address: string; mapLink: string;
  services: string[]; photo: { name: string; url: string } | null;
  phone?: string | null; openingHours?: string | null; status?: 'OPEN' | 'CLOSED' | null; imageUrl?: string | null;
}
export interface Closure { openBookings: number; openCases: number; openPayments: number; status: string }
export interface Evidence { id: string; name: string }
export interface Verification {
  name?: string; documents?: Evidence[]; history?: { id: string; status: string; note: string; createdAt: string }[];
  verification?: { id: string; status: string; rejectionReason: string; submittedAt: string; reviewedAt: string; registrationNumber?: string; signatory?: string };
}
export interface Dispute {
  caseData: { id: string; bookingId: string; reporterId: string; shopId: string; description: string; status: string;
    decision: string; refundAmount: number; createdAt: string };
  details: { subject: string; category: string; shopResponse: string; eventDate: string; requestedOutcome: string; requestedAmount: number } | null;
  evidence: Evidence[]; shopEvidence: Evidence[];
}
export interface Announcement { id: string; title: string; content: string; publishedAt: string; targetRoles: string[] }
export interface Audit { id: string; actorId: string; action: string; targetType: string; targetId: string; createdAt: string; metadata?: { actorName?: string } }
export interface Staff { id: string; name: string; email: string; status: string; permissions: string[] }
export interface Overview {
  accounts: number; bookings: number; pendingShops: number; disputes: number; incidents: number;
  tickets: number; pendingPayments: number; logs: Audit[];
}
export interface Incident {
  incident: { id: string; incidentType: string; description: string; status: string; reporterId: string };
  notes: { id: string; note: string; createdAt: string }[];
}
export interface Review { id: string; rating: number; content: string; status: string }
export interface ReviewReport {
  report: { id: string; reviewId: string; reason: string; status: string; decision: string; reportedBy: string };
  review: Review | null;
}
export interface ClosureRequest { id: string; status: string; requestedAt: string }
export interface Setting { settingKey: string; settingValue: string }
export interface ShopTransfer { id: string; createdAt: string; netAmount: number; status: string }
export interface PayoutRow { payoutId: string; shopId: string; netAmount: number; status: string }

@Injectable({ providedIn: 'root' })
export class PortalApi {
  private readonly http = inject(HttpClient);
  private readonly account = '/api/account';
  private readonly admin = '/api/admin/portal';

  history() { return this.http.get<BookingRow[]>(this.account + '/me/history'); }
  pets() { return this.http.get<Pet[]>(this.account + '/me/pets'); }
  savePet(id: string, pet: Pick<Pet, 'name' | 'species'>) {
    const path = this.account + '/me/pets';
    return id ? this.http.put<Pet>(path + '/' + encodeURIComponent(id), pet) : this.http.post<Pet>(path, pet);
  }
  closure() { return this.http.get<Closure>(this.account + '/me/closure'); }
  requestClosure() { return this.http.post<Closure>(this.account + '/me/closure', {}); }
  shopPayouts() { return this.http.get<ShopTransfer[]>(this.account + '/me/shop-payouts'); }
  shop() { return this.http.get<ShopDetails | null>(this.account + '/me/shop'); }
  saveShop(details: ShopDetails) { return this.http.put<ShopDetails>(this.account + '/me/shop', details); }
  verification() { return this.http.get<Verification>(this.account + '/me/verification'); }
  verify(registrationNumber: string, signatory: string, files: File[]) {
    const data = new FormData();
    data.append('registrationNumber', registrationNumber);
    data.append('signatory', signatory);
    files.forEach(file => data.append('files', file));
    return this.http.post<void>(this.account + '/me/verification', data);
  }
  disputes() { return this.http.get<Dispute[]>(this.account + '/disputes'); }
  createDispute(data: FormData) { return this.http.post<void>(this.account + '/disputes', data); }
  respond(id: string, data: FormData) { return this.http.post<void>(this.account + '/disputes/' + encodeURIComponent(id) + '/response', data); }
  caseDocument(id: string, file: string) { return this.account + '/disputes/' + encodeURIComponent(id) + '/documents/' + encodeURIComponent(file); }
  myReviews() { return this.http.get<Review[]>(this.account + '/reviews'); }
  saveReview(id: string, input: { rating: number; content: string }) {
    return this.http.post<Review>(this.account + '/reviews/' + encodeURIComponent(id), input);
  }
  reportReview(id: string, reason: string) {
    return this.http.post<void>(this.account + '/reviews/' + encodeURIComponent(id) + '/report', { reason });
  }
  platformStatus() { return this.http.get<{ maintenance: boolean }>(this.account + '/platform-status'); }
  publicAnnouncements() { return this.http.get<Announcement[]>(this.account + '/announcements'); }
  revokeSessions() { return this.http.post<void>(this.account + '/me/sessions/revoke', {}); }
  staffPermissions() { return this.http.get<string[]>(this.account + '/me/staff-permissions'); }

  overview() { return this.http.get<Overview>(this.admin + '/overview'); }
  transactions(q = '') { return this.http.get<BookingRow[]>(this.admin + '/transactions', { params: { q } }); }
  payouts() { return this.http.get<PayoutRow[]>(this.admin + '/payouts'); }
  verifications() { return this.http.get<Verification[]>(this.admin + '/verifications'); }
  verificationDocument(id: string, file: string) { return this.admin + '/verifications/' + encodeURIComponent(id) + '/documents/' + encodeURIComponent(file); }
  incidents() { return this.http.get<Incident[]>(this.admin + '/incidents'); }
  reviews() { return this.http.get<ReviewReport[]>(this.admin + '/reviews'); }
  action(area: 'verifications' | 'disputes' | 'incidents' | 'reviews', id: string, action: string, note = '', amount?: number) {
    return this.http.patch<void>(this.admin + '/' + area + '/' + encodeURIComponent(id), { action, note, amount });
  }
  closures() { return this.http.get<ClosureRequest[]>(this.admin + '/closures'); }
  decideClosure(id: string, action: 'APPROVE' | 'REJECT') {
    return this.http.patch<void>(this.admin + '/closures/' + encodeURIComponent(id), { action });
  }
  audit() { return this.http.get<Audit[]>(this.admin + '/audit'); }
  staff() { return this.http.get<Staff[]>(this.admin + '/staff'); }
  createStaff(input: { name: string; email: string; phone: string; password: string; active: boolean; permissions: string[] }) {
    return this.http.post<Staff>(this.admin + '/staff', input);
  }
  saveStaff(id: string, active: boolean, permissions: string[]) {
    return this.http.put<Staff>(this.admin + '/staff/' + encodeURIComponent(id), { active, permissions });
  }
  announcements() { return this.http.get<Announcement[]>(this.admin + '/announcements'); }
  publish(input: { title: string; content: string; audience: string; scheduledAt?: string }) {
    return this.http.post<Announcement>(this.admin + '/announcements', input);
  }
  settings() { return this.http.get<Setting[]>(this.admin + '/settings'); }
  saveSetting(key: string, value: string, effectiveDate?: string) { return this.http.put<Setting>(this.admin + '/settings', { key, value, effectiveDate }); }
}
