import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

export type BookingStatus = 'PENDING' | 'CONFIRMED' | 'IN_SERVICE' | 'COMPLETED' | 'CANCELLED' | 'REJECTED';

export interface TimeSlot { id: string; shopId: string; serviceId: string; startAt: string; endAt: string; capacity: number; available: number; open: boolean; }
export interface RoomNight { id: string; shopId: string; roomTypeId: string; date: string; capacity: number; available: number; }
export interface BookingItem { petId: string; bookingType: 'grooming' | 'boarding'; serviceId?: string; timeSlotId?: string; roomTypeId?: string; checkIn?: string; checkOut?: string; startAt?: string; endAt?: string; unitPrice?: number; }
export interface StatusChange { fromStatus: BookingStatus | null; toStatus: BookingStatus; changedBy: string; reason?: string; changedAt: string; }
export interface Booking { id: string; userId: string; shopId: string; status: BookingStatus; totalPrice: number; note?: string; rejectReason?: string; cancelReason?: string; createdAt: string; items: BookingItem[]; history: StatusChange[]; }
export interface AppNotification { id: string; userId: string; bookingId: string; message: string; read: boolean; createdAt: string; }

// สีและข้อความของป้ายสถานะ (ตรงกับหน้า Style Guide ของทีม)
export const STATUS_UI: Record<BookingStatus, { label: string; bg: string }> = {
  PENDING: { label: 'รอยืนยัน', bg: '#F3D9A4' },
  CONFIRMED: { label: 'ยืนยันแล้ว', bg: '#CFE3C5' },
  IN_SERVICE: { label: 'กำลังบริการ', bg: '#BFD9E6' },
  COMPLETED: { label: 'เสร็จสิ้น', bg: '#D9C6A6' },
  CANCELLED: { label: 'ยกเลิก', bg: '#E3CFC8' },
  REJECTED: { label: 'ถูกปฏิเสธ', bg: '#F0C4BA' },
};

// TODO: ข้อมูลชั่วคราว เปลี่ยนเป็นข้อมูลจริงเมื่อ S1 (ล็อกอิน), S3 (Pet Profile), S9 (ร้าน/บริการ) เสร็จ
export const DEMO = {
  userId: 'demo-user',
  shopId: 'shop1',
  services: [
    { id: 'svc-bath', name: 'อาบน้ำ', price: 300 },
    { id: 'svc-cut', name: 'ตัดขน', price: 450 },
  ],
  rooms: [
    { id: 'room-std', name: 'ห้องมาตรฐาน', pricePerNight: 400 },
    { id: 'room-vip', name: 'ห้อง VIP', pricePerNight: 700 },
  ],
  pets: [
    { id: 'pet1', name: 'โมจิ' },
    { id: 'pet2', name: 'ข้าวปั้น' },
  ],
};

export function fmtDate(iso: string): string {
  return new Date(iso).toLocaleString('th-TH', { dateStyle: 'medium', timeStyle: 'short' });
}

@Injectable({ providedIn: 'root' })
export class BookingApiService {
  private http = inject(HttpClient);

  slots(shopId: string, serviceId: string) {
    return this.http.get<TimeSlot[]>('/api/time-slots', { params: { shopId, serviceId } });
  }
  create(body: { userId: string; shopId: string; note?: string; items: BookingItem[] }) {
    return this.http.post<Booking>('/api/bookings', body);
  }
  mine(userId: string) {
    return this.http.get<Booking[]>('/api/bookings', { params: { userId } });
  }
  // body ตรงกับ BookingService.changeStatus: status, changedBy, reason
  changeStatus(id: string, status: BookingStatus, actorId: string, reason?: string) {
    return this.http.patch<Booking>(`/api/bookings/${id}/status`, { status, changedBy: actorId, reason });
  }
  roomAvailability(roomTypeId: string, checkIn: string, checkOut: string) {
    return this.http.get<RoomNight[]>('/api/room-availability', { params: { roomTypeId, checkIn, checkOut } });
  }
  createBoarding(body: { userId: string; shopId: string; note?: string; petId: string; roomTypeId: string; checkIn: string; checkOut: string; pricePerNight: number }) {
    return this.http.post<Booking>('/api/boarding-bookings', body);
  }
  notifications(userId: string) {
    return this.http.get<AppNotification[]>('/api/notifications', { params: { userId } });
  }
}
