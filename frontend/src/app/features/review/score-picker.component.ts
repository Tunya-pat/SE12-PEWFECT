import { Component, EventEmitter, Input, Output } from '@angular/core';

/** ปุ่มเลือกคะแนน 1–5 (ดาว) ใช้ทั้งฟอร์มรีวิวร้านและฟอร์มประเมินสัตว์เลี้ยง */
@Component({
  selector: 'app-score-picker',
  standalone: true,
  template: `
    <div class="score-picker" role="radiogroup" [attr.aria-label]="label">
      @for (n of scores; track n) {
        <button type="button" role="radio" [class.on]="n <= (hover || value)" [attr.aria-checked]="n === value"
          [attr.aria-label]="n + ' ดาว'" [disabled]="disabled"
          (click)="valueChange.emit(n)" (mouseenter)="hover = n" (mouseleave)="hover = 0">★</button>
      }
      <span class="score-picker-text">{{ value ? value + '/5' : 'ยังไม่ได้เลือก' }}</span>
    </div>
  `
})
export class ScorePickerComponent {
  @Input() value = 0;
  @Input() label = 'คะแนน';
  @Input() disabled = false;
  @Output() valueChange = new EventEmitter<number>();
  readonly scores = [1, 2, 3, 4, 5];
  hover = 0;
}
