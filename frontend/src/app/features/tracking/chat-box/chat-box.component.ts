import { Component, ElementRef, EventEmitter, Input, OnChanges, OnDestroy, Output, SimpleChanges, ViewChild, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ChatService } from '../../../core/api/chat.service';
import { ChatLiveService } from '../../../core/api/chat-live.service';
import { ChatMessage, ChatRoom, PlaceholderUser, apiErrorMessage, isVideo } from '../../../models/tracking.model';
import { MediaViewerComponent } from '../media-viewer/media-viewer.component';

/** สำรองไว้เผื่อการเชื่อมต่อเรียลไทม์หลุด (ปกติข้อความเข้าทันทีผ่าน ChatLiveService) */
const POLL_MS = 15000;
const MEDIA_EXTENSIONS = ['jpg', 'jpeg', 'png', 'mp4'];
const MAX_MEDIA_MB = 20;
/** ถ้าอยู่ห่างจากล่างสุดไม่เกินเท่านี้ (px) ถือว่ากำลังดูข้อความล่าสุดอยู่ */
const NEAR_BOTTOM_PX = 80;
/** ข้อความห่างกันเกินเท่านี้ ให้ขึ้นเส้นวันเวลาคั่น (แบบ Messenger) */
const TIME_GAP_MS = 30 * 60 * 1000;

/** ข้อความในหน้าจอ: ข้อความจาก Backend + ข้อความที่เพิ่งกดส่ง (ยังรอ Backend ตอบ) */
export type ChatViewMessage = ChatMessage & { localState?: 'sending' | 'failed' };

/**
 * U4 Send Chat Message — ห้องแชทของรายการจอง
 * ใช้ 2 ที่: การ์ดในหน้าติดตามสถานะ และหน้าต่างแชทมุมขวาล่าง (compact)
 * ข้อความใหม่เข้าทันทีผ่าน Server-Sent Events (ChatLiveService) และส่งรูป/วิดีโอได้
 */
@Component({ selector: 'app-chat-box', standalone: true, imports: [CommonModule, FormsModule, MediaViewerComponent], templateUrl: './chat-box.component.html' })
export class ChatBoxComponent implements OnChanges, OnDestroy {
  @Input({ required: true }) bookingId!: string;
  @Input({ required: true }) user!: PlaceholderUser;
  /** เปลี่ยนค่านี้เมื่อสถานะการจองเปลี่ยน เพื่อให้ดึงสถานะห้องใหม่ทันที */
  @Input() statusKey = '';
  /** true = ใช้ในหน้าต่างแชทมุมขวาล่าง (ไม่มีหัวการ์ด) */
  @Input() compact = false;
  /** แจ้งเมื่อส่งหรืออ่านข้อความ เพื่อให้กล่องแชทรวมอัปเดตจำนวนยังไม่อ่าน */
  @Output() activity = new EventEmitter<void>();
  @ViewChild('scroller') scroller?: ElementRef<HTMLElement>;

  private readonly api = inject(ChatService);
  private readonly liveSub = inject(ChatLiveService).events.subscribe(roomId => {
    if (this.bookingId && (roomId === '*' || !this.room || roomId === this.room.id)) this.refresh();
  });
  @ViewChild('fileInput') fileInput?: ElementRef<HTMLInputElement>;
  /** รูป/วิดีโอที่เลือกไว้ รอกดส่ง */
  pendingFile: File | null = null;
  pendingPreview: string | null = null;
  private timer: ReturnType<typeof setInterval> | null = null;
  readonly isVideo = isVideo;

