import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { RoomType, ServiceOffering, Shop, ShopSummary } from '../../models/shop-admin.model';

/** S9 — API ร้านค้า บริการอาบน้ำ/ตัดขน และประเภทห้องฝากเลี้ยง */
@Injectable({ providedIn: 'root' })
export class ShopApiService {
  private readonly http = inject(HttpClient);

  shops(q = '') {
    let params = new HttpParams();
    if (q.trim()) params = params.set('q', q.trim());
    return this.http.get<Shop[]>('/api/s9/shops', { params });
  }
  /** รายการร้านสำหรับลูกค้า (รวมสรุปบริการ ห้อง สินค้า มาให้ในคำขอเดียว) */
  directory(q = '') {
    let params = new HttpParams();
    if (q.trim()) params = params.set('q', q.trim());
    return this.http.get<ShopSummary[]>('/api/s9/shops/directory', { params });
  }
  shop(id: string) { return this.http.get<Shop>(`/api/s9/shops/${id}`); }
  createShop(body: Shop) { return this.http.post<Shop>('/api/s9/shops', body); }
  updateShop(id: string, body: Shop) { return this.http.put<Shop>(`/api/s9/shops/${id}`, body); }
  deleteShop(id: string) { return this.http.delete<void>(`/api/s9/shops/${id}`); }

  services(shopId: string, activeOnly = false) {
    return this.http.get<ServiceOffering[]>(`/api/shops/${shopId}/services`, { params: { activeOnly } });
  }
  createService(shopId: string, body: ServiceOffering) {
    return this.http.post<ServiceOffering>(`/api/shops/${shopId}/services`, body);
  }
  updateService(shopId: string, id: string, body: ServiceOffering) {
    return this.http.put<ServiceOffering>(`/api/shops/${shopId}/services/${id}`, body);
  }
  deleteService(shopId: string, id: string) {
    return this.http.delete<void>(`/api/shops/${shopId}/services/${id}`);
  }

  roomTypes(shopId: string, activeOnly = false) {
    return this.http.get<RoomType[]>(`/api/shops/${shopId}/room-types`, { params: { activeOnly } });
  }
  createRoomType(shopId: string, body: RoomType) {
    return this.http.post<RoomType>(`/api/shops/${shopId}/room-types`, body);
  }
  updateRoomType(shopId: string, id: string, body: RoomType) {
    return this.http.put<RoomType>(`/api/shops/${shopId}/room-types/${id}`, body);
  }
  deleteRoomType(shopId: string, id: string) {
    return this.http.delete<void>(`/api/shops/${shopId}/room-types/${id}`);
  }
}
