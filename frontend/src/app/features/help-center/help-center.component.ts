import { CommonModule } from '@angular/common';
import { Component, DestroyRef, inject, Input, OnChanges, output } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { finalize, timeout } from 'rxjs';
import { apiError } from '../../core/api/api-http';
import { Faq, Message, SupportApi, Ticket, TicketInput, ticketStatusLabels } from '../../core/api/support-api.service';

@Component({
  selector: 'app-help-center', standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './help-center.component.html',
  styleUrl: './help-center.component.css'
})
export class HelpCenterComponent implements OnChanges {
  private readonly api = inject(SupportApi);
  private readonly destroyRef = inject(DestroyRef);
  private submittedDraft?: TicketInput;
  @Input() signedIn = false;
  @Input() sessionReady = true;
  @Input() customerReportsVisible = false;
  readonly openCustomerReport = output<void>();
  readonly notify = output<string>();
  readonly signInRequested = output<void>();
  readonly labels = ticketStatusLabels;
  readonly issueTypes = ['สอบถามทั่วไป / ปัญหาการใช้งาน', 'การจองและคิว', 'ชำระเงิน & คืนเงิน'];
  tickets: Ticket[] = [];
  faqs: Faq[] = [];
  current?: Ticket;
  messages: Message[] = [];
  loadingTickets = false;
  loadingFaqs = true;
  loadingMessages = false;
  ticketError = '';
  faqError = '';
  messageError = '';
  submitting = false;
  sending = false;
  chatQuery = '';
  draft = '';
  query = '';
  category = '';
  expanded = '';
  issueType = this.issueTypes[0];
  subject = '';
  booking = '';
  description = '';

  constructor() { this.loadFaqs(); }

  ngOnChanges(): void {
    if (this.signedIn) this.loadTickets();
    else {
      this.tickets = [];
      this.current = undefined;
      this.messages = [];
    }
  }

  get categories() { return [...new Set(this.faqs.map(faq => faq.category))]; }
  get results() {
    const query = this.query.trim().toLowerCase();
    return this.faqs.filter(faq => (!this.category || faq.category === this.category) &&
      `${faq.question} ${faq.answer}`.toLowerCase().includes(query));
  }
  get matches() {
    const query = this.chatQuery.trim().toLowerCase();
    return this.tickets.filter(ticket => `${ticket.id} ${ticket.subject}`.toLowerCase().includes(query));
  }

  loadFaqs(): void {
    this.loadingFaqs = true;
    this.faqError = '';
    this.api.faqs().pipe(
      timeout(10000),
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.loadingFaqs = false)
    ).subscribe({
      next: faqs => this.faqs = faqs,
      error: error => this.faqError = apiError(error, 'โหลด FAQ ไม่สำเร็จ')
    });
  }

  loadTickets(): void {
    this.loadingTickets = true;
    this.ticketError = '';
    const knownIds = new Set(this.tickets.map(ticket => ticket.id));
    this.api.tickets().pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.loadingTickets = false)).subscribe({
      next: tickets => {
        if (!this.signedIn) return;
        const fetchedIds = new Set(tickets.map(ticket => ticket.id));
        const createdWhileLoading = this.tickets.filter(ticket => !knownIds.has(ticket.id) && !fetchedIds.has(ticket.id));
        this.tickets = [...createdWhileLoading, ...tickets];
        if (this.current) this.current = tickets.find(item => item.id === this.current?.id) ?? this.current;
      },
      error: error => this.ticketError = apiError(error, 'โหลด Ticket ไม่สำเร็จ')
    });
  }

  openTicketForm(): void {
    this.current = undefined;
    requestAnimationFrame(() => document.getElementById('new-support-ticket')?.scrollIntoView({ behavior: 'smooth' }));
  }

  openChat(ticket: Ticket): void {
    this.current = ticket;
    this.messages = [];
    this.draft = '';
    this.refreshChat();
  }

  refreshChat(): void {
    const ticket = this.current;
    if (!ticket) return;
    this.loadingMessages = true;
    this.messageError = '';
    this.loadTickets();
    this.api.messages(ticket.id).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: messages => {
        if (this.current?.id !== ticket.id) return;
        this.messages = messages;
        this.loadingMessages = false;
      },
      error: error => {
        if (this.current?.id !== ticket.id) return;
        this.messageError = apiError(error, 'โหลดข้อความไม่สำเร็จ');
        this.loadingMessages = false;
      }
    });
  }

  sendMessage(): void {
    const ticket = this.current;
    const text = this.draft.trim();
    if (!ticket || !text || this.sending || this.loadingMessages || ticket.status === 'RESOLVED') return;
    this.sending = true;
    this.api.send(ticket.id, text).pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.sending = false)).subscribe({
      next: message => {
        if (this.current?.id !== ticket.id) return;
        this.messages = [...this.messages, message];
        this.draft = '';
      },
      error: error => this.notify.emit(apiError(error, 'ส่งข้อความไม่สำเร็จ'))
    });
  }

  private get ticketInput(): TicketInput {
    return {
      subject: this.subject.trim(),
      description: this.description.trim(),
      bookingId: this.booking.trim(),
      category: this.issueType
    };
  }

  get draftAlreadySent(): boolean {
    const sent = this.submittedDraft;
    if (!sent) return false;
    const draft = this.ticketInput;
    return sent.subject === draft.subject && sent.description === draft.description &&
      sent.bookingId === draft.bookingId && sent.category === draft.category;
  }

  submit(): void {
    if (!this.signedIn) return this.signInRequested.emit();
    if (this.submitting || this.draftAlreadySent) return;
    if (!this.subject.trim() || !this.description.trim()) return this.notify.emit('กรุณากรอกหัวข้อและรายละเอียด');
    const input = this.ticketInput;
    this.submitting = true;
    this.api.create(input)
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.submitting = false)).subscribe({
        next: ticket => {
          if (!this.signedIn) return;
          this.submittedDraft = input;
          this.tickets = [ticket, ...this.tickets.filter(item => item.id !== ticket.id)];
          this.notify.emit('ส่ง Ticket แล้ว');
        },
        error: error => this.notify.emit(apiError(error, 'ส่ง Ticket ไม่สำเร็จ'))
      });
  }
}
