import { CurrencyPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { CartSummary } from '../../core/models/api.models';
import { DOUGH_LABELS, PIZZA_SIZE_LABELS } from '../../core/models/order-labels';
import { CartEntry, CartService } from '../../core/services/cart.service';
import { ClientApiService } from '../../core/services/client-api.service';

@Component({
  selector: 'app-cart-page',
  imports: [CurrencyPipe, FormsModule, RouterLink],
  template: `
    <section class="space-y-6">
      <div class="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 class="text-3xl font-bold tracking-tight text-slate-900">Twój koszyk</h1>
          <p class="text-sm text-slate-600">Sprawdź pozycje, wpisz kod rabatowy i zweryfikuj minimalną kwotę zamówienia.</p>
        </div>
        <a routerLink="/" class="text-sm font-semibold text-[#c44727] hover:underline">
          ← Wróć do menu
        </a>
      </div>

      @if (cartService.entries().length === 0) {
        <div class="rounded-3xl border border-slate-200 bg-white p-10 text-center shadow-xs">
          <p class="text-lg font-semibold text-slate-800">Koszyk jest pusty</p>
          <p class="mt-1 text-sm text-slate-500">Dodaj pizzę, napój lub sos z menu pizzerii.</p>
          <a
            routerLink="/"
            class="mt-5 inline-flex rounded-2xl bg-[#e95c35] px-6 py-3 text-sm font-semibold text-white transition hover:bg-[#d24c27]"
          >
            Przeglądaj menu
          </a>
        </div>
      } @else {
        <div class="grid gap-6 lg:grid-cols-[1.35fr_0.9fr]">
          <div class="space-y-4">
            @for (entry of cartService.entries(); track entry.key) {
              <article class="flex flex-col gap-4 rounded-3xl border border-slate-200 bg-white p-5 shadow-xs sm:flex-row sm:items-center sm:justify-between">
                <div class="space-y-1">
                  <h2 class="text-lg font-bold text-slate-900">{{ entry.name }}</h2>
                  @if (entry.size && entry.dough) {
                    <p class="text-xs font-medium text-slate-500">
                      {{ sizeLabels[entry.size] }} · Ciasto: {{ doughLabels[entry.dough] }}
                    </p>
                  }
                  @if (entry.addons.length > 0) {
                    <p class="text-xs text-slate-600">
                      Dodatki:
                      @for (addon of entry.addons; track addon.id; let isLast = $last) {
                        <span>{{ addon.name }}{{ isLast ? '' : ', ' }}</span>
                      }
                    </p>
                  }
                  <p class="text-sm font-semibold text-[#c44727]">
                    {{ entry.unitPrice | currency: 'PLN' : 'symbol' : '1.2-2' }} / szt.
                  </p>
                </div>

                <div class="flex items-center justify-between gap-4 sm:justify-end">
                  <div class="flex items-center rounded-xl border border-slate-200 bg-slate-50">
                    <button
                      type="button"
                      (click)="changeQuantity(entry, entry.quantity - 1)"
                      aria-label="Zmniejsz ilość"
                      class="px-3 py-1.5 text-sm font-bold text-slate-700 hover:bg-slate-200/70"
                    >
                      -
                    </button>
                    <span class="min-w-8 text-center text-sm font-semibold">{{ entry.quantity }}</span>
                    <button
                      type="button"
                      (click)="changeQuantity(entry, entry.quantity + 1)"
                      aria-label="Zwiększ ilość"
                      class="px-3 py-1.5 text-sm font-bold text-slate-700 hover:bg-slate-200/70"
                    >
                      +
                    </button>
                  </div>
                  <button
                    type="button"
                    (click)="removeEntry(entry)"
                    class="text-xs font-semibold text-rose-600 hover:underline"
                  >
                    Usuń
                  </button>
                </div>
              </article>
            }
          </div>

          <aside class="h-fit space-y-5 rounded-3xl border border-slate-200 bg-white p-6 shadow-xs">
            <h2 class="text-xl font-bold text-slate-900">Podsumowanie</h2>

            <div>
              <label for="zoneSelect" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                Podgląd strefy dowozu
              </label>
              <select
                id="zoneSelect"
                [ngModel]="selectedZone()"
                (ngModelChange)="onZoneChange($event)"
                class="mt-1.5 w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5 text-sm"
              >
                <option [ngValue]="1">Strefa 1 (do 3 km · dowóz 6 PLN · min. 35 PLN)</option>
                <option [ngValue]="2">Strefa 2 (3–6 km · dowóz 12 PLN · min. 50 PLN)</option>
                <option [ngValue]="3">Strefa 3 (6–10 km · dowóz 18 PLN · min. 75 PLN)</option>
              </select>
            </div>

            <div>
              <label for="couponInput" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                Kod rabatowy
              </label>
              <div class="mt-1.5 flex gap-2">
                <input
                  id="couponInput"
                  type="text"
                  [(ngModel)]="couponInput"
                  placeholder="np. STUDENT15"
                  class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm uppercase"
                />
                <button
                  type="button"
                  (click)="applyCoupon()"
                  class="shrink-0 rounded-xl bg-slate-900 px-4 py-2 text-sm font-semibold text-white hover:bg-slate-700"
                >
                  Zastosuj
                </button>
              </div>
            </div>

            @if (couponError()) {
              <p class="rounded-xl bg-rose-50 px-3.5 py-2.5 text-xs font-medium text-rose-700">
                {{ couponError() }}
              </p>
            }

            @if (summary(); as s) {
              <div class="space-y-2 border-t border-slate-100 pt-4 text-sm">
                <div class="flex justify-between text-slate-600">
                  <span>Wartość produktów</span>
                  <span>{{ s.subtotal | currency: 'PLN' : 'symbol' : '1.2-2' }}</span>
                </div>
                @if (s.discount > 0) {
                  <div class="flex justify-between font-medium text-emerald-700">
                    <span>Rabat ({{ s.couponCode }})</span>
                    <span>-{{ s.discount | currency: 'PLN' : 'symbol' : '1.2-2' }}</span>
                  </div>
                }
                <div class="flex justify-between text-slate-600">
                  <span>Szacowany dowóz</span>
                  <span>{{ s.deliveryFee | currency: 'PLN' : 'symbol' : '1.2-2' }}</span>
                </div>
                <div class="flex justify-between border-t border-slate-100 pt-2 text-base font-bold text-slate-900">
                  <span>Razem</span>
                  <span>{{ s.total | currency: 'PLN' : 'symbol' : '1.2-2' }}</span>
                </div>
                <p
                  [class]="s.meetsMinimumOrder ? 'text-emerald-700 bg-emerald-50' : 'text-amber-800 bg-amber-50'"
                  class="mt-2 rounded-xl px-3 py-2 text-xs font-medium"
                >
                  {{ s.message }} (minimum strefy: {{ s.minimumOrderAmount | currency: 'PLN' : 'symbol' : '1.2-2' }})
                </p>
              </div>
            }

            <button
              type="button"
              [disabled]="validating() || !summary()?.meetsMinimumOrder"
              (click)="goToCheckout()"
              class="w-full rounded-2xl bg-[#e95c35] px-5 py-3.5 text-sm font-semibold text-white shadow-sm transition hover:bg-[#d24c27] disabled:cursor-not-allowed disabled:bg-slate-300"
            >
              Przejdź do dostawy →
            </button>
          </aside>
        </div>
      }
    </section>
  `,
})
export class CartPageComponent implements OnInit {
  readonly cartService = inject(CartService);
  private readonly clientApi = inject(ClientApiService);
  private readonly router = inject(Router);

  readonly sizeLabels = PIZZA_SIZE_LABELS;
  readonly doughLabels = DOUGH_LABELS;

  readonly selectedZone = signal<number>(1);
  readonly summary = signal<CartSummary | null>(null);
  readonly validating = signal<boolean>(false);
  readonly couponError = signal<string | null>(null);

  couponInput = this.cartService.couponCode();

  ngOnInit(): void {
    this.revalidateCart();
  }

  changeQuantity(entry: CartEntry, newQuantity: number): void {
    this.cartService.updateQuantity(entry.key, newQuantity);
    this.revalidateCart();
  }

  removeEntry(entry: CartEntry): void {
    this.cartService.removeItem(entry.key);
    this.revalidateCart();
  }

  onZoneChange(zoneCode: number): void {
    this.selectedZone.set(Number(zoneCode));
    this.revalidateCart();
  }

  applyCoupon(): void {
    this.cartService.setCouponCode(this.couponInput);
    this.revalidateCart();
  }

  goToCheckout(): void {
    void this.router.navigate(['/checkout']);
  }

  private revalidateCart(): void {
    const items = this.cartService.toCartItemRequests();
    if (items.length === 0) {
      this.summary.set(null);
      return;
    }

    this.validating.set(true);
    this.couponError.set(null);

    const code = this.cartService.couponCode();
    this.clientApi
      .validateCart({
        items,
        couponCode: code || null,
        deliveryZoneCode: this.selectedZone(),
      })
      .subscribe({
        next: (result) => {
          this.summary.set(result);
          this.validating.set(false);
        },
        error: (err) => {
          this.couponError.set(err?.error?.message ?? 'Nieprawidłowy lub nieaktywny kod rabatowy.');
          if (code) {
            this.cartService.setCouponCode('');
            this.couponInput = '';
            this.revalidateWithoutCoupon();
          } else {
            this.validating.set(false);
          }
        },
      });
  }

  private revalidateWithoutCoupon(): void {
    this.clientApi
      .validateCart({
        items: this.cartService.toCartItemRequests(),
        couponCode: null,
        deliveryZoneCode: this.selectedZone(),
      })
      .subscribe({
        next: (result) => {
          this.summary.set(result);
          this.validating.set(false);
        },
        error: () => {
          this.validating.set(false);
        },
      });
  }
}
