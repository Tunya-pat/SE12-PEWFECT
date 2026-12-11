import { Component } from '@angular/core';
import { CurrentUserService, TRACKING_ROLE } from '../../core/current-user.service';
import { ChatDockComponent } from './chat-dock.component';

/** กล่องแชทมุมขวาล่างในนามพนักงานร้าน (ใช้ในหน้าที่อยู่นอก /shop/** เช่นหน้าการเงินร้านค้า) */
@Component({
  selector: 'app-staff-chat-dock',
  standalone: true,
  imports: [ChatDockComponent],
  providers: [{ provide: TRACKING_ROLE, useValue: 'STAFF' }, CurrentUserService],
  template: '<app-chat-dock />'
})
export class StaffChatDockComponent {}
