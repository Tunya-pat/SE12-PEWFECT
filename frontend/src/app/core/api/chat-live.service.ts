import { Injectable, NgZone, OnDestroy, inject } from '@angular/core';
import { Subject } from 'rxjs';

/** roomId ของห้องที่เปลี่ยน หรือ '*' = เพิ่งต่อใหม่ ให้ทุกห้องดึงข้อมูลใหม่ (กันพลาดข้อความระหว่างหลุด) */
export type ChatLiveEvent = string;

/**
 * แชทเรียลไทม์: เปิดการเชื่อมต่อ Server-Sent Events 1 เส้นต่อผู้ใช้ (GET /api/chat-events)
 * Backend ส่งแค่ roomId เมื่อมีข้อความใหม่/ถูกอ่าน แล้วกล่องแชทค่อยดึงข้อความผ่าน API เดิมทันที
 * และส่ง bookingId (event "booking") เมื่อร้านอัปเดตสถานะบริการหรือโพสต์ไดอารี่ ให้หน้าติดตามสถานะดึงข้อมูลใหม่เอง
 * ถ้าเชื่อมต่อไม่ได้ เบราว์เซอร์จะลองต่อใหม่เอง และกล่องแชทยังมี polling ช้า ๆ สำรองไว้
 */
@Injectable({ providedIn: 'root' })
export class ChatLiveService implements OnDestroy {
  private readonly zone = inject(NgZone);
  private source: EventSource | null = null;
  private userId = '';
  readonly events = new Subject<ChatLiveEvent>();
  /** bookingId ที่สถานะบริการ/ไดอารี่เพิ่งเปลี่ยน หรือ '*' = เพิ่งต่อใหม่ ให้ดึงข้อมูลใหม่ทั้งหมด */
  readonly bookingEvents = new Subject<string>();
  /** ขอให้กล่องแชทมุมขวาล่างเปิดห้องของการจองนี้ (ปุ่ม "แชท" ในหน้าติดตามสถานะ) */
  readonly openRoomRequests = new Subject<string>();

  /** เชื่อมต่อในนามผู้ใช้นี้ (ถ้าต่ออยู่แล้วด้วยผู้ใช้เดิม ไม่ต้องต่อใหม่) */
  connect(userId: string): void {
    if (typeof EventSource === 'undefined' || (this.source && this.userId === userId)) return;
    this.disconnect();
    this.userId = userId;
    const source = new EventSource(`/api/chat-events?userId=${encodeURIComponent(userId)}`);
    source.addEventListener('ready', () => this.zone.run(() => { this.events.next('*'); this.bookingEvents.next('*'); }));
    source.addEventListener('booking', e => this.zone.run(() => this.bookingEvents.next((e as MessageEvent<string>).data)));
    source.addEventListener('room', e => this.zone.run(() => this.events.next((e as MessageEvent<string>).data)));
    this.source = source;
  }

  disconnect(): void {
    this.source?.close();
    this.source = null;
    this.userId = '';
  }

  ngOnDestroy(): void { this.disconnect(); }
}
