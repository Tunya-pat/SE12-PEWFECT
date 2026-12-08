import { Component, Input, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { SERVICES, Service } from '../../models/site.model';
import { UiStateService } from '../../core/ui-state.service';

/** /services แสดงทุกบริการ, /services/:slug เปิดรายละเอียดของบริการนั้น */
@Component({ selector: 'app-services', standalone: true, imports: [CommonModule, RouterLink], templateUrl: './services.component.html' })
export class ServicesComponent {
  readonly ui = inject(UiStateService);
  readonly services = SERVICES;
  selectedService: Service | null = null;

  /** รับค่า :slug จาก URL อัตโนมัติ (withComponentInputBinding ใน main.ts) */
  @Input() set slug(value: string | undefined) {
    this.currentSlug = value ?? '';
    this.selectedService = this.services.find(s => s.slug === value) ?? null;
  }
  get slug(): string { return this.currentSlug; }
  private currentSlug = '';
}
