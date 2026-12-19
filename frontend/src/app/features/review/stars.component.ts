import { Component, Input } from '@angular/core';

/** แสดงคะแนนเป็นดาว (อ่านอย่างเดียว) เช่น ★★★★☆ 4.2 */
@Component({
  selector: 'app-stars',
  standalone: true,
  template: `
    <span class="stars" [attr.aria-label]="'คะแนน ' + (value ?? 0) + ' จาก 5'">
      <span class="stars-on" aria-hidden="true">{{ '★'.repeat(rounded) }}</span><span class="stars-off" aria-hidden="true">{{ '★'.repeat(5 - rounded) }}</span>
      @if (showNumber && value !== null) { <b>{{ value.toFixed(1) }}</b> }
    </span>
  `
})
export class StarsComponent {
  @Input() value: number | null = 0;
  @Input() showNumber = false;
  get rounded(): number { return Math.max(0, Math.min(5, Math.round(this.value ?? 0))); }
}
