import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Product, ProductOrder } from '../../models/shop-admin.model';

export interface ProductFilter {
  shopId?: string;
  category?: string;
  petType?: string;
  q?: string;
  includeInactive?: boolean;
}

/** S9 — API สินค้าหน้าร้านและคำสั่งซื้อสินค้า */
@Injectable({ providedIn: 'root' })
export class StoreApiService {
  private readonly http = inject(HttpClient);

  products(filter: ProductFilter = {}) {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(filter)) {
      if (value !== undefined && value !== null && value !== '') params = params.set(key, String(value));
    }
    return this.http.get<Product[]>('/api/products', { params });
  }
  product(id: string) { return this.http.get<Product>(`/api/products/${id}`); }
  createProduct(body: Product) { return this.http.post<Product>('/api/products', body); }
  updateProduct(id: string, body: Product) { return this.http.put<Product>(`/api/products/${id}`, body); }
  deleteProduct(id: string) { return this.http.delete<void>(`/api/products/${id}`); }

  placeOrder(body: { userId?: string; customerName: string; phone: string; items: { productId: string; quantity: number }[] }) {
    return this.http.post<ProductOrder>('/api/product-orders', body);
  }
  orders(shopId = '') {
    let params = new HttpParams();
    if (shopId) params = params.set('shopId', shopId);
    return this.http.get<ProductOrder[]>('/api/product-orders', { params });
  }
  cancelOrder(id: string) { return this.http.post<ProductOrder>(`/api/product-orders/${id}/cancel`, {}); }
}
