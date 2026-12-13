import { Component, OnDestroy, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ChatService } from '../../core/api/chat.service';
import { ChatLiveService } from '../../core/api/chat-live.service';
import { CurrentUserService } from '../../core/current-user.service';
import { UiStateService } from '../../core/ui-state.service';
import { ChatBoxComponent } from '../../features/tracking/chat-box/chat-box.component';
import { ChatInboxItem, apiErrorMessage } from '../../models/tracking.model';

/** สำรองไว้เผื่อการเชื่อมต่อเรียลไทม์หลุด (ปกติรายการอัปเดตทันทีผ่าน ChatLiveService) */
const INBOX_POLL_MS = 15000;

/**
 * กล่องแชทรวมมุมขวาล่าง (แบบ Messenger) แสดงทุกหน้า
 * ปุ่มลอย → รายการห้องแชท (ชื่อร้าน/ลูกค้า ข้อความล่าสุด จำนวนยังไม่อ่าน) → หน้าต่างแชทของห้องนั้น
 */
@Component({
  selector: 'app-chat-dock',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, ChatBoxComponent],
  templateUrl: './chat-dock.component.html'
})
export class ChatDockComponent implements OnInit, OnDestroy {
  readonly current = inject(CurrentUserService);
  private readonly api = inject(ChatService);
  private readonly live = inject(ChatLiveService);
  private readonly liveSub = this.live.events.subscribe(() => this.refresh());
  private readonly ui = inject(UiStateService);
  /** ปุ่ม "แชท" ในหน้าติดตามสถานะ → เปิดหน้าต่างนี้ที่ห้องของการจองนั้น */
  private readonly openSub = this.live.openRoomRequests.subscribe(bookingId => this.openBooking(bookingId));
  private timer: ReturnType<typeof setInterval> | null = null;
  private lastUserId = '';

  open = false;
  inbox: ChatInboxItem[] = [];
  active: ChatInboxItem | null = null;
  search = '';
  error = '';

  get unreadTotal(): number { return this.inbox.reduce((sum, r) => sum + r.unreadCount, 0); }

  get filtered(): ChatInboxItem[] {
    const q = this.search.trim().toLowerCase();
    if (!q) return this.inbox;
    return this.inbox.filter(r => (r.title + ' ' + r.subtitle).toLowerCase().includes(q));
  }

  ngOnInit(): void {
    this.current.ensureLoaded().then(() => this.refresh(), () => { /* Backend ยังไม่เปิด: ไม่แสดงปุ่มแชท */ });
    this.timer = setInterval(() => this.refresh(), INBOX_POLL_MS);
  }

  ngOnDestroy(): void {
    if (this.timer) clearInterval(this.timer);
    this.liveSub.unsubscribe();
    this.openSub.unsubscribe();
  }

  openBooking(bookingId: string): void {
    const user = this.current.user();
    if (!user) return;
    this.api.inbox(user.id).subscribe({
      next: list => {
        this.inbox = list;
        const room = list.find(r => r.bookingId === bookingId);
        if (!room) {
          this.ui.notify('ห้องแชทจะเปิดเมื่อพนักงานเช็คอินสัตว์เลี้ยงเข้ารับบริการ');
          return;
        }
        this.active = room;
        this.open = true;
      },
      error: () => this.ui.notify('เปิดห้องแชทไม่สำเร็จ ลองใหม่อีกครั้ง')
    });
  }

  refresh(): void {
    const user = this.current.user();
    if (!user) return;
    if (user.id !== this.lastUserId) {
      // สลับผู้ใช้ตัวอย่าง → ห้องเดิมไม่ใช่ของคนนี้
      this.lastUserId = user.id;
      this.active = null;
      this.inbox = [];
      this.live.connect(user.id); // ต่อช่องทางเรียลไทม์ในนามผู้ใช้นี้
    }
    this.api.inbox(user.id).subscribe({
      next: list => {
        if (user.id !== this.current.user()?.id) return;
        this.inbox = list;
        this.error = '';
        if (this.active) this.active = list.find(r => r.roomId === this.active?.roomId) ?? this.active;
      },
      error: err => {
        // 404 = Backend ยังเป็นเวอร์ชันเก่าที่ไม่มี GET /api/chat-rooms (ต้องรีสตาร์ต mvn spring-boot:run)
        this.error = err?.status === 404
          ? 'โหลดรายการแชทไม่สำเร็จ — Backend ยังไม่มี API กล่องแชท ลองรีสตาร์ต Backend'
          : err?.status === 0 || err?.status >= 500
            ? 'โหลดรายการแชทไม่สำเร็จ — เชื่อมต่อ Backend ไม่ได้ ตรวจว่าเปิดอยู่ที่พอร์ต 8080'
            : apiErrorMessage(err, 'โหลดรายการแชทไม่สำเร็จ');
      }
    });
  }

  toggle(): void {
    this.open = !this.open;
    if (this.open) this.refresh();
  }

  openRoom(room: ChatInboxItem): void { this.active = room; }

  back(): void {
    this.active = null;
    this.refresh();
  }

  /** ย่อ: ซ่อนหน้าต่างแต่จำห้องที่เปิดไว้ กดปุ่มแชทอีกครั้งจะกลับมาห้องเดิม */
  minimize(): void { this.open = false; }

  close(): void {
    this.open = false;
    this.active = null;
  }

  initial(name: string): string { return name.replace(/^(ร้าน|คุณ)\s*/, '').trim().charAt(0) || '?'; }

  preview(room: ChatInboxItem): string {
    if (room.status === 'CLOSED') return 'ห้องแชทปิดแล้ว';
    if (!room.lastMessage) return 'ยังไม่มีข้อความ';
    return (room.lastFromMe ? 'คุณ: ' : '') + room.lastMessage;
  }

  shortTime(iso: string | null): string {
    if (!iso) return '';
    const d = new Date(iso);
    const now = new Date();
    if (d.toDateString() === now.toDateString()) return d.toLocaleTimeString('th-TH', { hour: '2-digit', minute: '2-digit' });
    const days = Math.floor((now.getTime() - d.getTime()) / 86_400_000);
    if (days < 7) return d.toLocaleDateString('th-TH', { weekday: 'short' });
    return d.toLocaleDateString('th-TH', { day: 'numeric', month: 'short' });
  }
}
