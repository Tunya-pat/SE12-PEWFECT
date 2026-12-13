import { CommonModule } from '@angular/common';
import { Component, DestroyRef, inject, Input, OnChanges, output } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { finalize, Observable, Subscription, timeout } from 'rxjs';
import { apiError } from '../../core/api/api-http';
import { Faq, FaqInput, Message, SupportApi, Ticket, TicketStatus, TicketUpdate, ticketStatusLabels } from '../../core/api/support-api.service';

@Component({
  selector: 'app-admin-support', standalone: true, imports: [CommonModule, FormsModule],
  templateUrl: './admin-support.component.html', styleUrl: './admin-pages.component.css'
})
export class AdminSupportComponent implements OnChanges {
  private readonly api = inject(SupportApi);
  private readonly destroyRef = inject(DestroyRef);
  private updates?: Subscription;
  private messageRequest?: Subscription;
  private listRequest?: Subscription;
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

  ngOnChanges(): void {
    this.updates?.unsubscribe();
    this.messageRequest?.unsubscribe();
    this.load();
    if (this.mode === 'tickets') {
      this.updates = this.api.ticketChanges(true).pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => {
        this.load(false);
        this.loadMessages(false);
      });
    }
  }

  get filteredTickets() {
    const query = this.query.trim().toLowerCase();
    return this.tickets.filter(ticket => `${ticket.id} ${ticket.subject} ${ticket.category}`.toLowerCase().includes(query));
  }
  get filteredFaqs() { return this.faqs.filter(faq => !this.faqFilter || faq.category === this.faqFilter); }
  get categories() { return [...new Set([...this.faqCategories, ...this.faqs.map(faq => faq.category)])]; }
  get visibleMessages() { return this.messages.filter(message => message.internal === this.internal); }

  count(status: TicketStatus) { return this.tickets.filter(ticket => ticket.status === status).length; }

  load(showLoading = true): void {
    if (!showLoading && this.listRequest && !this.listRequest.closed) return;
    this.listRequest?.unsubscribe();
    if (showLoading) {
      this.loadError = '';
      this.loading = true;
    }
    if (this.mode === 'faq') this.loadList(this.api.faqs(true), faqs => this.faqs = faqs, showLoading);
    else this.loadList(this.api.tickets(true), tickets => {
      this.tickets = tickets;
      if (!this.selected && tickets.length) this.select(tickets[0]);
      const previous = this.selected;
      const updated = tickets.find(ticket => ticket.id === previous?.id);
      if (previous && updated) {
        if (this.ticketForm.status === previous.status) this.ticketForm.status = updated.status;
        if (this.ticketForm.priority === previous.priority) this.ticketForm.priority = updated.priority;
        this.selected = updated;
      }
    }, showLoading);
  }

  select(ticket: Ticket): void {
    if (this.selected?.id === ticket.id) return;
    this.selected = ticket;
    this.ticketForm = { status: ticket.status, priority: ticket.priority, assignToMe: false };
    this.messages = [];
    this.reply = '';
    this.internal = false;
    this.loadMessages();
  }

  trackMessage(_: number, message: Message): string { return message.id; }

  loadMessages(showLoading = true): void {
    const id = this.selected?.id;
    if (!id || this.mode !== 'tickets') return;
    this.messageRequest?.unsubscribe();
    if (showLoading) {
      this.loadingMessages = true;
      this.messageError = '';
    }
    this.messageRequest = this.api.messages(id, true).pipe(timeout(10000), takeUntilDestroyed(this.destroyRef),
      finalize(() => this.loadingMessages = false)).subscribe({
      next: messages => {
        if (this.selected?.id !== id) return;
        this.messages = messages;
        this.messageError = '';
      },
      error: error => {
        if (this.selected?.id !== id) return;
        if (showLoading || !this.messages.length) this.messageError = apiError(error, 'โหลดข้อความไม่สำเร็จ');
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
      this.load(false);
      this.notify.emit('บันทึกสถานะ Ticket แล้ว');
    });
  }

  send(): void {
    const id = this.selected?.id;
    const text = this.reply.trim();
    if (!id || !text) return;
    this.save(this.api.send(id, text, true, this.internal), message => {
      if (this.selected?.id !== id) return;
      if (!this.messages.some(item => item.id === message.id)) this.messages = [...this.messages, message];
      if (this.reply.trim() === text) this.reply = '';
      this.loadMessages(false);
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

  private loadList<T>(request: Observable<T>, done: (value: T) => void, showLoading: boolean): void {
    this.listRequest = request.pipe(timeout(10000), takeUntilDestroyed(this.destroyRef), finalize(() => this.loading = false)).subscribe({
      next: value => { this.loadError = ''; done(value); },
      error: error => {
        if (showLoading || !this.tickets.length) this.loadError = apiError(error, 'โหลดข้อมูลไม่สำเร็จ');
      }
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
