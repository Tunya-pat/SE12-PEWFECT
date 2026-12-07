import { CommonModule } from '@angular/common';
import { Component, DestroyRef, EventEmitter, inject, Input, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import { apiError } from '../../core/api/api-http';
import { Shop, ShopApi } from '../../core/api/shop-api.service';

type Destination = 'myAccount' | 'choose' | 'login' | 'register' | 'help' | 'account';

@Component({
  selector: 'app-customer-dashboard',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './customer-dashboard.component.html',
  styleUrl: './customer-dashboard.component.css'
})
export class CustomerDashboardComponent {
  private readonly api = inject(ShopApi);
  private readonly destroyRef = inject(DestroyRef);
  @Input() signedIn = false;
  @Input() sessionReady = true;
  @Output() navigate = new EventEmitter<Destination>();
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
      (!term || `${shop.name} ${shop.location ?? ''}`.toLocaleLowerCase().includes(term)));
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
