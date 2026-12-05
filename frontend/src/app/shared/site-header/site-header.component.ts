import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { UiStateService } from '../../core/ui-state.service';

@Component({ selector: 'app-site-header', standalone: true, imports: [RouterLink, RouterLinkActive], templateUrl: './site-header.component.html' })
export class SiteHeaderComponent {
  readonly ui = inject(UiStateService);
}
