import { CommonModule } from '@angular/common';
import { Component, DestroyRef, inject, Input, OnChanges, output } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { finalize, Observable } from 'rxjs';
import { apiError } from '../../core/api/api-http';
import { Faq, FaqInput, Message, SupportApi, Ticket, TicketStatus, TicketUpdate, ticketStatusLabels } from '../../core/api/support-api.service';

@Component({
  selector: 'app-admin-support', standalone: true, imports: [CommonModule, FormsModule],
  templateUrl: './admin-support.component.html', styleUrl: './admin-pages.component.css'
})
export class AdminSupportComponent implements OnChanges {
  private readonly api = inject(SupportApi);
  private readonly destroyRef = inject(DestroyRef);
  @Input({ required: true }) mode: 'tickets' | 'faq' = 'tickets';
  readonly notify = output<string>();
  readonly statusLabels = ticketStatusLabels;
  readonly statuses: TicketStatus[] = ['OPEN', 'IN_PROGRESS', 'RESOLVED'];
  readonly faqCategories = ['การจองและคิว', 'ชำระเงิน & คืนเงิน', 'บัญชีและร้านค้า', 'ความปลอดภัยสัตว์เลี้ยง'];
  tickets: Ticket[] = [];
  faqs: Faq[] = [];
  selected?: Ticket;
  ticketForm: TicketUpdate = { status: 'OPEN', priority: 'NORMAL', assignToMe: false };
  messages: Message[] = [];
  internal = false;
  reply = '';
  query = '';
  faqFilter = '';
  faqId?: string;
  faqForm: FaqInput = this.emptyFaq();
  loading = false;
  loadingMessages = false;
  saving = false;
  loadError = '';
  messageError = '';

  ngOnChanges(): void { this.load(); }

  get filteredTickets() {
    const query = this.query.trim().toLowerCase();
    return this.tickets.filter(ticket => `${ticket.id} ${ticket.subject} ${ticket.category}`.toLowerCase().includes(query));
  }
  get filteredFaqs() { return this.faqs.filter(faq => !this.faqFilter || faq.category === this.faqFilter); }
  get categories() { return [...new Set([...this.faqCategories, ...this.faqs.map(faq => faq.category)])]; }
  get visibleMessages() { return this.messages.filter(message => message.internal === this.internal); }

  count(status: TicketStatus) { return this.tickets.filter(ticket => ticket.status === status).length; }

  load(): void {
    this.loadError = '';
    this.loading = true;
    if (this.mode === 'faq') this.loadList(this.api.faqs(true), faqs => this.faqs = faqs);
    else this.loadList(this.api.tickets(true), tickets => {
      this.tickets = tickets;
      if (!this.selected && tickets.length) this.select(tickets[0]);
    });
  }

  select(ticket: Ticket): void {
    this.selected = ticket;
    this.ticketForm = { status: ticket.status, priority: ticket.priority, assignToMe: false };
    this.messages = [];
    this.reply = '';
    this.internal = false;
    this.loadMessages();
  }

  loadMessages(): void {
    const id = this.selected?.id;
    if (!id) return;
    this.loadingMessages = true;
    this.messageError = '';
    this.api.messages(id, true).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: messages => {
        if (this.selected?.id !== id) return;
        this.messages = messages;
        this.loadingMessages = false;
      },
      error: error => {
        if (this.selected?.id !== id) return;
        this.messageError = apiError(error, 'โหลดข้อความไม่สำเร็จ');
        this.loadingMessages = false;
      }
    });
  }

  updateTicket(): void {
    const ticket = this.selected;
    if (!ticket) return;
    this.save(this.api.update(ticket.id, this.ticketForm), updated => {
      this.tickets = this.tickets.map(item => item.id === updated.id ? updated : item);
      if (this.selected?.id === updated.id) {
        this.selected = updated;
        this.ticketForm = { status: updated.status, priority: updated.priority, assignToMe: false };
      }
      this.notify.emit('บันทึกสถานะ Ticket แล้ว');
    });
  }

  send(): void {
    const id = this.selected?.id;
    const text = this.reply.trim();
    if (!id || !text) return;
    this.save(this.api.send(id, text, true, this.internal), message => {
      if (this.selected?.id !== id) return;
      this.messages = [...this.messages, message];
      this.reply = '';
    });
  }

  editFaq(faq: Faq): void {
    this.faqId = faq.id;
    this.faqForm = { question: faq.question, answer: faq.answer, category: faq.category };
  }

  resetFaq(): void {
    this.faqId = undefined;
    this.faqForm = this.emptyFaq();
  }

  publish(): void {
    this.save(this.api.publish(this.faqForm, this.faqId), faq => {
      this.faqs = [faq, ...this.faqs.filter(item => item.id !== faq.id)];
      this.resetFaq();
      this.notify.emit('บันทึกและเผยแพร่ FAQ แล้ว');
    });
  }

  private emptyFaq(): FaqInput { return { question: '', answer: '', category: this.faqCategories[0] }; }

  private loadList<T>(request: Observable<T>, done: (value: T) => void): void {
    request.pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.loading = false)).subscribe({
      next: done, error: error => this.loadError = apiError(error, 'โหลดข้อมูลไม่สำเร็จ')
    });
  }

  private save<T>(request: Observable<T>, done: (value: T) => void): void {
    if (this.saving) return;
    this.saving = true;
    request.pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.saving = false)).subscribe({
      next: done, error: error => this.notify.emit(apiError(error, 'บันทึกข้อมูลไม่สำเร็จ'))
    });
  }
}
