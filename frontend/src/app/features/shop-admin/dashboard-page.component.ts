import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { apiError } from '../../core/api/api-error';
import { DashboardApiService } from '../../core/api/dashboard.service';
import { ShopApiService } from '../../core/api/shop.service';
import { DailyPoint, DashboardSummary, DaySale, REVENUE_SOURCE_LABELS, Shop } from '../../models/shop-admin.model';

const SOURCE_ORDER = ['GROOMING', 'BOARDING', 'PRODUCT'];

/** ขนาดของกราฟ (หน่วยเดียวกับ viewBox): L/R/T/B คือขอบที่เว้นไว้สำหรับป้ายแกน */
const W = 760, H = 320, L = 66, R = 14, T = 18, B = 62;
const PLOT_W = W - L - R;
const PLOT_H = H - T - B;

@Component({
  selector: 'app-dashboard-page',
  standalone: true,
  imports: [FormsModule, DecimalPipe, DatePipe],
  styleUrl: './shop-admin.css',
  template: `
    <div class="sa-head">
      <div>
        <h2>แดชบอร์ดรายได้</h2>
        <p class="sa-muted">รายได้อาบน้ำตัดขนและฝากเลี้ยงนับเมื่อบริการเสร็จสิ้น ส่วนสินค้านับเมื่อสั่งซื้อ (ไม่รวมที่ยกเลิก)</p>
      </div>
      <div class="sa-toolbar">
        <label class="sa-field">ช่วงเวลา
          <select name="days" [(ngModel)]="days" (ngModelChange)="load()">
            <option [ngValue]="7">7 วันล่าสุด</option>
            <option [ngValue]="30">30 วันล่าสุด</option>
            <option [ngValue]="90">90 วันล่าสุด</option>
          </select>
        </label>
        <label class="sa-field">ร้านค้า
          <select name="shopId" [(ngModel)]="shopId" (ngModelChange)="load()">
            <option value="">ทุกร้านค้า</option>
            @for (s of shops(); track s.id) { <option [value]="s.id">{{ s.name }}</option> }
          </select>
        </label>
      </div>
    </div>

    @if (error()) { <div class="sa-notice bad">{{ error() }}</div> }

    @if (data(); as d) {
      <div class="sa-kpis">
        <div class="sa-kpi lead">
          <span>รายได้รวม</span>
          <strong class="num">฿{{ d.totalRevenue | number: '1.0-0' }}</strong>
          @if (delta() !== null) {
            <span>{{ delta()! >= 0 ? 'เพิ่มขึ้น' : 'ลดลง' }} {{ abs(delta()!) | number: '1.0-1' }}% จากช่วงก่อนหน้า</span>
          } @else {
            <span>ยังไม่มีข้อมูลช่วงก่อนหน้าให้เทียบ</span>
          }
        </div>
        <div class="sa-kpi"><span>จำนวนรายการขาย</span><strong class="num">{{ d.transactionCount | number }}</strong></div>
        <div class="sa-kpi"><span>ร้านค้าทั้งหมด</span><strong class="num">{{ d.shopCount | number }}</strong></div>
        <div class="sa-kpi"><span>สินค้าทั้งหมด</span><strong class="num">{{ d.productCount | number }}</strong></div>
      </div>

      <div class="sa-card">
        <h2>รายได้รายวัน</h2>
        <div class="sa-legend" aria-label="คำอธิบายสีของแท่งกราฟ">
          @for (k of sourceOrder; track k) { <span><i class="sa-dot" [class]="'sa-dot ' + k"></i>{{ sourceLabels[k] }}</span> }
        </div>

        <svg class="sa-chart" [attr.viewBox]="'0 0 ' + W + ' ' + H" role="group"
             [attr.aria-label]="'กราฟแท่งรายได้รายวัน ' + days + ' วันล่าสุด กดแต่ละแท่งเพื่อดูรายละเอียดของวันนั้น'">
          @for (t of chart().ticks; track t.y) {
            <line class="grid" [attr.x1]="L" [attr.x2]="L + plotW" [attr.y1]="t.y" [attr.y2]="t.y" />
            <text class="ylab" [attr.x]="L - 8" [attr.y]="t.y + 4" text-anchor="end">{{ t.label }}</text>
          }
          <line class="axis" [attr.x1]="L" [attr.x2]="L + plotW" [attr.y1]="chart().baseY" [attr.y2]="chart().baseY" />

          @for (b of chart().bars; track b.date) {
            <g class="day" [class.sel]="b.selected" role="button" tabindex="0" [attr.aria-label]="b.aria"
               (click)="select(b.date)" (keydown.enter)="select(b.date)" (keydown.space)="select(b.date); $event.preventDefault()">
              <title>{{ b.tooltip }}</title>
              <rect class="hit" [attr.x]="b.slotX" [attr.y]="T" [attr.width]="b.slotW" [attr.height]="plotH" rx="4" />
              @for (s of b.segs; track s.source) {
                <rect [attr.class]="'seg seg-' + s.source" [attr.x]="b.x" [attr.y]="s.y" [attr.width]="b.w" [attr.height]="s.h" rx="2" />
              }
              @if (b.valueLabel) { <text class="vlab" [attr.x]="b.x + b.w / 2" [attr.y]="b.top - 5" text-anchor="middle">{{ b.valueLabel }}</text> }
            </g>
            @if (b.showLabel) {
              <text class="xlab" [class.sel]="b.selected" [attr.x]="b.x + b.w / 2" [attr.y]="chart().baseY + 18" text-anchor="middle">{{ b.label }}</text>
            }
          }

          <text class="xtitle" [attr.x]="L + plotW / 2" [attr.y]="H - 10" text-anchor="middle">วันที่ (วัน/เดือน)</text>
          <text class="ytitle" [attr.x]="-(T + plotH / 2)" y="16" text-anchor="middle" transform="rotate(-90)">รายได้ (บาท)</text>
        </svg>

        <div class="sa-stats">
          <span>เฉลี่ยวันละ <strong>฿{{ stats().average | number: '1.0-0' }}</strong></span>
          @if (stats().best; as best) {
            <span>วันที่รายได้สูงสุด <strong>{{ short(best.date) }}</strong> (฿{{ best.amount | number: '1.0-0' }})</span>
          }
          <span>มีรายได้ <strong>{{ stats().activeDays }}</strong> จาก {{ d.daily.length }} วัน</span>
        </div>
      </div>

      <div class="sa-card sa-day" aria-live="polite">
        @if (selectedPoint(); as pt) {
          <div class="sa-head" style="margin-bottom:0">
            <div>
              <h2>รายละเอียด {{ thaiDate(pt.date) }}</h2>
              <p class="sa-muted">กดแท่งอื่นบนกราฟเพื่อเปลี่ยนวัน</p>
            </div>
            <button type="button" class="button-light sa-btn-sm" (click)="clearSelection()">ปิดรายละเอียด</button>
          </div>

          <div class="sa-day-kpis">
            <div><span class="sa-muted">รายได้รวมของวัน</span><strong class="num">฿{{ pt.amount | number: '1.0-0' }}</strong></div>
            <div><span class="sa-muted">จำนวนรายการ</span><strong class="num">{{ pt.count }}</strong></div>
          </div>

          @if (pt.amount > 0) {
            <ul class="sa-meters">
              @for (k of sourceOrder; track k) {
                <li>
                  <div class="sa-meter-row">
                    <span>{{ sourceLabels[k] }}</span>
                    <strong>฿{{ pointSource(pt, k) | number: '1.0-0' }} <span class="sa-muted">({{ pointSource(pt, k) / pt.amount * 100 | number: '1.0-0' }}%)</span></strong>
                  </div>
                  <div class="sa-meter"><span [class]="'src-' + k" [style.width.%]="pointSource(pt, k) / pt.amount * 100"></span></div>
                </li>
              }
            </ul>

            @if (dayError()) { <div class="sa-notice bad">{{ dayError() }}</div> }
            @if (dayLoading()) {
              <p class="sa-muted">กำลังโหลดรายการ...</p>
            } @else if (daySales().length) {
              <div class="sa-table-wrap">
                <table class="sa-table">
                  <thead><tr><th>เวลา</th><th>ประเภท</th><th>รายการ</th><th>ร้านค้า</th><th class="num">จำนวนเงิน</th></tr></thead>
                  <tbody>
                    @for (s of daySales(); track $index) {
                      <tr>
                        <td>{{ s.at | date: 'HH:mm' }}</td>
                        <td><span class="sa-pill">{{ sourceLabels[s.source] }}</span></td>
                        <td>{{ s.label }}</td>
                        <td>{{ s.shopName }}</td>
                        <td class="num">฿{{ s.amount | number: '1.0-0' }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            }
          } @else {
            <p class="sa-empty">วันนี้ยังไม่มีรายได้</p>
          }
        } @else {
          <p class="sa-empty">กดที่แท่งกราฟเพื่อดูรายละเอียดรายได้ของแต่ละวัน</p>
        }
      </div>

      <div class="sa-two">
        <div class="sa-card">
          <h2>แยกตามประเภทรายได้ (ทั้งช่วง)</h2>
          <ul class="sa-meters">
            @for (s of sources(); track s.key) {
              <li>
                <div class="sa-meter-row"><span>{{ s.label }}</span><strong>฿{{ s.amount | number: '1.0-0' }}</strong></div>
                <div class="sa-meter"><span [class]="'src-' + s.key" [style.width.%]="s.percent"></span></div>
              </li>
            }
          </ul>
        </div>
        <div class="sa-card">
          <h2>ร้านค้ารายได้สูงสุด</h2>
          @if (!d.topShops.length) {
            <p class="sa-empty">ยังไม่มีรายได้ในช่วงเวลานี้</p>
          } @else {
            <div class="sa-table-wrap">
              <table class="sa-table">
                <thead><tr><th>ร้านค้า</th><th class="num">รายการ</th><th class="num">รายได้</th></tr></thead>
                <tbody>
                  @for (s of d.topShops; track s.shopId) {
                    <tr><td>{{ s.shopName }}</td><td class="num">{{ s.count }}</td><td class="num">฿{{ s.amount | number: '1.0-0' }}</td></tr>
                  }
                </tbody>
              </table>
            </div>
          }
        </div>
      </div>
    } @else if (!error()) {
      <p class="sa-empty">กำลังโหลดข้อมูล...</p>
    }
  `
})
export class DashboardPageComponent implements OnInit {
  private readonly api = inject(DashboardApiService);
  private readonly shopApi = inject(ShopApiService);

