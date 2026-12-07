import { Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { SiteHeaderComponent } from './shared/site-header/site-header.component';
import { SiteFooterComponent } from './shared/site-footer/site-footer.component';
import { AuthDialogComponent } from './shared/auth-dialog/auth-dialog.component';
import { ChatDockComponent } from './shared/chat-dock/chat-dock.component';
import { UiStateService } from './core/ui-state.service';

/** โครงหน้าเว็บ: เมนู + เนื้อหาตาม URL (<router-outlet>) + ส่วนท้าย ดูตาราง URL ที่ app.routes.ts */
@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, SiteHeaderComponent, SiteFooterComponent, AuthDialogComponent, ChatDockComponent],
  templateUrl: './app.component.html'
})
export class AppComponent {
  readonly ui = inject(UiStateService);
}
