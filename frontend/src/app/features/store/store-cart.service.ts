import { Injectable, computed, signal } from '@angular/core';
import { Product } from '../../models/shop-admin.model';

export interface CartLine { product: Product; quantity: number; }

/** ตะกร้าสินค้าของหน้า /store (อยู่ในหน่วยความจำ ไม่ยุ่งกับสถานะของหน้าอื่น) */
@Injectable({ providedIn: 'root' })
export class StoreCartService {
  readonly lines = signal<CartLine[]>([]);
  readonly count = computed(() => this.lines().reduce((n, l) => n + l.quantity, 0));
  readonly total = computed(() => this.lines().reduce((n, l) => n + l.quantity * l.product.price, 0));

  add(p: Product, qty = 1): void {
    this.lines.update(ls => {
      const found = ls.find(l => l.product.id === p.id);
      if (found) return ls.map(l => (l === found ? { ...l, quantity: Math.min(l.quantity + qty, p.stock) } : l));
      return [...ls, { product: p, quantity: Math.min(qty, p.stock) }];
    });
  }

  setQty(id: string | undefined, qty: number): void {
    this.lines.update(ls => ls
      .map(l => (l.product.id === id ? { ...l, quantity: Math.min(qty, l.product.stock) } : l))
      .filter(l => l.quantity > 0));
  }

  clear(): void { this.lines.set([]); }
}