  /** ค่าคงที่ที่เทมเพลตใช้วาดกราฟ */
  readonly W = W; readonly H = H; readonly L = L; readonly T = T;
  readonly plotW = PLOT_W; readonly plotH = PLOT_H;
  readonly sourceOrder = SOURCE_ORDER;
  readonly sourceLabels = REVENUE_SOURCE_LABELS;

  readonly shops = signal<Shop[]>([]);
  readonly data = signal<DashboardSummary | null>(null);
  readonly error = signal('');
  readonly selectedDate = signal<string | null>(null);
  readonly daySales = signal<DaySale[]>([]);
  readonly dayLoading = signal(false);
  readonly dayError = signal('');
  days = 30;
  shopId = '';

  readonly selectedPoint = computed<DailyPoint | null>(() => {
    const date = this.selectedDate();
    return this.data()?.daily.find(p => p.date === date) ?? null;
  });

  readonly delta = computed(() => {
    const d = this.data();
    if (!d || d.previousRevenue === 0) return null;
    return ((d.totalRevenue - d.previousRevenue) / d.previousRevenue) * 100;
  });

  readonly stats = computed(() => {
    const d = this.data();
    if (!d || !d.daily.length) return { average: 0, best: null as DailyPoint | null, activeDays: 0 };
    const active = d.daily.filter(p => p.amount > 0);
    const best = active.reduce<DailyPoint | null>((m, p) => (!m || p.amount > m.amount ? p : m), null);
    return { average: d.totalRevenue / d.daily.length, best, activeDays: active.length };
  });