  room: ChatRoom | null = null;
  messages: ChatViewMessage[] = [];
  notice = '';
  draft = '';
  sending = false;
  error = '';
  /** มีข้อความใหม่เข้ามาตอนที่ผู้ใช้เลื่อนขึ้นไปอ่านข้อความเก่าอยู่ */
  hasNewBelow = false;
  viewingUrl: string | null = null;
  private stickToBottom = true;

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['bookingId'] || changes['user']) {
      this.stop();
      this.room = null;
      this.messages = [];
      this.error = '';
      this.hasNewBelow = false;
      this.stickToBottom = true;
      this.refresh();
      this.timer = setInterval(() => this.refresh(), POLL_MS);
    } else if (changes['statusKey']) {
      this.refresh(); // สถานะเปลี่ยน (เช่นเช็คอิน/เสร็จสิ้น) ให้ดึงห้องใหม่ทันที
    }
  }

  ngOnDestroy(): void {
    this.stop();
    this.liveSub.unsubscribe();
    this.clearFile();
  }

  pickFile(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    const ext = file.name.split('.').pop()?.toLowerCase() ?? '';
    if (!MEDIA_EXTENSIONS.includes(ext)) { this.error = 'ส่งได้เฉพาะรูป JPG, PNG หรือวิดีโอ MP4'; return; }
    if (file.size > MAX_MEDIA_MB * 1024 * 1024) { this.error = `ไฟล์ใหญ่เกิน ${MAX_MEDIA_MB} MB`; return; }
    this.clearFile();
    this.error = '';
    this.pendingFile = file;
    this.pendingPreview = URL.createObjectURL(file);
  }

  clearFile(): void {
    if (this.pendingPreview) URL.revokeObjectURL(this.pendingPreview);
    this.pendingFile = null;
    this.pendingPreview = null;
  }

  /**
   * ผูกแต่ละข้อความกับ id เพื่อให้ Angular ใช้ของเดิมบนหน้าจอซ้ำตอนดึงข้อความใหม่ทุก 4 วินาที
   * (ถ้าไม่ผูก ทุกข้อความจะถูกวาดใหม่ วิดีโอที่กำลังเล่นจะหยุดและกล่องแชทเด้งขึ้นข้างบน)
   */
  trackMessage(_: number, m: ChatViewMessage): string { return m.id; }

  /** ข้อความระบบเก่าที่บันทึกไว้พร้อมอิโมจิ 📔 ให้แสดงโดยไม่มีอิโมจิ */
  displayText(m: ChatMessage): string {
    return m.senderType === 'SYSTEM' ? m.content.replace(/^📔\s*/u, '') : m.content;
  }

  isMine(m: ChatMessage): boolean { return m.senderId === this.user.id; }

  get canSend(): boolean { return !!this.room && this.room.status !== 'CLOSED'; }

  /** ขึ้นเส้นวันเวลาคั่นก่อนข้อความแรก และเมื่อห่างจากข้อความก่อนหน้าเกิน 30 นาที */
  showTimeSeparator(i: number): boolean {
    if (i === 0) return true;
    const prev = new Date(this.messages[i - 1].createdAt).getTime();
    return new Date(this.messages[i].createdAt).getTime() - prev > TIME_GAP_MS;
  }

  /** แสดงรูปโปรไฟล์ที่ข้อความสุดท้ายของแต่ละช่วงที่อีกฝ่ายพิมพ์ติดกัน (แบบ Messenger) */
  showAvatar(i: number): boolean {
    const m = this.messages[i];
    if (this.isMine(m) || m.senderType === 'SYSTEM') return false;
    const next = this.messages[i + 1];
    return !next || next.senderId !== m.senderId || this.showTimeSeparator(i + 1);
  }

  avatarOf(m: ChatMessage): string { return m.senderType === 'STAFF' ? '🏪' : '🐾'; }

  /** เวลาส่งใต้ข้อความ เช่น 17:33 */
  sentTime(iso: string): string {
    return new Date(iso).toLocaleTimeString('th-TH', { hour: '2-digit', minute: '2-digit' });
  }

  /** สถานะข้อความที่เราส่ง: กำลังส่ง → ส่งแล้ว → อ่านแล้ว (หรือส่งไม่สำเร็จ) */
  deliveryLabel(m: ChatViewMessage): string {
    if (m.localState === 'sending') return 'กำลังส่ง…';
    if (m.localState === 'failed') return 'ส่งไม่สำเร็จ';
    return m.isRead ? 'อ่านแล้ว ✓✓' : 'ส่งแล้ว ✓';
  }

  timeLabel(iso: string): string {
    const d = new Date(iso);
    const time = d.toLocaleTimeString('th-TH', { hour: '2-digit', minute: '2-digit' }) + ' น.';
    const today = new Date();
    if (d.toDateString() === today.toDateString()) return 'วันนี้ ' + time;
    const yesterday = new Date(today.getTime() - 86_400_000);
    if (d.toDateString() === yesterday.toDateString()) return 'เมื่อวาน ' + time;
    return d.toLocaleDateString('th-TH', { weekday: 'short', day: 'numeric', month: 'short' }) + ' ' + time;
  }

  send(): void {
    const text = this.draft.trim();
    const file = this.pendingFile;
    if ((!text && !file) || !this.room || this.sending) return;
    this.sending = true;
    this.error = '';
    // แสดงข้อความทันทีพร้อมสถานะ "กำลังส่ง…" แล้วค่อยแทนด้วยข้อความจริงเมื่อ Backend บันทึกแล้ว
    const temp: ChatViewMessage = {
      id: 'tmp-' + Date.now(), roomId: this.room.id, senderId: this.user.id,
      senderType: this.user.role === 'STAFF' ? 'STAFF' : 'CUSTOMER', messageType: file ? (isVideo(file.name) ? 'VIDEO' : 'IMAGE') : 'TEXT',
      content: text, mediaUrl: this.pendingPreview, isRead: false, createdAt: new Date().toISOString(), localState: 'sending'
    };
    this.draft = '';
    // ไม่ revoke รูปตัวอย่างตอนนี้ เพราะข้อความชั่วคราวยังใช้แสดงอยู่ระหว่างอัปโหลด
    this.pendingFile = null;
    this.pendingPreview = null;
    this.messages = [...this.messages, temp];
    this.scrollToEnd();
    const request = file ? this.api.sendMedia(this.room.id, this.user.id, file, text) : this.api.send(this.room.id, this.user.id, text);
    request.subscribe({
      next: msg => {
        this.sending = false;
        // แทนข้อความชั่วคราวด้วยข้อความจริง (ถ้าการดึงข้อความรอบล่าสุดได้ข้อความนี้มาแล้ว ไม่ต้องใส่ซ้ำ)
        const rest = this.messages.filter(m => m !== temp);
        this.messages = rest.some(m => m.id === msg.id) ? rest : [...rest, msg];
        this.activity.emit();
      },
      error: err => {
        this.sending = false;
        this.messages = this.messages.map(m => m === temp ? { ...temp, localState: 'failed' as const } : m);
        this.error = apiErrorMessage(err);
      }
    });
  }

  private refresh(): void {
    const bookingId = this.bookingId;
    this.api.room(bookingId).subscribe({
      next: room => {
        if (bookingId !== this.bookingId) return;
        this.room = room;
        this.notice = '';
        if (room.status === 'CLOSED') { this.messages = []; return; }
        const hadUnread = this.messages.some(m => !m.isRead && !this.isMine(m));
        this.api.messages(room.id, this.user.id).subscribe(list => {
          if (bookingId !== this.bookingId) return;
          // ข้อความที่ยังรอส่ง/ส่งไม่สำเร็จ เก็บไว้ท้ายรายการ ยกเว้นที่ Backend บันทึกแล้ว (มีในรายการที่ดึงมา)
          const pending = this.messages.filter(m => m.localState && !list.some(s =>
            s.senderId === m.senderId && s.content === m.content && s.messageType === m.messageType
            && new Date(s.createdAt).getTime() >= new Date(m.createdAt).getTime() - 5000));
          const confirmed = this.messages.length - pending.length;
          const grew = list.length > confirmed;
          const firstLoad = this.messages.length === 0;
          this.messages = [...list, ...pending];
          if (grew || hadUnread || firstLoad) this.activity.emit(); // เปิดอ่านแล้ว → จำนวนยังไม่อ่านเปลี่ยน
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
