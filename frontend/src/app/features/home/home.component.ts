import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { SERVICES } from '../../models/site.model';
import { UiStateService } from '../../core/ui-state.service';

@Component({ selector: 'app-home', standalone: true, imports: [CommonModule, RouterLink], templateUrl: './home.component.html' })
export class HomeComponent {
  readonly ui = inject(UiStateService);
  readonly services = SERVICES;
  imageFailed = false;
}
