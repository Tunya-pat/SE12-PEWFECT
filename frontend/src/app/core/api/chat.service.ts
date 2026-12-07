import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { ChatInboxItem, ChatMessage, ChatRoom } from '../../models/tracking.model';

/** เรียก API ห้องแชทของรายการจอง (Chat_Room / Chat_Message) */
@Injectable({ providedIn: 'root' })
export class ChatService {
  private readonly http = inject(HttpClient);

  /** กล่องแชทรวม: ทุกห้องของผู้ใช้ เรียงจากข้อความล่าสุด */
  inbox(userId: string): Observable<ChatInboxItem[]> {
    return this.http.get<ChatInboxItem[]>('/api/chat-rooms', { params: { userId } });
  }

  room(bookingId: string): Observable<ChatRoom> {
    return this.http.get<ChatRoom>(`/api/bookings/${bookingId}/chat-room`);
  }

  messages(roomId: string, viewerId: string): Observable<ChatMessage[]> {
    return this.http.get<ChatMessage[]>(`/api/chat-rooms/${roomId}/messages`, { params: { viewerId } });
  }

  send(roomId: string, senderId: string, content: string): Observable<ChatMessage> {
    return this.http.post<ChatMessage>(`/api/chat-rooms/${roomId}/messages`, { senderId, content });
  }
}
