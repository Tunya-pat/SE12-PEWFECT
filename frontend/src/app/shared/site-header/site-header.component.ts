import { Component, EventEmitter, Input, Output } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { customerAccountLink, customerHelpLink, customerServiceMenu } from '../customer-navigation';
import type { ShopPage } from '../shop-navigation';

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

  @Input() homeActive = false;
  @Input() helpActive = false;
  @Input() showDemoLinks = false;
  @Input() shopPage: ShopPage | null = null;
  @Output() notify = new EventEmitter<string>();
}
