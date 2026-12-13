import { Component, Input } from '@angular/core';
import { PetInsightsComponent } from './pet-insights.component';

/** หน้าโปรไฟล์สัตว์เลี้ยงของพนักงานร้าน: /shop/pets/:petId (ฝั่งลูกค้าใช้ /my-pets/:id) */
@Component({
  selector: 'app-pet-profile',
  standalone: true,
  imports: [PetInsightsComponent],
  templateUrl: './pet-profile.component.html'
})
export class PetProfileComponent {
  /** รับ :petId จาก URL อัตโนมัติ (withComponentInputBinding) */
  @Input() petId?: string;
}
