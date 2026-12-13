import { ChangeDetectorRef, Component, EventEmitter, inject, OnInit, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { apiErrorMessage } from '../../../core/api/api-error';
import { ThDatePipe } from '../../../shared/pipes/th-date.pipe';
import {
  LoyaltyRuleRequest, LoyaltyRuleView, PromotionApi, RULE_STATUS_TEXT, RULE_STATUS_TONE, todayIso
} from '../../promotion-shared/promotion.api';

interface RuleForm {
  spendingAmount: number | null;
  pointsEarned: number | null;
  pointValue: number | null;
  minRedeemPoints: number | null;
  maxRedeemPoints: number | null;
  effectiveDate: string;
  status: 'ACTIVE' | 'INACTIVE';
}

/**
 * กติกาแต้มสะสม (/admin/loyalty-rules)
 * กติกาไม่แก้ทับของเดิม — สร้างกติกาใหม่ทุกครั้ง ถ้าตั้งเป็น "ใช้งาน" กติกาเดิมจะสิ้นสุดอัตโนมัติ
 * (ธุรกรรมแต้มเก่ายังอ้างอิงกติกาที่ใช้ตอนนั้นได้)
 */
@Component({
  selector: 'app-loyalty-rules',
  standalone: true,
  imports: [CommonModule, FormsModule, ThDatePipe],
  templateUrl: './loyalty-rules.component.html',
  styleUrls: ['../../finance-shared/admin.css', '../../promotion-shared/promotion.css']
})
export class LoyaltyRulesComponent implements OnInit {
  @Output() notify = new EventEmitter<string>();

  private readonly api = inject(PromotionApi);
  private readonly cdr = inject(ChangeDetectorRef);

  readonly statusText = RULE_STATUS_TEXT;
  readonly statusTone = RULE_STATUS_TONE;

  loading = true;
  error = '';
  rules: LoyaltyRuleView[] = [];
  form: RuleForm = this.emptyForm();
  formError = '';
  saving = false;

  async ngOnInit(): Promise<void> {
    await this.load();
  }

  async load(): Promise<void> {
    this.loading = true;
    this.error = '';
    try {
      this.rules = await this.api.loyaltyRules();
      this.form = this.emptyForm();
    } catch (e) {
      this.error = apiErrorMessage(e, 'โหลดกติกาแต้มสะสมไม่สำเร็จ');
    } finally {
      this.loading = false;
      this.cdr.markForCheck();
    }
  }

  get active(): LoyaltyRuleView | undefined {
    return this.rules.find(r => r.rule.status === 'ACTIVE');
  }

  get sorted(): LoyaltyRuleView[] {
    return [...this.rules].sort((a, b) => b.rule.createdAt.localeCompare(a.rule.createdAt));
  }

  /** ตัวอย่างจากค่าที่กรอก: ใช้จ่าย ฿1,000 ได้กี่แต้ม และแต้มสูงสุดลดได้กี่บาท */
  get preview(): { spend: number; earn: number; maxValue: number; perBaht: number } | null {
    const f = this.form;
    if (!f.spendingAmount || !f.pointsEarned || !f.pointValue || !f.maxRedeemPoints) return null;
    const spend = 1000;
    return {
      spend,
      earn: Math.floor(spend / f.spendingAmount) * f.pointsEarned,
      maxValue: f.maxRedeemPoints * f.pointValue,
      perBaht: 1 / f.pointValue
    };
  }

  async save(): Promise<void> {
    const body = this.validForm();
    if (!body || this.saving) return;
    this.saving = true;
    try {
      this.rules = await this.api.createLoyaltyRule(body);
      this.form = this.emptyForm();
      this.notify.emit(body.status === 'ACTIVE'
        ? 'บันทึกกติกาใหม่และเริ่มใช้งานแล้ว — กติกาเดิมสิ้นสุดอัตโนมัติ'
        : 'บันทึกกติกาใหม่แล้ว (ยังไม่เปิดใช้งาน)');
    } catch (e) {
      this.formError = apiErrorMessage(e, 'บันทึกกติกาไม่สำเร็จ');
    } finally {
      this.saving = false;
      this.cdr.markForCheck();
    }
  }

  trackRule = (_: number, r: LoyaltyRuleView) => r.rule.ruleId;

  private validForm(): LoyaltyRuleRequest | null {
    const f = this.form;
    const isInt = (n: number | null) => n != null && Number.isInteger(n);
    const error =
      !isInt(f.spendingAmount) || f.spendingAmount! < 1 ? 'ยอดใช้จ่ายต้องเป็นจำนวนเต็มตั้งแต่ ฿1 ขึ้นไป'
      : !isInt(f.pointsEarned) || f.pointsEarned! < 1 ? 'คะแนนที่ได้รับต้องเป็นจำนวนเต็มตั้งแต่ 1 ขึ้นไป'
      : !f.pointValue || f.pointValue <= 0 ? 'มูลค่าของ 1 แต้มต้องมากกว่า 0'
      : Math.abs(Math.round(f.pointValue * 100) - f.pointValue * 100) > 1e-9 ?'มูลค่าของ 1 แต้มมีทศนิยมได้ไม่เกิน 2 ตำแหน่ง'
      : !isInt(f.minRedeemPoints) || f.minRedeemPoints! < 1 ? 'แต้มขั้นต่ำที่ใช้ได้ต้องตั้งแต่ 1 ขึ้นไป'
      : !isInt(f.maxRedeemPoints) || f.maxRedeemPoints! < 1 ? 'แต้มสูงสุดที่ใช้ได้ต้องตั้งแต่ 1 ขึ้นไป'
      : f.minRedeemPoints! > f.maxRedeemPoints! ? 'แต้มขั้นต่ำที่ใช้ได้ต้องไม่มากกว่าแต้มสูงสุด'
      : !f.effectiveDate ? 'กรุณาเลือกวันที่มีผลบังคับใช้'
      : '';
    this.formError = error;
    if (error) return null;
    return {
      spendingAmount: f.spendingAmount!, pointsEarned: f.pointsEarned!, pointValue: f.pointValue!,
      minRedeemPoints: f.minRedeemPoints!, maxRedeemPoints: f.maxRedeemPoints!, effectiveDate: f.effectiveDate, status: f.status
    };
  }

  /** ฟอร์มเริ่มจากค่าของกติกาที่ใช้อยู่ (แก้เฉพาะส่วนที่ต้องการเปลี่ยน) */
  private emptyForm(): RuleForm {
    const r = this.rules.find(v => v.rule.status === 'ACTIVE')?.rule;
    return {
      spendingAmount: r?.spendingAmount ?? 10, pointsEarned: r?.pointsEarned ?? 1, pointValue: r ? Number(r.pointValue) : 0.1,
      minRedeemPoints: r?.minRedeemPoints ?? 10, maxRedeemPoints: r?.maxRedeemPoints ?? 2000, effectiveDate: todayIso(), status: 'ACTIVE'
    };
  }
}
