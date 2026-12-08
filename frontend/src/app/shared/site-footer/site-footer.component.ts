import { Component, EventEmitter, Input, Output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { shopDashboardPath } from '../../page-paths';
import { customerAccountLink, customerHelpLink, customerServiceMenu } from '../customer-navigation';
import { shopAccountLink, shopHelpLink, shopServiceMenu, ShopNavigationDestination } from '../shop-navigation';

@Component({
  selector: 'app-site-footer',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './site-footer.component.html',
  styles: [`
    .footer-grid address { font-style: normal; }
    .footer-grid .unavailable { display: block; padding: 2px 0; font-size: 11px; opacity: .6; }
    .footer-grid a { max-width: 100%; overflow-wrap: anywhere; }
    .footer-grid nav button {
      display: block;
      max-width: 100%;
      padding: 2px 0;
      border: 0;
      background: transparent;
      color: var(--color-text-muted);
      font-size: 11px;
      text-align: start;
    }
    .footer-grid nav button:hover { color: var(--color-primary-strong); }
    @media (max-width: 480px) {
      .footer-grid { grid-template-columns: 1fr; }
    }
  `]
})
export class SiteFooterComponent {
  @Input() shop = false;
  @Output() shopNavigate = new EventEmitter<ShopNavigationDestination>();
  @Output() notify = new EventEmitter<string>();

  readonly customerServiceMenu = customerServiceMenu;
  readonly customerHelpLink = customerHelpLink;
  readonly customerAccountLink = customerAccountLink;
  readonly shopDashboardPath = shopDashboardPath;
  readonly shopServiceMenu = shopServiceMenu;
  readonly shopHelpLink = shopHelpLink;
  readonly shopAccountLink = shopAccountLink;
  readonly year = new Date().getFullYear();
}