  /** คำนวณตำแหน่งทุกอย่างของกราฟ: เส้นแกน Y ป้ายแกน X แท่งซ้อนสีตามประเภท และคำอธิบายสำหรับเมาส์/โปรแกรมอ่านหน้าจอ */
  readonly chart = computed(() => {
    const d = this.data();
    const empty = { ticks: [] as { y: number; label: string }[], baseY: T + PLOT_H, bars: [] as DayBar[] };
    if (!d || !d.daily.length) return empty;

    const { top, ticks } = niceScale(Math.max(0, ...d.daily.map(p => p.amount)));
    const yOf = (v: number) => T + PLOT_H - (v / top) * PLOT_H;
    const n = d.daily.length;
    const slotW = PLOT_W / n;
    const barW = Math.max(3, slotW * 0.7);
    const every = n <= 10 ? 1 : Math.ceil(n / 10);
    const selected = this.selectedDate();

    const bars: DayBar[] = d.daily.map((p, i) => {
      let acc = 0;
      const segs: Seg[] = [];
      for (const source of SOURCE_ORDER) {
        const v = p.bySource[source] ?? 0;
        if (v <= 0) continue;
        const y0 = yOf(acc + v);
        segs.push({ source, y: y0, h: yOf(acc) - y0 });
        acc += v;
      }
      const slotX = L + i * slotW;
      const detail = SOURCE_ORDER.filter(s => (p.bySource[s] ?? 0) > 0)
        .map(s => `${REVENUE_SOURCE_LABELS[s]} ฿${fmt(p.bySource[s] ?? 0)}`).join(', ');
      const summary = p.amount > 0 ? `รวม ฿${fmt(p.amount)} จาก ${p.count} รายการ (${detail})` : 'ไม่มีรายได้';
      return {
        date: p.date, slotX, slotW, x: slotX + (slotW - barW) / 2, w: barW, segs,
        top: yOf(p.amount), label: shortDate(p.date), showLabel: i % every === 0 || p.date === selected,
        valueLabel: n <= 14 && p.amount > 0 ? compact(p.amount) : '',
        selected: p.date === selected,
        tooltip: `${shortDate(p.date)}: ${summary}`,
        aria: `${thaiDateOf(p.date)} ${summary}`
      };
    });
    return { ticks: ticks.map(v => ({ y: yOf(v), label: fmt(v) })), baseY: T + PLOT_H, bars };
  });

