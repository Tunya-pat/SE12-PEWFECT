import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { BookingSummary, PlaceholderUser, ServiceStatus, ServiceStatusLog } from '../../models/tracking.model';

/** เรียก API ติดตามสถานะบริการ (Service_Status_Log) */
@Injectable({ providedIn: 'root' })
export class TrackingService {
  private readonly http = inject(HttpClient);

  /** PLACEHOLDER — รายชื่อผู้ใช้ตัวอย่าง ใช้จนกว่าจะมีระบบ login */
  users(): Observable<PlaceholderUser[]> {
    return this.http.get<PlaceholderUser[]>('/api/placeholder/users');
  }

  bookings(filter: { customerId?: string; shopId?: string }): Observable<BookingSummary[]> {
    const params: Record<string, string> = {};
    if (filter.customerId) params['customerId'] = filter.customerId;
    if (filter.shopId) params['shopId'] = filter.shopId;
    return this.http.get<BookingSummary[]>('/api/tracking/bookings', { params });
  }

  booking(bookingId: string): Observable<BookingSummary> {
    return this.http.get<BookingSummary>(`/api/tracking/bookings/${bookingId}`);
  }

  statusLogs(bookingId: string): Observable<ServiceStatusLog[]> {
    return this.http.get<ServiceStatusLog[]>(`/api/bookings/${bookingId}/status-logs`);
  }

  updateStatus(bookingId: string, statusName: ServiceStatus): Observable<ServiceStatusLog> {
    return this.http.post<ServiceStatusLog>(`/api/bookings/${bookingId}/status-logs`, { statusName });
  }
}
