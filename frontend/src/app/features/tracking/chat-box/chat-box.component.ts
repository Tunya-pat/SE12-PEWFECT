import { Component, ElementRef, Input, OnChanges, OnDestroy, SimpleChanges, ViewChild, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ChatService } from '../../../core/api/chat.service';
import { BookingSummary, ChatMessage, ChatRoom, PlaceholderUser, apiErrorMessage, isVideo } from '../../../models/tracking.model';
import { MediaViewerComponent } from '../media-viewer/media-viewer.component';

const POLL_MS = 4000;
/** ถ้าอยู่ห่างจากล่างสุดไม่เกินเท่านี้ (px) ถือว่ากำลังดูข้อความล่าสุดอยู่ */
const NEAR_BOTTOM_PX = 80;

/**
 * U4 Send Chat Message — ห้องแชทของรายการจอง
 * ดึงข้อความใหม่ทุก 4 วินาที (polling) แทน WebSocket เพื่อไม่ต้องเพิ่ม dependency
 */
@Component({ selector: 'app-chat-box', standalone: true, imports: [CommonModule, FormsModule, MediaViewerComponent], templateUrl: './chat-box.component.html' })
export class ChatBoxComponent implements OnChanges, OnDestroy {
  @Input({ required: true }) booking!: BookingSummary;
  @Input({ required: true }) user!: PlaceholderUser;
  @ViewChild('scroller') scroller?: ElementRef<HTMLElement>;

  private readonly api = inject(ChatService);
  private timer: ReturnType<typeof setInterval> | null = null;
  readonly isVideo = isVideo;

  room: ChatRoom | null = null;
  messages: ChatMessage[] = [];
  notice = '';
  draft = '';
  sending = false;
  error = '';
  /** มีข้อความใหม่เข้ามาตอนที่ผู้ใช้เลื่อนขึ้นไปอ่านข้อความเก่าอยู่ */
  hasNewBelow = false;
  viewingUrl: string | null = null;
  private stickToBottom = true;

  ngOnChanges(changes: SimpleChanges): void {
    const prev = changes['booking']?.previousValue as BookingSummary | undefined;
    const bookingChanged = changes['booking'] && prev?.bookingId !== this.booking.bookingId;
    if (bookingChanged || changes['user']) {
      this.stop();
      this.room = null;
      this.messages = [];
      this.error = '';
      this.hasNewBelow = false;
      this.stickToBottom = true;
      this.refresh();
      this.timer = setInterval(() => this.refresh(), POLL_MS);
    } else if (changes['booking']) {
      this.refresh(); // สถานะเปลี่ยน (เช่นเช็คอิน/เสร็จสิ้น) ให้ดึงห้องใหม่ทันที
    }
  }

  ngOnDestroy(): void { this.stop(); }

  isMine(m: ChatMessage): boolean { return m.senderId === this.user.id; }

  get canSend(): boolean { return !!this.room && this.room.status !== 'CLOSED'; }

  send(): void {
    const text = this.draft.trim();
    if (!text || !this.room || this.sending) return;
    this.sending = true;
    this.error = '';
    this.api.send(this.room.id, this.user.id, text).subscribe({
      next: msg => { this.sending = false; this.draft = ''; this.messages = [...this.messages, msg]; this.scrollToEnd(); },
      error: err => { this.sending = false; this.error = apiErrorMessage(err); }
    });
  }

  private refresh(): void {
    const bookingId = this.booking.bookingId;
    this.api.room(bookingId).subscribe({
      next: room => {
        if (bookingId !== this.booking.bookingId) return;
        this.room = room;
        this.notice = '';
        if (room.status === 'CLOSED') { this.messages = []; return; }
        this.api.messages(room.id, this.user.id).subscribe(list => {
          if (bookingId !== this.booking.bookingId) return;
          const grew = list.length > this.messages.length;
          this.messages = list;
          if (!grew) return;
          // เปิดมาครั้งแรกหรือกำลังดูข้อความล่าสุดอยู่ → เลื่อนลงล่างสุด
          // ถ้าเลื่อนขึ้นไปอ่านข้อความเก่าอยู่ → ไม่ดึงลง แต่ขึ้นปุ่ม "ข้อความใหม่"
          if (this.stickToBottom) this.scrollToEnd();
          else this.hasNewBelow = true;
        });
      },
      error: err => { this.room = null; this.messages = []; this.notice = apiErrorMessage(err); }
    });
  }

  /** เรียกทุกครั้งที่ผู้ใช้เลื่อนกล่องแชท */
  onScroll(): void {
    const el = this.scroller?.nativeElement;
    if (!el) return;
    this.stickToBottom = el.scrollHeight - el.scrollTop - el.clientHeight <= NEAR_BOTTOM_PX;
    if (this.stickToBottom) this.hasNewBelow = false;
  }

  scrollToEnd(): void {
    this.stickToBottom = true;
    this.hasNewBelow = false;
    // รอให้ Angular วาดข้อความใหม่เสร็จก่อน แล้วค่อยเลื่อนลงล่างสุด
    setTimeout(() => requestAnimationFrame(() => {
      const el = this.scroller?.nativeElement;
      if (el) el.scrollTop = el.scrollHeight;
    }));
  }

  private stop(): void {
    if (this.timer) clearInterval(this.timer);
    this.timer = null;
  }
}
