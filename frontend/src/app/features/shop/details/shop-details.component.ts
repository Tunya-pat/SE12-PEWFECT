import { Component, inject, OnInit, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { PortalApi, ShopDetails } from '../../../core/api/portal-api.service';
import { apiError } from '../../../core/api/api-http';
import { finalize } from 'rxjs';

@Component({
  selector: 'app-shop-details',
  imports: [FormsModule],
  templateUrl: './shop-details.component.html',
  styleUrl: './shop-details.component.css'
})
export class ShopDetailsComponent implements OnInit {
  private readonly api = inject(PortalApi);
  readonly saving = signal(false);
  readonly verify = output<void>();
  readonly serviceOptions = ['อาบน้ำสัตว์เลี้ยง', 'ตัดขน / แต่งทรง', 'สปาและบำรุงขน',
    'ตัดเล็บและเช็ดหู', 'รับฝากเลี้ยงรายวัน', 'รับฝากเลี้ยงค้างคืน'];
  readonly readingPhoto = signal(false);
  readonly photo = signal<ShopDetails['photo']>(null);
  readonly photoError = signal('');
  readonly status = signal<{ text: string; error: boolean } | null>(null);

  name = '';
  description = '';
  address = '';
  mapLink = '';
  services: string[] = [];

  ngOnInit(): void {
    this.api.shop().subscribe({
      next: details => {
        if (!details) return;
        this.name = details.name;
        this.description = details.description;
        this.address = details.address;
        this.mapLink = details.mapLink;
        this.services = details.services;
        this.photo.set(details.photo);
      },
      error: error => this.status.set({ text: apiError(error, 'โหลดข้อมูลร้านค้าไม่สำเร็จ'), error: true })
    });
  }

  get mapUrl(): string | null {
    try {
      const url = new URL(this.mapLink.trim());
      if (url.protocol !== 'https:' || url.username || url.password) return null;
      const path = url.pathname;
      if (url.hostname === 'maps.app.goo.gl' || url.hostname === 'maps.google.com' ||
        (url.hostname === 'goo.gl' && path.startsWith('/maps/')) ||
        ((url.hostname === 'www.google.com' || url.hostname === 'www.google.co.th') && /^\/maps(?:\/|$)/.test(path))) {
        return url.href;
      }
    } catch {
      return null;
    }
    return null;
  }

  toggleService(service: string, checked: boolean): void {
    this.services = checked ? [...this.services, service] : this.services.filter(item => item !== service);
    this.status.set(null);
  }

  pickPhoto(input: HTMLInputElement): void {
    const file = input.files?.item(0);
    input.value = '';
    if (!file) return;
    this.photoError.set('');
    this.status.set(null);
    if (!['image/jpeg', 'image/png'].includes(file.type) || !file.size || file.size > 2 * 1024 * 1024) {
      this.photoError.set('เลือกไฟล์ JPG หรือ PNG ขนาดไม่เกิน 2 MB');
      return;
    }

    const reader = new FileReader();
    this.readingPhoto.set(true);
    reader.onload = () => {
      if (typeof reader.result === 'string') this.photo.set({ name: file.name, url: reader.result });
    };
    reader.onerror = () => this.photoError.set('อ่านรูปภาพไม่สำเร็จ');
    reader.onloadend = () => this.readingPhoto.set(false);
    reader.readAsDataURL(file);
  }

  removePhoto(): void {
    this.photo.set(null);
    this.photoError.set('');
    this.status.set(null);
  }

  save(): void {
    const mapLink = this.mapUrl;
    if (!this.name.trim() || !this.description.trim() || !this.address.trim() || !mapLink || !this.services.length) {
      this.status.set({ text: 'กรอกข้อมูลที่จำเป็น เลือกบริการอย่างน้อยหนึ่งรายการ และระบุลิงก์ Google Maps ให้ถูกต้อง', error: true });
      return;
    }
    const details: ShopDetails = {
      name: this.name.trim(), description: this.description.trim(), address: this.address.trim(),
      mapLink, services: this.services, photo: this.photo()
    };
    if (this.saving()) return;
    this.saving.set(true);
    this.api.saveShop(details).pipe(finalize(() => this.saving.set(false))).subscribe({
      next: () => this.status.set({ text: 'บันทึกข้อมูลร้านค้าแล้ว', error: false }),
      error: error => this.status.set({ text: apiError(error, 'บันทึกข้อมูลร้านค้าไม่สำเร็จ'), error: true })
    });
  }
}
