import { ChangeDetectorRef, Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { apiErrorMessage } from '../../../core/api/api-error';
import { ThDatePipe } from '../../../shared/pipes/th-date.pipe';
import {
  APPROVAL_TEXT, APPROVAL_TONE, ApprovalStatus, CatalogService, CHECK_TEXT, CHECK_TONE, discountText, Promotion, PromotionApi,
  PromotionPrecheck, PromotionRequest, PROMO_STATUS_TEXT, REVIEW_ACTION_TEXT, todayIso, VERDICT_TEXT, VERDICT_TONE
} from '../../promotion-shared/promotion.api';

type Filter = 'ALL' | ApprovalStatus;

/** ค่าในฟอร์ม (ช่องตัวเลขที่ไม่กรอกเป็น null) */
interface FormModel {
  code: string;
  promotionName: string;
  description: string;
  discountType: 'PERCENT' | 'FIXED';
  discountValue: number | null;
  minSpend: number | null;
  maxDiscount: number | null;
  eligibleServiceIds: string[];
  startDate: string;
  endDate: string;
  status: 'ACTIVE' | 'INACTIVE';
  usageLimit: number | null;
}

/**
 * หน้าจัดการโปรโมชั่นของร้านค้า (/shop/promotions)
 * ร้านสร้าง/แก้ไขโปรโมชั่นได้เอง — ระบบตรวจเกณฑ์ให้ ถ้าผ่านทุกข้อจะอนุมัติอัตโนมัติ ไม่งั้นรอแอดมินตรวจ
 * แก้โปรโมชั่นที่อนุมัติแล้ว = ส่งตรวจใหม่ (ลูกค้าจะยังไม่เห็นจนกว่าจะอนุมัติอีกครั้ง)
 */
@Component({
  selector: 'app-shop-promotions',
  standalone: true,
  imports: [CommonModule, FormsModule, ThDatePipe],
  templateUrl: './shop-promotions.component.html',
  styleUrls: ['../../finance-shared/admin.css', '../shared/shop-finance.css', '../../promotion-shared/promotion.css']
})
export class ShopPromotionsComponent implements OnInit {
  private readonly api = inject(PromotionApi);
  /** แอปเป็น zoneless — หลังงาน async ต้องสั่งวาดหน้าจอใหม่เอง */
  private readonly cdr = inject(ChangeDetectorRef);

  readonly approvalText = APPROVAL_TEXT;
  readonly approvalTone = APPROVAL_TONE;
  readonly verdictText = VERDICT_TEXT;
  readonly verdictTone = VERDICT_TONE;
  readonly checkText = CHECK_TEXT;
  readonly checkTone = CHECK_TONE;
  readonly statusText = PROMO_STATUS_TEXT;
  readonly actionText = REVIEW_ACTION_TEXT;
  readonly discountText = discountText;
  readonly filters: { value: Filter; label: string }[] = [
    { value: 'ALL', label: 'ทั้งหมด' }, { value: 'PENDING', label: 'รอตรวจสอบ' },
    { value: 'APPROVED', label: 'อนุมัติแล้ว' }, { value: 'REJECTED', label: 'ไม่อนุมัติ' }
  ];

  loading = true;
  error = '';
  toast = '';
  shopName = '';
  services: CatalogService[] = [];
  promotions: Promotion[] = [];
  filter: Filter = 'ALL';
  query = '';
  busyId = '';
  /** โปรโมชั่นที่เปิดดูประวัติการตรวจ */
  historyOf: Promotion | null = null;

  // ----- ฟอร์มสร้าง/แก้ไข -----
  formOpen = false;
  editing: Promotion | null = null;
  form: FormModel = this.emptyForm();
  formError = '';
  precheck: PromotionPrecheck | null = null;
  checking = false;
  saving = false;

  async ngOnInit(): Promise<void> {
    await this.load();
  }

  async load(): Promise<void> {
    this.loading = true;
    this.error = '';
    try {
      const [shop, list] = await Promise.all([this.api.shopServices(), this.api.shopPromotions()]);
      this.shopName = shop.shopName;
      this.services = shop.services;
      this.promotions = list;
    } catch (e) {
      this.error = apiErrorMessage(e, 'โหลดโปรโมชั่นไม่สำเร็จ');
    } finally {
      this.loading = false;
      this.cdr.markForCheck();
    }
  }

  // ----- รายการ -----

  get visible(): Promotion[] {
    const q = this.query.trim().toLowerCase();
    return this.promotions
      .filter(p => this.filter === 'ALL' || p.approvalStatus === this.filter)
      .filter(p => !q || (p.code + ' ' + p.promotionName).toLowerCase().includes(q))
      .sort((a, b) => b.startDate.localeCompare(a.startDate) || a.code.localeCompare(b.code));
  }

  count(filter: Filter): number {
    return filter === 'ALL' ? this.promotions.length : this.promotions.filter(p => p.approvalStatus === filter).length;
  }

  /** ลูกค้าเห็นและใช้ได้ตอนนี้ไหม */
  isLive(p: Promotion): boolean {
    const today = todayIso();
    return p.approvalStatus === 'APPROVED' && p.status === 'ACTIVE' && p.startDate <= today && p.endDate >= today
      && (p.usageLimit == null || p.usedCount < p.usageLimit);
  }

  get liveCount(): number { return this.promotions.filter(p => this.isLive(p)).length; }

  serviceNames(p: Promotion): string {
    return p.eligibleServiceIds.map(id => this.services.find(s => s.serviceId === id)?.serviceName ?? id).join(', ');
  }

  usageText(p: Promotion): string {
    return p.usageLimit ? `${p.usedCount.toLocaleString()} / ${p.usageLimit.toLocaleString()}` : `${p.usedCount.toLocaleString()} / ไม่จำกัด`;
  }

  trackPromo = (_: number, p: Promotion) => p.promotionId;

  async toggleStatus(p: Promotion): Promise<void> {
    if (this.busyId) return;
    this.busyId = p.promotionId;
    const next = p.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    try {
      this.replace(await this.api.setPromotionStatus(p.promotionId, next));
      this.show(`${next === 'ACTIVE' ? 'เปิด' : 'ปิด'}ใช้งานโปรโมชั่น ${p.code} แล้ว`);
    } catch (e) {
      this.show(apiErrorMessage(e, 'เปลี่ยนสถานะไม่สำเร็จ'));
    } finally {
      this.busyId = '';
      this.cdr.markForCheck();
    }
  }

  // ----- ฟอร์ม -----

  openCreate(): void {
    this.editing = null;
    this.form = this.emptyForm();
    this.openForm();
  }

  openEdit(p: Promotion): void {
    this.editing = p;
    this.form = {
      code: p.code, promotionName: p.promotionName, description: p.description ?? '', discountType: p.discountType,
      discountValue: Number(p.discountValue), minSpend: p.minSpend, maxDiscount: p.maxDiscount ?? null,
      eligibleServiceIds: [...p.eligibleServiceIds], startDate: p.startDate, endDate: p.endDate, status: p.status,
      usageLimit: p.usageLimit ?? null
    };
    this.openForm();
  }

  closeForm(): void {
    if (this.saving) return;
    this.formOpen = false;
  }

  toggleService(id: string, checked: boolean): void {
    const ids = this.form.eligibleServiceIds.filter(s => s !== id);
    this.form.eligibleServiceIds = checked ? [...ids, id] : ids;
    this.precheck = null;
  }

  /** ค่าในฟอร์มเปลี่ยน → ผลตรวจเดิมไม่ตรงแล้ว */
  changed(): void {
    this.precheck = null;
    this.formError = '';
  }

  /** ตรวจเกณฑ์กับระบบก่อนบันทึก (ไม่บันทึกข้อมูล) */
  async runPrecheck(): Promise<void> {
    const body = this.validForm();
    if (!body || this.checking) return;
    this.checking = true;
    try {
      this.precheck = await this.api.precheck(body, this.editing?.promotionId);
    } catch (e) {
      this.formError = apiErrorMessage(e, 'ตรวจเกณฑ์ไม่สำเร็จ');
    } finally {
      this.checking = false;
      this.cdr.markForCheck();
    }
  }

  async save(): Promise<void> {
    const body = this.validForm();
    if (!body || this.saving) return;
    this.saving = true;
    try {
      const saved = this.editing
        ? await this.api.updatePromotion(this.editing.promotionId, body)
        : await this.api.createPromotion(body);
      if (this.editing) this.replace(saved);
      else this.promotions = [saved, ...this.promotions];
      this.formOpen = false;
      this.show(saved.approvalStatus === 'APPROVED'
        ? `บันทึก ${saved.code} แล้ว — ผ่านเกณฑ์ทุกข้อ ระบบอนุมัติให้ทันที`
        : `บันทึก ${saved.code} แล้ว — ส่งให้แอดมินตรวจสอบ ลูกค้าจะเห็นเมื่ออนุมัติแล้ว`);
    } catch (e) {
      this.formError = apiErrorMessage(e, 'บันทึกโปรโมชั่นไม่สำเร็จ');
    } finally {
      this.saving = false;
      this.cdr.markForCheck();
    }
  }

  /** ตรวจข้อมูลเบื้องต้นในหน้าเว็บ แล้วแปลงเป็นข้อมูลที่ส่ง backend (เกณฑ์จริงตรวจที่ backend) */
  private validForm(): PromotionRequest | null {
    const f = this.form;
    const error =
      !f.promotionName.trim() ? 'กรุณากรอกชื่อโปรโมชั่น'
      : f.code && !/^[A-Za-z0-9]{1,20}$/.test(f.code) ? 'โค้ดส่วนลดใช้ได้เฉพาะ A-Z และ 0-9 ไม่เกิน 20 ตัว'
      : !f.discountValue || f.discountValue <= 0 ? 'กรุณากรอกมูลค่าส่วนลดมากกว่า 0'
      : f.discountType === 'PERCENT' && f.discountValue > 100 ? 'ส่วนลดแบบเปอร์เซ็นต์ต้องไม่เกิน 100%'
      : (f.minSpend ?? 0) < 0 ? 'ยอดใช้จ่ายขั้นต่ำต้องไม่ติดลบ'
      : f.maxDiscount != null && f.maxDiscount < 1 ? 'ส่วนลดสูงสุดต้องมากกว่า 0'
      : !f.eligibleServiceIds.length ? 'กรุณาเลือกบริการที่เข้าร่วมอย่างน้อย 1 รายการ'
      : !f.startDate || !f.endDate ? 'กรุณาเลือกวันที่เริ่มต้นและสิ้นสุด'
      : f.endDate < f.startDate ? 'วันที่สิ้นสุดต้องไม่ก่อนวันที่เริ่มต้น'
      : f.usageLimit != null && f.usageLimit < 1 ? 'จำนวนสิทธิ์ต้องมากกว่า 0'
      : '';
    this.formError = error;
    if (error) return null;
    return {
      code: f.code.trim().toUpperCase(), promotionName: f.promotionName.trim(), description: f.description.trim(),
      discountType: f.discountType, discountValue: f.discountValue!, minSpend: f.minSpend ?? 0,
      maxDiscount: f.discountType === 'PERCENT' ? f.maxDiscount : null, eligibleServiceIds: f.eligibleServiceIds,
      startDate: f.startDate, endDate: f.endDate, status: f.status, usageLimit: f.usageLimit
    };
  }

  private openForm(): void {
    this.formError = '';
    this.precheck = null;
    this.formOpen = true;
  }

  private emptyForm(): FormModel {
    const start = todayIso();
    const end = new Date(start + 'T00:00');
    end.setDate(end.getDate() + 30);
    return {
      code: '', promotionName: '', description: '', discountType: 'PERCENT', discountValue: null, minSpend: 0,
      maxDiscount: null, eligibleServiceIds: [], startDate: start,
      endDate: new Date(end.getTime() - end.getTimezoneOffset() * 60000).toISOString().slice(0, 10),
      status: 'ACTIVE', usageLimit: null
    };
  }

  private replace(p: Promotion): void {
    this.promotions = this.promotions.map(x => x.promotionId === p.promotionId ? p : x);
    if (this.historyOf?.promotionId === p.promotionId) this.historyOf = p;
  }

  private show(message: string): void {
    this.toast = message;
  }
}
