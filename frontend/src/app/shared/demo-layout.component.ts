import { Component, inject, Input } from '@angular/core';
import { ActivatedRoute, Router, RouterOutlet } from '@angular/router';
import { TRACKING_ROLE } from '../core/current-user.service';
import { UiStateService } from '../core/ui-state.service';
import { pagePaths } from '../page-paths';
import { ChatDockComponent } from './chat-dock/chat-dock.component';
import { SiteHeaderComponent } from './site-header/site-header.component';
import { SiteFooterComponent } from './site-footer/site-footer.component';
import { ShopSidebarComponent } from './shop-sidebar/shop-sidebar.component';
import type { ShopNavigationDestination } from './shop-navigation';

@Component({
  imports: [RouterOutlet, ChatDockComponent, SiteHeaderComponent, SiteFooterComponent, ShopSidebarComponent],
  template: `
    <div class="site-shell" [class.shop-portal]="staffTracking || shopAdminPage">
      <app-site-header class="shop-portal-header"
        [showDemoLinks]="showDemoLinks"
        [shopPage]="shopAdminPage ? 'management' : staffTracking ? 'tracking' : null"
        (notify)="ui.notify($event)" />
      @if (staffTracking || shopAdminPage) {
        <app-shop-sidebar [page]="shopAdminPage ? 'management' : 'tracking'"
          (shopNavigate)="navigateShop($event)" (notify)="ui.notify($event)" />
      }
      <main><router-outlet /></main>
      <app-site-footer class="shop-portal-footer" [shop]="staffTracking || shopAdminPage" (shopNavigate)="navigateShop($event)" (notify)="ui.notify($event)" />
      <app-chat-dock />
      @if (ui.toast(); as message) {
        <div class="toast" role="status">{{ message }}
          <button type="button" (click)="ui.notify('')" aria-label="ปิดข้อความ">×</button>
        </div>
      }
    </div>
  `
})
export class DemoLayoutComponent {
  @Input() showDemoLinks = false;
  readonly staffTracking = inject(TRACKING_ROLE) === 'STAFF';
  readonly shopAdminPage = inject(ActivatedRoute).snapshot.data['shopAdminPage'] === true;
  readonly ui = inject(UiStateService);
  private readonly router = inject(Router);

  navigateShop(view: ShopNavigationDestination): void {
    void this.router.navigateByUrl(pagePaths[view]);
  }
}
