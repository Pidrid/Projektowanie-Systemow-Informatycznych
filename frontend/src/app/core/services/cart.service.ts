import { Injectable, computed, signal } from '@angular/core';

import {
  Addon,
  CartItemRequest,
  DoughThickness,
  MenuCategory,
  PizzaSize,
} from '../models/api.models';

export interface CartEntry {
  key: string;
  menuItemId: number;
  name: string;
  category: MenuCategory;
  quantity: number;
  size?: PizzaSize;
  dough?: DoughThickness;
  addons: Addon[];
  unitPrice: number;
}

const CART_STORAGE_KEY = 'pizzaflow_cart';

@Injectable({ providedIn: 'root' })
export class CartService {
  private readonly entriesState = signal<CartEntry[]>(this.loadCart());
  private readonly couponCodeState = signal<string>('');

  readonly entries = this.entriesState.asReadonly();
  readonly couponCode = this.couponCodeState.asReadonly();

  readonly totalItems = computed(() =>
    this.entriesState().reduce((sum, entry) => sum + entry.quantity, 0),
  );

  readonly subtotalEstimate = computed(() =>
    this.entriesState().reduce((sum, entry) => sum + entry.unitPrice * entry.quantity, 0),
  );

  addItem(entry: Omit<CartEntry, 'key'>): void {
    const addonIds = entry.addons
      .map((addon) => addon.id)
      .sort((a, b) => a - b)
      .join(',');
    const key = `${entry.menuItemId}:${entry.size ?? ''}:${entry.dough ?? ''}:${addonIds}`;

    this.entriesState.update((current) => {
      const existing = current.find((item) => item.key === key);
      if (existing) {
        return current.map((item) =>
          item.key === key ? { ...item, quantity: item.quantity + entry.quantity } : item,
        );
      }
      return [...current, { ...entry, key }];
    });
    this.persistCart();
  }

  updateQuantity(key: string, quantity: number): void {
    if (quantity <= 0) {
      this.removeItem(key);
      return;
    }
    this.entriesState.update((current) =>
      current.map((item) => (item.key === key ? { ...item, quantity } : item)),
    );
    this.persistCart();
  }

  removeItem(key: string): void {
    this.entriesState.update((current) => current.filter((item) => item.key !== key));
    this.persistCart();
  }

  setCouponCode(code: string): void {
    this.couponCodeState.set(code.trim().toUpperCase());
  }

  clear(): void {
    this.entriesState.set([]);
    this.couponCodeState.set('');
    this.persistCart();
  }

  toCartItemRequests(): CartItemRequest[] {
    return this.entriesState().map((entry) => ({
      menuItemId: entry.menuItemId,
      quantity: entry.quantity,
      size: entry.size,
      dough: entry.dough,
      addonIds: entry.addons.map((addon) => addon.id),
    }));
  }

  private persistCart(): void {
    if (typeof sessionStorage !== 'undefined') {
      sessionStorage.setItem(CART_STORAGE_KEY, JSON.stringify(this.entriesState()));
    }
  }

  private loadCart(): CartEntry[] {
    if (typeof sessionStorage === 'undefined') {
      return [];
    }
    const raw = sessionStorage.getItem(CART_STORAGE_KEY);
    if (!raw) {
      return [];
    }
    try {
      const parsed = JSON.parse(raw) as CartEntry[];
      return Array.isArray(parsed) ? parsed : [];
    } catch {
      return [];
    }
  }
}
