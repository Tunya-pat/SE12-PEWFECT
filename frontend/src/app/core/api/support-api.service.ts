import { HttpClient } from '@angular/common/http';
import { inject, Injectable, NgZone } from '@angular/core';
import { auditTime, merge, Observable, timer } from 'rxjs';

export type TicketStatus = 'OPEN' | 'IN_PROGRESS' | 'RESOLVED';
export type TicketPriority = 'NORMAL' | 'HIGH';

export const ticketStatusLabels: Record<TicketStatus, string> = {
  OPEN: 'เปิดใหม่', IN_PROGRESS: 'กำลังดำเนินการ', RESOLVED: 'เสร็จสิ้น'
};

export interface TicketInput {
  subject: string;
  description: string;
  bookingId: string;
  category: string;
}

export interface Ticket extends TicketInput {
  id: string;
  status: TicketStatus;
  priority: TicketPriority;
  assigned: boolean;
  updatedAt: string;
}

export interface TicketUpdate {
  status: TicketStatus;
  priority: TicketPriority;
  assignToMe: boolean;
}

export interface Message {
  id: string;
  text: string;
  own: boolean;
  internal: boolean;
  sentAt: string;
}

export interface FaqInput {
  category: string;
  question: string;
  answer: string;
}

export interface Faq extends FaqInput {
  id: string;
  status: string;
}

@Injectable({ providedIn: 'root' })
export class SupportApi {
  private readonly http = inject(HttpClient);
  private readonly zone = inject(NgZone);

  faqs(admin = false) { return this.http.get<Faq[]>(`${this.area(admin)}/faqs`); }
  tickets(admin = false) { return this.http.get<Ticket[]>(`${this.area(admin)}/tickets`); }
  ticketChanges(admin = false): Observable<unknown> {
    const events = new Observable<void>(observer => {
      const source = new EventSource(`${this.area(admin)}/tickets/events`);
      const refresh = () => this.zone.run(() => observer.next());
      source.addEventListener('ready', refresh);
      source.addEventListener('changed', refresh);
      return () => source.close();
    });
    // Periodic reconciliation also covers a missed event during reconnect.
    return merge(events, timer(15000, 15000)).pipe(auditTime(100));
  }
  create(input: TicketInput) { return this.http.post<Ticket>('/api/help/tickets', input); }
  messages(id: string, admin = false) { return this.http.get<Message[]>(`${this.ticketUrl(id, admin)}/messages`); }
  send(id: string, text: string, admin = false, internal = false) {
    return this.http.post<Message>(`${this.ticketUrl(id, admin)}/messages`, { text, internal });
  }
  update(id: string, input: TicketUpdate) { return this.http.patch<Ticket>(this.ticketUrl(id, true), input); }
  publish(input: FaqInput, id?: string) {
    const route = '/api/admin/faqs';
    return id ? this.http.put<Faq>(`${route}/${encodeURIComponent(id)}`, input) : this.http.post<Faq>(route, input);
  }

  private area(admin: boolean) { return admin ? '/api/admin' : '/api/help'; }
  private ticketUrl(id: string, admin: boolean) { return `${this.area(admin)}/tickets/${encodeURIComponent(id)}`; }
}
