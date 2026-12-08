import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { FAQS } from '../../models/site.model';
import { UiStateService } from '../../core/ui-state.service';

@Component({ selector: 'app-help', standalone: true, imports: [CommonModule, FormsModule], templateUrl: './help.component.html' })
export class HelpComponent {
  private readonly ui = inject(UiStateService);
  readonly faqs = FAQS;
  question = '';
  expandedFaq = -1;
  sendQuestion(): void {
    if (!this.question.trim()) return;
    this.question = '';
    this.ui.notify('รับข้อความในหน้าต้นแบบแล้ว — ยังไม่ได้ส่งไปยังเจ้าหน้าที่');
  }
}
