import { Component, EventEmitter, Input, Output } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { RememberMenuGroupDirective } from '../remember-menu-group.directive';
import { shopMenuGroups, ShopNavigationDestination, ShopPage } from '../shop-navigation';

@Component({
  selector: 'app-shop-sidebar',
  imports: [RouterLink, RouterLinkActive, RememberMenuGroupDirective],
  templateUrl: './shop-sidebar.component.html',
  styleUrl: './shop-sidebar.component.css'
})
export class ShopSidebarComponent {
  @Input({ required: true }) page!: ShopPage;
  @Output() shopNavigate = new EventEmitter<ShopNavigationDestination>();
  @Output() notify = new EventEmitter<string>();

  readonly groups = shopMenuGroups;
  expanded = false;

  navigate(destination: ShopNavigationDestination): void {
    this.expanded = false;
    this.shopNavigate.emit(destination);
  }
}
