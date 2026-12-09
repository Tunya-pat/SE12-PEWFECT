import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { DashboardSummary, DaySale } from '../../models/shop-admin.model';

/** S9 — API สรุปรายได้สำหรับ Dashboard */
@Injectable({ providedIn: 'root' })
export class DashboardApiService {
  private readonly http = inject(HttpClient);

  summary(days: number, shopId = '') {
    let params = new HttpParams().set('days', days);
    if (shopId) params = params.set('shopId', shopId);
    return this.http.get<DashboardSummary>('/api/dashboard/summary', { params });
  }

  /** รายการขายของวันเดียว (กดแท่งกราฟ) date รูปแบบ yyyy-MM-dd */
  day(date: string, shopId = '') {
    let params = new HttpParams().set('date', date);
    if (shopId) params = params.set('shopId', shopId);
    return this.http.get<DaySale[]>('/api/dashboard/day', { params });
  }
}