  readonly sources = computed(() => {
    const d = this.data();
    if (!d) return [];
    const entries = SOURCE_ORDER.map(k => [k, d.bySource[k] ?? 0] as const);
    const max = Math.max(1, ...entries.map(([, v]) => v));
    return entries.map(([key, amount]) => ({ key, label: REVENUE_SOURCE_LABELS[key] ?? key, amount, percent: (amount / max) * 100 }));
  });

  ngOnInit(): void {
    this.shopApi.shops().subscribe({ next: s => this.shops.set(s) });
    this.load();
  }

  load(): void {
    this.error.set('');
    this.api.summary(this.days, this.shopId).subscribe({
      next: d => {
        this.data.set(d);
        // คงวันที่เลือกไว้ถ้ายังอยู่ในช่วง ไม่งั้นเลือกวันล่าสุดที่มีรายได้ให้เลย
        const keep = d.daily.find(p => p.date === this.selectedDate());
        const latest = [...d.daily].reverse().find(p => p.amount > 0);
        const pick = keep ?? latest ?? null;
        if (pick) this.select(pick.date); else this.clearSelection();
      },
      error: e => this.error.set(apiError(e, 'โหลดแดชบอร์ดไม่สำเร็จ ตรวจว่า Backend เปิดอยู่'))
    });
  }

  select(date: string): void {
    this.selectedDate.set(date);
    this.daySales.set([]);
    this.dayError.set('');
    const point = this.data()?.daily.find(p => p.date === date);
    if (!point || point.amount <= 0) { this.dayLoading.set(false); return; }
    this.dayLoading.set(true);
    this.api.day(date, this.shopId).subscribe({
      next: s => { if (this.selectedDate() === date) { this.daySales.set(s); this.dayLoading.set(false); } },
      error: e => { if (this.selectedDate() === date) { this.dayError.set(apiError(e, 'โหลดรายการของวันนี้ไม่สำเร็จ')); this.dayLoading.set(false); } }
    });
  }

  clearSelection(): void {
    this.selectedDate.set(null);
    this.daySales.set([]);
    this.dayLoading.set(false);
  }

  pointSource(p: DailyPoint, key: string): number { return p.bySource[key] ?? 0; }

  abs(n: number): number { return Math.abs(n); }

  short(date: string): string { return shortDate(date); }

  thaiDate(date: string): string { return thaiDateOf(date); }
}

interface Seg { source: string; y: number; h: number; }

interface DayBar {
  date: string; slotX: number; slotW: number; x: number; w: number; segs: Seg[]; top: number;
  label: string; showLabel: boolean; valueLabel: string; selected: boolean; tooltip: string; aria: string;
}

/** ปัดค่าสูงสุดขึ้นเป็นตัวเลขกลม ๆ แล้วแบ่งเส้นแกน Y ประมาณ 4 ช่วง (ขั้น 1, 2, 2.5, 5, 10 × 10^n) */
function niceScale(max: number): { top: number; ticks: number[] } {
  if (max <= 0) return { top: 1000, ticks: [0, 250, 500, 750, 1000] };
  const rough = max / 4;
  const pow = Math.pow(10, Math.floor(Math.log10(rough)));
  const step = [1, 2, 2.5, 5, 10].map(m => m * pow).find(s => s >= rough) ?? 10 * pow;
  const top = Math.ceil(max / step) * step;
  const ticks: number[] = [];
  for (let v = 0; v <= top + 1e-9; v += step) ticks.push(Math.round(v));
  return { top, ticks };
}

function fmt(n: number): string { return Math.round(n).toLocaleString('en-US'); }

function compact(n: number): string {
  return n >= 1000 ? (n / 1000).toFixed(1).replace(/\.0$/, '') + 'k' : String(Math.round(n));
}

function shortDate(date: string): string { return date.slice(8, 10) + '/' + date.slice(5, 7); }

function thaiDateOf(date: string): string {
  const [y, m, d] = date.split('-').map(Number);
  return new Date(y, m - 1, d).toLocaleDateString('th-TH', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
}
