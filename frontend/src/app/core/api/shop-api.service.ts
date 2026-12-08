import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';

export interface Shop {
  id: number;
  name: string;
  location?: string;
  category?: 'grooming' | 'boarding';
  maxQueue: number;
  openTime?: string;
  endTime?: string;
}

@Injectable({ providedIn: 'root' })
export class ShopApi {
  private readonly http = inject(HttpClient);

  shops() { return this.http.get<Shop[]>('/api/shops'); }
}
