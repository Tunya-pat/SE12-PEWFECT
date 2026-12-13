import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import { Dispute, PortalApi } from '../../../core/api/portal-api.service';
import { apiError } from '../../../core/api/api-http';

@Component({
  imports: [CommonModule, FormsModule],
  templateUrl: './shop-disputes.component.html',
  styleUrl: './shop-disputes.component.css'
})
export class ShopDisputesComponent {
  readonly api = inject(PortalApi);
  cases: Dispute[] = [];
  selected?: Dispute;
  response = '';
  error = '';
  status = '';
  busy = false;

  ngOnInit(): void { this.load(); }

  load(): void {
    this.api.disputes().subscribe({
      next: rows => {
        this.cases = rows;
        this.selected = rows.find(row => row.caseData.id === this.selected?.caseData.id) ?? rows[0];
        this.response = this.selected?.details?.shopResponse ?? '';
      },
      error: error => this.error = apiError(error, 'โหลดข้อพิพาทไม่สำเร็จ')
    });
  }

  select(item: Dispute): void {
    this.selected = item;
    this.response = item.details?.shopResponse ?? '';
    this.error = this.status = '';
  }

  save(item: Dispute, input: HTMLInputElement): void {
    if (this.busy || !this.response.trim()) return;
    this.error = this.status = '';
    const data = new FormData();
    data.set('response', this.response);
    const files = Array.from(input.files ?? []);
    if (files.length > 5 || files.some(file => file.size > 5 * 1024 * 1024)) {
      this.error = 'แนบได้สูงสุด 5 ไฟล์ ขนาดไฟล์ละไม่เกิน 5 MB';
      return;
    }
    files.forEach(file => data.append('files', file));
    this.busy = true;
    this.api.respond(item.caseData.id, data).pipe(finalize(() => this.busy = false)).subscribe({
      next: () => { input.value = ''; this.status = 'บันทึกคำชี้แจงแล้ว'; this.load(); },
      error: error => this.error = apiError(error, 'บันทึกคำชี้แจงไม่สำเร็จ')
    });
  }
}
