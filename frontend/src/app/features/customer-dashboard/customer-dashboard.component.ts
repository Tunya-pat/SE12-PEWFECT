import { CommonModule } from '@angular/common';
import { Component, DestroyRef, EventEmitter, inject, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { apiError } from '../../core/api/api-http';
import { ShopApiService } from '../../core/api/shop.service';
import { Shop } from '../../models/shop-admin.model';
import { SiteHeaderComponent } from '../../shared/site-header/site-header.component';

@Component({
  selector: 'app-customer-dashboard',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SiteHeaderComponent],
  templateUrl: './customer-dashboard.component.html',
  styleUrl: './customer-dashboard.component.css'
})
export class CustomerDashboardComponent {
  private readonly api = inject(ShopApiService);
  private readonly destroyRef = inject(DestroyRef);
  @Output() navigate = new EventEmitter<'help'>();
  @Output() notify = new EventEmitter<string>();

  searchTerm = '';
  service = 'all';
  searched = false;
  shops: Shop[] = [];
  loadingShops = false;
  shopError = '';

  constructor() { this.loadShops(); }

  loadShops(): void {
    this.loadingShops = true;
    this.shopError = '';
    this.api.shops().pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.loadingShops = false)).subscribe({
      next: shops => this.shops = shops,
      error: error => this.shopError = apiError(error, 'โหลดรายชื่อร้านค้าไม่สำเร็จ')
    });
  }

  get visibleShops(): Shop[] {
    if (!this.searched) return this.shops;
    const term = this.searchTerm.trim().toLocaleLowerCase();
    return this.shops.filter(shop => (this.service === 'all' || shop.category === this.service) &&
      (!term || `${shop.name} ${shop.address ?? ''}`.toLocaleLowerCase().includes(term)));
  }

  search(): void {
    this.searched = true;
    document.getElementById('recommended-shops')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  selectCategory(category: 'grooming' | 'boarding' | 'all'): void {
    this.service = category;
    this.search();
  }

  previewNotice(): void { this.notify.emit('รายละเอียดบริการส่วนนี้กำลังเตรียมเปิดให้ใช้งาน'); }
}
