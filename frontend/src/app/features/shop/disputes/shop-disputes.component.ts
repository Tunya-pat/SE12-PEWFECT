import { Component, computed, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

type CaseType = 'dispute' | 'incident';
type CaseFilter = CaseType | 'all';
type CaseStatus = 'รอร้านค้าชี้แจง' | 'ส่งคำชี้แจงแล้ว' | 'กำลังติดตามอาการ' | 'รอตรวจสอบ';

interface ShopCase {
  id: string;
  type: CaseType;
  title: string;
  customer: string;
  booking: string;
  payment?: string;
  detail: string;
  status: CaseStatus;
  response?: { note: string; evidenceType: string; filename: string };
}

const demoCases: ShopCase[] = [
  {
    id: 'DSP-2026-09', type: 'dispute', title: 'ข้อพิพาทการคืนเงินมัดจำ',
    customer: 'คุณธนา พิทักษ์สัตว์', booking: 'BK-261198', payment: 'PAY-88412',
    detail: 'ลูกค้าแจ้งยกเลิกคิวล่วงหน้า 26 ชั่วโมง และแนบภาพแชทเพื่อขอคืนเงินมัดจำ ฿510',
    status: 'รอร้านค้าชี้แจง'
  },
  {
    id: 'DSP-2026-10', type: 'dispute', title: 'การให้บริการไม่ตรงตามรายละเอียด',
    customer: 'คุณพิมพ์ชนก', booking: 'BK-261204',
    detail: 'ลูกค้าแจ้งว่ารายการบริการที่ได้รับต่างจากรายละเอียดในใบจอง',
    status: 'รอร้านค้าชี้แจง'
  },
  {
    id: 'INC-302', type: 'incident', title: 'ผิวหนังระคายเคืองหลังอาบน้ำ',
    customer: 'คุณสุภาวดี', booking: 'BK-261180',
    detail: 'ลูกค้าแจ้งอาการระคายเคืองหลังรับบริการ และขอให้ร้านติดตามอาการ',
    status: 'กำลังติดตามอาการ'
  }
];

@Component({
  selector: 'app-shop-disputes',
  imports: [FormsModule],
  templateUrl: './shop-disputes.component.html',
  styleUrl: './shop-disputes.component.css'
})
export class ShopDisputesComponent {
  readonly filters: { id: CaseFilter; label: string }[] = [
    { id: 'all', label: 'ทั้งหมด' },
    { id: 'dispute', label: 'ข้อพิพาท & คำร้องเรียน' },
    { id: 'incident', label: 'รายงานเหตุสัตว์เลี้ยง' }
  ];
  readonly evidenceTypes = ['บันทึกแชทและเวลาแจ้งยกเลิก', 'หลักฐานการจองหรือชำระเงิน', 'รูปภาพการให้บริการ', 'เอกสารอื่น ๆ'];
  readonly cases = signal(demoCases);
  readonly filter = signal<CaseFilter>('all');
  readonly searchTerm = signal('');
  readonly selectedId = signal(demoCases[0].id);
  readonly evidenceFilename = signal('');
  readonly pendingCount = computed(() => this.cases().filter(item => item.status === 'รอร้านค้าชี้แจง').length);
  readonly visibleCases = computed(() => {
    const term = this.searchTerm().trim().toLowerCase().replace(/^#/, '');
    const filter = this.filter();
    return this.cases().filter(item =>
      (filter === 'all' || item.type === filter) &&
      [item.id, item.title, item.customer, item.booking, item.payment].some(value => value?.toLowerCase().includes(term))
    );
  });
  readonly selected = computed(() => {
    const items = this.visibleCases();
    return items.find(item => item.id === this.selectedId()) ?? items.at(0);
  });

  query = '';
  note = '';
  evidenceType = this.evidenceTypes[0];
  showReport = false;
  reportTitle = '';
  reportBooking = '';
  reportDetail = '';
  message = '';

  count(filter: CaseFilter): number {
    return filter === 'all' ? this.cases().length : this.cases().filter(item => item.type === filter).length;
  }

  search(): void {
    this.changeList(() => this.searchTerm.set(this.query));
  }

  chooseFilter(filter: CaseFilter): void {
    this.changeList(() => this.filter.set(filter));
  }

  select(id: string): void {
    this.changeList(() => this.selectedId.set(id));
  }

  saveResponse(item: ShopCase, fileInput: HTMLInputElement): void {
    const note = this.note.trim();
    if (!note) return;
    const response = { note, evidenceType: this.evidenceType, filename: fileInput.files?.[0]?.name ?? '' };
    this.cases.update(items => items.map(row => row.id === item.id ? {
      ...row, response, status: row.type === 'dispute' ? 'ส่งคำชี้แจงแล้ว' : row.status
    } : row));
    this.note = '';
    fileInput.value = '';
    this.evidenceFilename.set('');
    this.message = 'บันทึกคำชี้แจงในหน้าเดโมแล้ว';
  }

  reportIncident(): void {
    const title = this.reportTitle.trim();
    const booking = this.reportBooking.trim().replace(/^#/, '');
    const detail = this.reportDetail.trim();
    if (!title || !booking || !detail) return;
    const id = 'INC-' + (302 + this.count('incident'));
    this.cases.update(items => [{ id, title, booking, detail, customer: 'ร้านค้าเป็นผู้แจ้ง',
      type: 'incident', status: 'รอตรวจสอบ' }, ...items]);
    this.query = this.reportTitle = this.reportBooking = this.reportDetail = '';
    this.searchTerm.set('');
    this.filter.set('incident');
    this.note = '';
    this.evidenceType = this.evidenceTypes[0];
    this.evidenceFilename.set('');
    this.selectedId.set(id);
    this.showReport = false;
    this.message = 'บันทึกรายงานเหตุในหน้าเดโมแล้ว';
  }

  private changeList(update: () => void): void {
    const previous = this.selected()?.id;
    update();
    if (previous !== this.selected()?.id) {
      this.note = '';
      this.evidenceType = this.evidenceTypes[0];
      this.evidenceFilename.set('');
    }
    this.message = '';
  }
}
