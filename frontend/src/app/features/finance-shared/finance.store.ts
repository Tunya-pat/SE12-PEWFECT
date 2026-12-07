import { inject, Injectable, signal } from '@angular/core';
import { FinanceApi, FeePolicyDto, PayoutRow, PayoutScheduleDto } from './finance.api';
import { PayoutFrequency, ScheduleShape, Shop } from './finance.model';
import { SHOP_PROFILES } from '../../mock/shop-registry.mock';
import { localIso } from '../../core/api/api-error';
import { MOCK_USERS, userName } from '../../mock/mock-user';

export interface Period { start: string; end: string; }

export interface FeePolicyInput { feeRate: number; effectiveDate: string; note: string; }
export interface ScheduleInput { frequency: PayoutFrequency; payoutDay: number | null; payoutTime: string; note: string; }

/** ปัดเป็นทศนิยม 2 ตำแหน่ง (สตางค์) */
export const round2 = (n: number) => Math.round(n * 100) / 100;

/** วันเวลาปัจจุบันแบบ local ISO: YYYY-MM-DDTHH:mm */
export function nowIso(): string {
  const d = new Date();
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
}

export function addDays(date: string, days: number): string {
  const d = new Date(date + 'T00:00:00');
  d.setDate(d.getDate() + days);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

/** แปลงเวลาแบบ Instant (UTC) ในข้อมูลจาก backend เป็นเวลาท้องถิ่น และตัวเลข BigDecimal เป็น number */
function localPolicy(p: FeePolicyDto): FeePolicyDto {
  return { ...p, feeRate: Number(p.feeRate), createdAt: localIso(p.createdAt)!, updatedAt: localIso(p.updatedAt)! };
}
function localSchedule(s: PayoutScheduleDto): PayoutScheduleDto {
  return { ...s, createdAt: localIso(s.createdAt)!, updatedAt: localIso(s.updatedAt)! };
}
export function localPayout(o: PayoutRow): PayoutRow {
  return {
    ...o, grossAmount: Number(o.grossAmount), feeRateSnapshot: Number(o.feeRateSnapshot), feeAmount: Number(o.feeAmount),
    netAmount: Number(o.netAmount), createdAt: localIso(o.createdAt)!, updatedAt: localIso(o.updatedAt)!
  };
}

/** ค่าที่ใช้ระหว่างรอข้อมูลจาก backend */
const EMPTY_POLICY: FeePolicyDto = {
  feePolicyId: '', feeRate: 0, effectiveDate: '', isActive: false, state: 'ACTIVE', updatedBy: '', createdAt: '', updatedAt: ''
};
const EMPTY_SCHEDULE: PayoutScheduleDto = {
  scheduleId: '', frequency: 'WEEKLY', payoutDay: 5, payoutTime: '14:00', nextPayoutDate: '', isActive: true,
  updatedBy: '', createdAt: '', updatedAt: ''
};

/**
 * ข้อมูลการเงินที่หลายหน้าใช้ร่วมกัน (นโยบายค่าธรรมเนียม รอบจ่ายเงิน รายการจ่ายเงินร้านค้า) — โหลดจาก backend
 * เก็บใน signal เพื่อให้หน้าจอ (zoneless) อัปเดตเองเมื่อข้อมูลมาถึง
 */
@Injectable({ providedIn: 'root' })
export class FinanceStore {
  private readonly api = inject(FinanceApi);

  readonly adminId = MOCK_USERS.admin;
  readonly ownerId = MOCK_USERS.owner;
  readonly adminName = userName(this.adminId);
  readonly ownerName = userName(this.ownerId);
  readonly userName = userName;
  /** วันแรกของรอบจ่ายเงินรายสัปดาห์รอบแรกในระบบ */
  private readonly periodAnchor = '2026-11-17';

  /** ร้านค้าที่เปิดใช้งาน — ทะเบียนร้านเป็นของระบบ S9 (ตอนนี้ยังเป็นข้อมูลตัวอย่าง) */
  readonly shops: Shop[] = SHOP_PROFILES.filter(s => s.status === 'ACTIVE')
    .map(s => ({ shopId: s.shopId, name: s.name, bank: s.bank, accountMasked: s.accountMasked, accountName: '' }));

  private readonly _policies = signal<FeePolicyDto[]>([]);
  private readonly _schedules = signal<PayoutScheduleDto[]>([]);
  private readonly _policy = signal<FeePolicyDto | null>(null);
  private readonly _schedule = signal<PayoutScheduleDto | null>(null);
  private readonly _payouts = signal<PayoutRow[]>([]);
  /** ข้อความผิดพลาดตอนโหลดนโยบาย (ว่าง = ปกติ) */
  readonly policyError = signal('');
  readonly payoutsLoading = signal(false);
  readonly payoutsError = signal('');

  private ready: Promise<void> = Promise.resolve();

  // ---------- โหลดข้อมูล ----------

  /** โหลดนโยบายปัจจุบัน (+ ประวัติ ถ้าไม่ใช่ร้านค้า) — หน้า console เรียกทุกครั้งที่เปลี่ยน role */
  refreshPolicies(withHistory: boolean): Promise<void> {
    this.ready = (async () => {
      try {
        const [policy, schedule, policies, schedules] = await Promise.all([
          this.api.currentFeePolicy(), this.api.activeSchedule(),
          withHistory ? this.api.feePolicies() : Promise.resolve([]),
          withHistory ? this.api.schedules() : Promise.resolve([])
        ]);
        this._policy.set(localPolicy(policy));
        this._schedule.set(localSchedule(schedule));
        this._policies.set(policies.map(localPolicy));
        this._schedules.set(schedules.map(localSchedule));
        this.policyError.set('');
      } catch {
        this.policyError.set('โหลดนโยบายการเงินไม่สำเร็จ');
      }
    })();
    return this.ready;
  }

  /** รอให้โหลดนโยบายรอบล่าสุดเสร็จ */
  whenReady(): Promise<void> { return this.ready; }

  get loaded(): boolean { return !!this._policy() && !!this._schedule(); }

  /** รายการจ่ายเงินทั้งหมดที่ผู้ใช้เห็นได้ (ร้านค้าเห็นเฉพาะร้านตัวเอง — backend บังคับ) */
  async refreshPayouts(): Promise<void> {
    this.payoutsLoading.set(true);
    try {
      this._payouts.set((await this.api.allPayouts()).map(localPayout));
      this.payoutsError.set('');
    } catch {
      this.payoutsError.set('โหลดรายการจ่ายเงินไม่สำเร็จ');
    } finally {
      this.payoutsLoading.set(false);
    }
  }

  // ---------- นโยบาย ----------

  get policies(): FeePolicyDto[] { return this._policies(); }
  get schedules(): PayoutScheduleDto[] { return this._schedules(); }
  get payouts(): PayoutRow[] { return this._payouts(); }

  get activePolicy(): FeePolicyDto { return this._policy() ?? EMPTY_POLICY; }
  get activeSchedule(): PayoutScheduleDto { return this._schedule() ?? EMPTY_SCHEDULE; }

  policyState(p: FeePolicyDto): FeePolicyDto['state'] { return p.state; }

  shop(id: string): Shop {
    return this.shops.find(s => s.shopId === id) ?? { shopId: id, name: id, bank: '', accountMasked: '', accountName: '' };
  }

  feeOf(amount: number, rate: number): number {
    return round2(amount * rate / 100);
  }

  /** กำหนดโอนครั้งถัดไปตามรอบที่ตั้งไว้ (ใช้แสดงตัวอย่างก่อนบันทึก — ค่าจริงคำนวณที่ backend ด้วยกติกาเดียวกัน) */
  nextPayoutDate(s: ScheduleShape, from = nowIso()): string {
    const today = from.slice(0, 10);
    const time = s.payoutTime || '14:00';
    const passed = from.slice(11, 16) >= time;
    const day = s.payoutDay ?? (s.frequency === 'WEEKLY' ? 5 : 1);
    if (s.frequency === 'DAILY') return `${passed ? addDays(today, 1) : today}T${time}`;
    if (s.frequency === 'WEEKLY') {
      const d = new Date(today + 'T00:00:00');
      let add = (day - d.getDay() + 7) % 7;
      if (add === 0 && passed) add = 7;
      return `${addDays(today, add)}T${time}`;
    }
    const pad = (n: number) => String(n).padStart(2, '0');
    const dayIn = (y: number, m: number) => day === -1 ? new Date(y, m + 1, 0).getDate() : day;
    const d = new Date(today + 'T00:00:00');
    let y = d.getFullYear(), m = d.getMonth();
    let candidate = `${y}-${pad(m + 1)}-${pad(dayIn(y, m))}`;
    if (candidate < today || (candidate === today && passed)) {
      m += 1; if (m === 12) { m = 0; y += 1; }
      candidate = `${y}-${pad(m + 1)}-${pad(dayIn(y, m))}`;
    }
    return `${candidate}T${time}`;
  }

  /** บันทึกนโยบายค่าธรรมเนียมเป็นเวอร์ชันใหม่ (backend ไม่แก้ของเดิม) แล้วโหลดใหม่ */
  async saveFeePolicy(input: FeePolicyInput): Promise<void> {
    await this.api.createFeePolicy({ feeRate: input.feeRate, effectiveDate: input.effectiveDate, note: input.note || undefined });
    await this.refreshPolicies(true);
  }

  /** เปลี่ยนรอบจ่ายเงินกลาง (backend ปิดรอบเดิมแล้วสร้างรอบใหม่) แล้วโหลดใหม่ */
  async saveSchedule(input: ScheduleInput): Promise<void> {
    await this.api.changeSchedule({
      frequency: input.frequency, payoutDay: input.frequency === 'DAILY' ? null : input.payoutDay,
      payoutTime: input.payoutTime, note: input.note || undefined
    });
    await this.refreshPolicies(true);
  }

  // ---------- รอบจ่ายเงินร้านค้า ----------

  /** รอบรายสัปดาห์ทั้งหมดตั้งแต่รอบแรกจนถึงรอบปัจจุบัน เรียงจากล่าสุด */
  periods(): Period[] {
    const list: Period[] = [];
    const today = nowIso().slice(0, 10);
    for (let start = this.periodAnchor; start <= today; start = addDays(start, 7)) {
      list.unshift({ start, end: addDays(start, 6) });
    }
    return list;
  }

  payoutsIn(period: Period): PayoutRow[] {
    return this.payouts.filter(o => o.periodStart === period.start);
  }
}
