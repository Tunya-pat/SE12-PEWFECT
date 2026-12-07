import { CommonModule } from '@angular/common';
import { Component, EventEmitter, Input, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { historyTables } from './history';
import { AdminSupportComponent } from './admin-support.component';
import { AdminUsersComponent } from './admin-users.component';

interface RecordItem { id: string; title: string; meta: string; status?: string; reason?: string; priority?: string; assignee?: string; }
interface PetIncident extends RecordItem { pet: string; shop: string; timeline: string[] }

@Component({
  selector: 'app-admin-pages',
  standalone: true,
  imports: [CommonModule, FormsModule, AdminSupportComponent, AdminUsersComponent],
  templateUrl: './admin-pages.component.html',
  styleUrl: './admin-pages.component.css'
})
export class AdminPagesComponent {
  @Input({ required: true }) tab = '';
  @Output() navigate = new EventEmitter<string>();
  @Output() notify = new EventEmitter<string>();
  readonly historyTables = historyTables;
  historyFilter = '';
  private selectedStaffId = '';
  private recentHistory: Record<string, string[][]> = {};
  historyOptions: Record<string,string[]> = {
    'จัดการข้อพิพาท': ['คืนเงินมัดจำ','แบ่งจ่าย','ปฏิเสธคำร้อง'],
    'รายงานเหตุการณ์สัตว์เลี้ยง': ['ส่วนลด','ชดเชยค่ารักษา','ส่งรายงานภาพ','พักใช้งานอุปกรณ์']
  };
  get visibleHistory() {
    return [...(this.recentHistory[this.tab] ?? []), ...(this.historyTables[this.tab]?.rows ?? [])].filter(row => row.some(cell => cell.includes(this.historyFilter)));
  }
  modules = ['ภาพรวมระบบ (Analytics)','อนุมัติร้านค้า (Shops)','จัดการผู้ใช้งาน (Users)','สิทธิ์เจ้าหน้าที่ (RBAC)','Support Tickets','จัดการข้อพิพาท','รายงานเหตุการณ์สัตว์เลี้ยง','จัดการ FAQ','รีวิวที่ถูกรายงาน','การจองและธุรกรรม','ประกาศส่วนกลาง','ตั้งค่าระบบ (Platform)'];
  grants: Record<string, Set<string>> = {
    'STF-021': new Set([this.modules[4], this.modules[6], this.modules[7]]),
    'STF-024': new Set([this.modules[1], this.modules[2], this.modules[8]]),
    'STF-029': new Set([this.modules[4], this.modules[5], this.modules[9]]),
    'STF-001': new Set(this.modules)
  };
  get activeStaff() { return this.staff.filter(person => person.status === 'เปิดใช้งาน').length; }
  staffPermissionList(id: string): string { return Array.from(this.grants[id]).join(', '); }
  setGrant(id: string, permission: string, enabled: boolean): void {
    const permissions = this.grants[id];
    if (enabled) permissions.add(permission);
    else permissions.delete(permission);
  }
  saveStaff(): void {
    const person = this.staff[this.selected];
    person.meta = person.meta.split(' · ')[0] + ' · ' + this.grants[person.id].size + ' สิทธิ์';
    this.logs.unshift({id: new Date().toLocaleString('th-TH'), title: 'SuperAdmin · อัปเดตสิทธิ์ ' + person.title, meta: 'สิทธิ์เจ้าหน้าที่'});
    this.save('บันทึกสิทธิ์และประวัติการดำเนินการแล้ว');
  }
  staffPermissions = ['อัปเดตสถานะ & ไดอารีสัตว์เลี้ยง', 'ดูตารางคิวงานวันนี้', 'Support Tickets & แชทช่วยเหลือ', 'อนุมัติร้านค้า (Shops)', 'จัดการข้อพิพาท & รายงานเหตุ', 'ภาพรวมระบบ & Audit Logs'];
  ngOnChanges(): void {
    this.initialPermissionCount = 2;
    this.caseNote = this.decision = '';
    this.category = 'การจองและคิว';
    this.showPayoutSummary = this.searchedBooking = false;
    this.bookingLookup = '';
    this.historyFilter = '';
    this.selected = this.tab === 'สิทธิ์เจ้าหน้าที่' && this.selectedStaffId ? Math.max(0, this.staff.findIndex(person => person.id === this.selectedStaffId)) : 0;
    this.selectedStaffId = '';
    this.filter = 'ทั้งหมด';
    this.query = this.title = this.body = this.reply = this.scheduled = this.logActor = this.logCategory = '';
  }
  createStaff(form: HTMLFormElement): void {
    if (!form.reportValidity()) return;
    const data = new FormData(form);
    const id = 'STF-' + (Math.max(...this.staff.map(person => Number(person.id.slice(4)))) + 1).toString().padStart(3, '0');
    const title = String(data.get('staffName')).trim();
    this.grants[id] = new Set(data.getAll('permission').map(String));
    this.staff.push({id, title, meta: data.get('role') + ' · ' + data.getAll('permission').length + ' สิทธิ์', status: data.has('enabled') ? 'เปิดใช้งาน' : 'ปิดใช้งาน'});
    this.logs.unshift({id: new Date().toLocaleString('th-TH'), title: 'สร้างบัญชีเจ้าหน้าที่ ' + id, meta: title});
    this.navigate.emit('สิทธิ์เจ้าหน้าที่');
    this.notify.emit('สร้างบัญชีเจ้าหน้าที่ตัวอย่างแล้ว');
  }
  openStaffPermissions(person: RecordItem): void {
    this.selectedStaffId = person.id;
    this.navigate.emit('สิทธิ์เจ้าหน้าที่');
  }
  selected = 0;
  query = '';
  filter = 'ทั้งหมด';
  reply = '';
  title = '';
  body = '';
  category = 'การจองและคิว';
  audience = 'ผู้ใช้งานทุกบทบาท';
  logActor = '';
  logCategory = '';
  scheduled = '';
  announcements = [
    {title: 'อัปเดตนโยบายคุ้มครองข้อมูลส่วนบุคคล (PDPA v2.4)', audience: 'ผู้ใช้งานทุกบทบาท', status: 'Active'},
    {title: 'รอบโอนเงินร้านค้าประจำสัปดาห์', audience: 'เฉพาะร้านค้าพันธมิตร', status: 'Active'}
  ];
  get filteredBookings() {
    const query = this.query.trim().toLowerCase();
    return this.bookings.filter(row => (this.filter === 'ทั้งหมด' || this.filter === row.status) && (row.id + row.payment + row.title).toLowerCase().includes(query));
  }
  get pendingSlips() { return this.bookings.filter(row => row.status === 'รอตรวจสอบสลิป').length; }
  get filteredLogs() {
    return this.logs.filter(log => log.title.includes(this.logActor) && log.meta.includes(this.logCategory));
  }
  publish(): void {
    if (!this.title.trim() || !this.body.trim()) return this.save('กรุณากรอกหัวข้อและเนื้อหาประกาศ');
    this.announcements.unshift({title: this.title, audience: this.audience, status: this.scheduled && new Date(this.scheduled).getTime() > Date.now() ? 'ตั้งเวลาแล้ว' : 'Active'});
    this.title = this.body = this.scheduled = '';
    this.save('บันทึกประกาศตัวอย่างแล้ว');
  }
  commission = 10;
  cancelHours = 24;
  deposit = 30;
  payout = 'รายสัปดาห์ (ทุกวันจันทร์ 10:00 น.)';
  caseNote = '';
  decision = '';
  shopDocuments = ['ใบทะเบียนพาณิชย์ / เอกสาร DBD', 'บัตรประชาชนผู้มีอำนาจ', 'รูปถ่ายหน้าร้านและพื้นที่บริการ', 'ใบรับรองช่างหรือผู้ดูแลสัตว์เลี้ยง'];
  minPayout = 500;
  policyStart = '2026-12-10';
  shopVerificationRequired = true;
  maintenance = false;

  get pendingShops() { return this.shops.filter(shop => shop.status === 'รอตรวจสอบ').length; }
  get pendingDisputes() { return this.disputes.filter(dispute => dispute.status !== 'ตัดสินแล้ว').length; }
  get urgentIncidents() { return this.incidents.filter(incident => incident.meta === 'เร่งด่วน').length; }

  reviewShop(shop: RecordItem, status: string): void {
    const note = this.caseNote.trim();
    if (status !== 'อนุมัติแล้ว' && !note) {
      this.save('กรุณาระบุเหตุผลก่อนบันทึกผลตรวจ');
      return;
    }
    shop.status = status;
    this.logs.unshift({ id: this.timestamp(), title: 'SuperAdmin · ' + status + ' · ' + shop.title, meta: 'ร้านค้า · ' + note });
    this.caseNote = '';
    this.save('บันทึกผลการตรวจร้านค้าตัวอย่างแล้ว');
  }

  decideDispute(dispute: (typeof this.disputes)[number]): void {
    const note = this.caseNote.trim();
    if (!this.decision || !note) {
      this.save('กรุณาเลือกผลการพิจารณาและระบุเหตุผล');
      return;
    }
    dispute.status = 'ตัดสินแล้ว';
    this.addHistory([dispute.id + ' · ' + this.timestamp(), dispute.customer + ' ↔ ' + dispute.shop, dispute.title, this.decision + ' · ' + note, dispute.status]);
    this.decision = this.caseNote = '';
    this.save('บันทึกผลการพิจารณาข้อพิพาทตัวอย่างแล้ว');
  }

  updateIncident(incident: PetIncident, close: boolean): void {
    const note = this.caseNote.trim();
    if (!note) {
      this.save('กรุณากรอกบันทึกการติดตาม');
      return;
    }
    const time = this.timestamp();
    incident.timeline.push(time + ' · ' + note);
    if (close) {
      incident.meta = 'ปิดเคสแล้ว';
      this.addHistory([incident.id + ' · ' + time, incident.pet + ' · ' + incident.shop, incident.title, note, incident.meta]);
    }
    this.caseNote = '';
    this.save(close ? 'บันทึกผลและปิดเคสตัวอย่างแล้ว' : 'บันทึกการประสานสัตวแพทย์ตัวอย่างแล้ว');
  }

  private addHistory(row: string[]): void {
    this.recentHistory[this.tab] ??= [];
    this.recentHistory[this.tab].unshift(row);
  }

  private timestamp(): string {
    return new Date().toLocaleString('th-TH', { timeZone: 'Asia/Bangkok' });
  }

  initialPermissionCount = 2;
  adminOtherSessions = true;

  showPayoutSummary = false;
  bookingLookup = '';
  searchedBooking = false;
  get matchingTransactions() {
    const identifier = this.bookingLookup.trim().toUpperCase();
    return identifier ? this.bookings.filter(item => item.id.toUpperCase().includes(identifier) || item.payment.toUpperCase().includes(identifier)) : [];
  }
  get pendingReviews() {
    return this.reviews.filter(item => item.status === 'รอตรวจสอบ').length;
  }
  shops: RecordItem[] = [
    { id: 'SHP-2026-041', title: 'Fluffy Cloud Grooming (อารีย์)', meta: 'คุณวิภาวี สุขใจ · อาบน้ำ & ตัดขน', status: 'รอตรวจสอบ' },
    { id: 'SHP-2026-042', title: 'Meow Villa Boarding (ทองหล่อ)', meta: 'คุณณัฐพล วงศ์สวัสดิ์ · รับฝากเลี้ยงแมว', status: 'รอตรวจสอบ' },
    { id: 'SHP-2026-043', title: 'Happy Tails Spa (พระราม 9)', meta: 'คุณศศิธร เจริญรุ่ง · อาบน้ำ สปา & ฝากเลี้ยง', status: 'รอตรวจสอบ' }
  ];
  staff: RecordItem[] = [
    { id: 'STF-021', title: 'นภัทร วงศ์สุวรรณ', meta: 'เจ้าหน้าที่สนับสนุน · 3 สิทธิ์', status: 'เปิดใช้งาน' },
    { id: 'STF-024', title: 'ศิริพร วัฒนากูล', meta: 'ผู้ตรวจสอบร้านค้า · 3 สิทธิ์', status: 'เปิดใช้งาน' },
    { id: 'STF-029', title: 'ธนกฤต เมธา', meta: 'ผู้ดูแลข้อพิพาท · 3 สิทธิ์', status: 'เปิดใช้งาน' },
    { id: 'STF-001', title: 'SuperAdmin', meta: 'ผู้ดูแลระบบสูงสุด · ทุกสิทธิ์', status: 'เปิดใช้งาน' }
  ];
  incidents: PetIncident[] = [
    {
      id: '#INC-302', title: 'ผิวหนังระคายเคืองหลังอาบน้ำ', meta: 'กำลังติดตามอาการ', status: 'ระดับสูง',
      pet: 'น้องลาเต้ (ปอมเมอเรเนียน) • คุณสุภาวดี', shop: 'Cozy Pet Salon (เอกมัย) • #BK-261180',
      timeline: ['04 ธ.ค. 18:10 • ลูกค้าแจ้งพบผื่นแดงหลังรับน้องกลับ 3 ชม.', '04 ธ.ค. 18:35 • เจ้าหน้าที่ประสานคลินิกสัตว์เลี้ยง', '05 ธ.ค. 09:00 • สัตวแพทย์ยืนยันเป็นอาการแพ้แชมพูชั่วคราว']
    },
    {
      id: '#INC-305', title: 'สัตว์เลี้ยงมีอาการซึมไม่ทานอาหารระหว่างฝากเลี้ยง', meta: 'เร่งด่วน', status: 'วิกฤต',
      pet: 'น้องมะลิ • คุณปรียา', shop: 'Meow Villa Boarding', timeline: ['05 ธ.ค. 11:20 • ร้านค้าแจ้งอาการและประสานเจ้าของสัตว์เลี้ยง']
    },
    {
      id: '#INC-298', title: 'รอยขีดข่วนเล็กน้อยขณะตัดเล็บ', meta: 'ปิดเคสแล้ว', status: 'ปานกลาง',
      pet: 'น้องโมจิ (โกลเด้น)', shop: 'Paw & Bubbles Studio', timeline: ['02 ธ.ค. 15:20 • ทำแผลเบื้องต้นและแจ้งเจ้าของสัตว์เลี้ยง']
    }
  ];
  disputes = [
    { id: '#DSP-2026-09', title: 'ข้อพิพาทการคืนเงินมัดจำ (#BK-261198)', meta: '#BK-261198 · #PAY-88412 · ชำระเงินสำเร็จ', status: 'อยู่ระหว่างพิจารณา', customer: 'คุณธนา พิทักษ์สัตว์', shop: 'Happy Paws Hotel' },
    { id: '#DSP-2026-10', title: 'คำร้องเรียนการให้บริการไม่ตรงตามรายละเอียด', meta: 'รอหลักฐานเพิ่มเติมจากทั้งสองฝ่าย', status: 'รอพิจารณา', customer: 'คุณพิมพ์ชนก อารีย์', shop: 'Paw & Bubbles Studio' },
    { id: '#INC-302', title: 'ผิวหนังระคายเคืองหลังอาบน้ำ', meta: '#BK-261180 · รายงานเหตุหลังรับบริการ', status: 'กำลังติดตามอาการ', customer: 'คุณสุภาวดี', shop: 'Cozy Pet Salon (เอกมัย)' }
  ];
  reviews = [
  {
    "id": "#REV-902 • 1 / 5 ดาว",
    "title": "Happy Paws Hotel (ทองหล่อ)",
    "meta": "ผู้รีวิว: คุณธนา (USR-1042) • #BK-261198 (ยืนยันใช้บริการจริง)",
    "status": "รอตรวจสอบ",
    "reason": "ร้านค้ารายงาน: มีถ้อยคำหยาบคายและพาดพิงพนักงานรายบุคคล",
    "quote": "\"บริการแย่มาก พนักงานพูดจาไม่ดีและไม่ยอมคืนมัดจำตามที่แจ้งไว้\""
  },
  {
    "id": "#REV-905 • 2 / 5 ดาว",
    "title": "Paw & Bubbles Studio",
    "meta": "ผู้รีวิว: คุณอรอุมา (USR-1188) • #BK-261201 (ยืนยันใช้บริการจริง)",
    "status": "รอตรวจสอบ",
    "reason": "ร้านค้ารายงาน: แนบลิงก์โฆษณาร้านอื่นในข้อความรีวิว",
    "quote": "\"ตัดขนพอใช้ได้ แต่แนะนำให้ไปใช้บริการอีกร้านแถวอารีย์แทนค่ะ ลิงก์เพจ...\""
  },
  {
    "id": "#REV-889 • 2 / 5 ดาว",
    "title": "Cozy Pet Salon",
    "meta": "ผู้รีวิว: คุณสุภาวดี (USR-1091) • #BK-261180 (ยืนยันใช้บริการจริง)",
    "status": "คงรีวิวไว้",
    "reason": "ร้านค้ารายงาน: รีวิวก่อนผลการตรวจสัตวแพทย์ออก",
    "quote": "\"น้องลาเต้มีผื่นแดงหลังอาบน้ำ ควรตรวจสอบความสะอาดอุปกรณ์ให้ดีกว่านี้ค่ะ\""
  }
];
  bookings = [
  {
    "id": "#BK-261209",
    "payment": "#PAY-88451",
    "title": "คุณปลื้ม → Paw & Bubbles Studio",
    "amount": "฿450.00",
    "fee": "ค่าธรรมเนียม ฿45.00",
    "status": "รอตรวจสอบสลิป",
    "method": "อนุมัติสลิป"
  },
  {
    "id": "#BK-261205",
    "payment": "#PAY-88439",
    "title": "คุณพิมพ์ชนก → Paw & Bubbles Studio",
    "amount": "฿850.00",
    "fee": "ค่าธรรมเนียม ฿85.00",
    "status": "ชำระเงินสำเร็จ",
    "method": "Credit Card"
  },
  {
    "id": "#BK-261198",
    "payment": "#PAY-88412",
    "title": "คุณธนา → Happy Paws Hotel",
    "amount": "฿510.00",
    "fee": "ค่าธรรมเนียม ฿51.00",
    "status": "ชำระเงินสำเร็จ",
    "method": "PromptPay"
  },
  {
    "id": "#BK-261180",
    "payment": "#PAY-88390",
    "title": "คุณสุภาวดี → Cozy Pet Salon",
    "amount": "฿650.00",
    "fee": "ค่าธรรมเนียม ฿65.00",
    "status": "คืนเงินแล้ว",
    "method": "Mobile Banking"
  }
];
  logs: RecordItem[] = [
    { id: '05 ธ.ค. 2026 09:15', title: 'SuperAdmin · อนุมัติร้านค้า Paw & Bubbles Studio', meta: 'ร้านค้า · พร้อมบันทึกหลักฐานเอกสาร 4 รายการ' },
    { id: '05 ธ.ค. 2026 08:40', title: 'SuperAdmin · ตั้งค่าธรรมเนียมแพลตฟอร์ม 10%', meta: 'นโยบาย · รอบจ่ายรายสัปดาห์' },
    { id: '04 ธ.ค. 2026 17:20', title: 'ศิริพร · ขอแก้ไขเอกสาร Meow Villa Boarding', meta: 'ร้านค้า' },
    { id: '04 ธ.ค. 2026 14:05', title: 'นภัทร · อัปเดตคำตอบ FAQ', meta: 'ประกาศ' }
  ];

  matches(item: RecordItem): boolean { return (item.id + item.title + item.meta).toLowerCase().includes(this.query.toLowerCase()); }
  save(message = 'บันทึกข้อมูลตัวอย่างแล้ว'): void { this.notify.emit(message); }
  select(index: number): void { this.selected = index; this.reply = this.caseNote = this.decision = ''; }
}
