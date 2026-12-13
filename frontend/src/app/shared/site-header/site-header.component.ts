import { Component, EventEmitter, Input, Output } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { customerAccountLink, customerHelpLink, customerServiceMenu } from '../customer-navigation';
import { shopAccountLink, shopHelpLink, shopServiceMenu, ShopNavigationDestination } from '../shop-navigation';

@Component({
  selector: 'app-site-header',
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './site-header.component.html',
  styleUrl: './site-header.component.css'
})
export class SiteHeaderComponent {
  readonly customerServiceMenu = customerServiceMenu;
  readonly customerHelpLink = customerHelpLink;
  readonly customerAccountLink = customerAccountLink;
  readonly shopServiceMenu = shopServiceMenu;
  readonly shopHelpLink = shopHelpLink;
  readonly shopAccountLink = shopAccountLink;

  @Input() homeActive = false;
  @Input() helpActive = false;
  @Input() showDemoLinks = false;
  @Input() shopPage: 'dashboard' | 'account' | 'shopDetails' | 'verify' | 'help' | 'shopPayments' | 'shopPayouts' | 'tracking' | 'management' | null = null;
  @Output() shopNavigate = new EventEmitter<ShopNavigationDestination>();
  @Output() notify = new EventEmitter<string>();
}
