import { CurrencyPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import {
  AddressResponse,
  CartSummary,
  DeliveryEstimateResponse,
  PaymentMethod,
} from '../../core/models/api.models';
import { AuthService } from '../../core/services/auth.service';
import { CartService } from '../../core/services/cart.service';
import { ClientApiService } from '../../core/services/client-api.service';

@Component({
  selector: 'app-checkout-page',
  imports: [CurrencyPipe, FormsModule, RouterLink],
  template: `
    <section class="space-y-6">
      <div class="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 class="text-3xl font-bold tracking-tight text-slate-900">Dostawa i płatność</h1>
          <p class="text-sm text-slate-600">Zweryfikuj adres dostawy, strefę i złóż zamówienie do kuchni.</p>
        </div>
        <a routerLink="/cart" class="text-sm font-semibold text-[#c44727] hover:underline">← Wróć do koszyka</a>
      </div>

      @if (cartService.entries().length === 0) {
        <div class="rounded-3xl border border-slate-200 bg-white p-8 text-center">
          <p class="font-semibold text-slate-800">Twój koszyk jest pusty.</p>
          <a routerLink="/" class="mt-4 inline-flex rounded-xl bg-[#e95c35] px-5 py-2.5 text-sm font-semibold text-white">
            Wróć do menu
          </a>
        </div>
      } @else {
        <div class="grid gap-6 lg:grid-cols-[1.25fr_0.9fr]">
          <form (ngSubmit)="submitOrder()" class="space-y-6 rounded-3xl border border-slate-200 bg-white p-6 shadow-xs">
            @if (savedAddresses().length > 0) {
              <div>
                <p class="text-xs font-semibold uppercase tracking-wider text-slate-500">Zapisane adresy</p>
                <div class="mt-2 flex flex-wrap gap-2">
                  @for (addr of savedAddresses(); track addr.id) {
                    <button
                      type="button"
                      (click)="applySavedAddress(addr)"
                      class="rounded-xl border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-100"
                    >
                      {{ addr.street }} {{ addr.houseNumber }}, {{ addr.city }}
                    </button>
                  }
                </div>
              </div>
            }

            <div class="grid gap-4 sm:grid-cols-2">
              <div class="sm:col-span-2">
                <label for="street" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Ulica
                </label>
                <input
                  id="street"
                  name="street"
                  type="text"
                  required
                  [(ngModel)]="address.street"
                  class="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
                />
              </div>
              <div>
                <label for="houseNumber" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Numer domu
                </label>
                <input
                  id="houseNumber"
                  name="houseNumber"
                  type="text"
                  required
                  [(ngModel)]="address.houseNumber"
                  class="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
                />
              </div>
              <div>
                <label for="apartmentNumber" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Mieszkanie (opcjonalnie)
                </label>
                <input
                  id="apartmentNumber"
                  name="apartmentNumber"
                  type="text"
                  [(ngModel)]="address.apartmentNumber"
                  class="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
                />
              </div>
              <div>
                <label for="postalCode" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Kod pocztowy (NN-NNN)
                </label>
                <input
                  id="postalCode"
                  name="postalCode"
                  type="text"
                  required
                  pattern="[0-9]{2}-[0-9]{3}"
                  placeholder="50-001"
                  [(ngModel)]="address.postalCode"
                  class="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
                />
              </div>
              <div>
                <label for="city" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Miasto
                </label>
                <input
                  id="city"
                  name="city"
                  type="text"
                  required
                  [(ngModel)]="address.city"
                  class="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
                />
              </div>
            </div>

            <div class="flex flex-wrap items-center gap-3">
              <button
                type="button"
                (click)="checkDeliveryZone()"
                [disabled]="estimating()"
                class="rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-slate-700 disabled:opacity-60"
              >
                {{ estimating() ? 'Sprawdzanie strefy...' : 'Sprawdź strefę dowozu' }}
              </button>
              @if (authService.role() === 'CUSTOMER') {
                <label class="flex items-center gap-2 text-xs text-slate-600">
                  <input type="checkbox" name="saveAddress" [(ngModel)]="saveAddressToProfile" class="accent-[#e95c35]" />
                  Zapisz adres na koncie
                </label>
              }
            </div>

            @if (deliveryEstimate(); as est) {
              <div
                [class]="est.fallbackUsed ? 'border-amber-300 bg-amber-50 text-amber-950' : 'border-emerald-200 bg-emerald-50 text-emerald-950'"
                class="rounded-2xl border p-4 text-sm"
              >
                <p class="font-semibold">
                  Strefa {{ est.zoneCode }} · Dowóz: {{ est.deliveryFee | currency: 'PLN' : 'symbol' : '1.2-2' }} · Czas trasy: ~{{ est.routeMinutes }} min
                </p>
                <p class="mt-1 text-xs">{{ est.message }}</p>
              </div>
            }

            @if (authService.role() !== 'CUSTOMER') {
              <div class="grid gap-4 border-t border-slate-100 pt-4 sm:grid-cols-2">
                <div>
                  <label for="guestName" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                    Imię i nazwisko
                  </label>
                  <input
                    id="guestName"
                    name="customerName"
                    type="text"
                    required
                    [(ngModel)]="customerName"
                    class="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
                  />
                </div>
                <div>
                  <label for="guestPhone" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                    Telefon kontaktowy
                  </label>
                  <input
                    id="guestPhone"
                    name="customerPhone"
                    type="tel"
                    required
                    [(ngModel)]="customerPhone"
                    class="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
                  />
                </div>
                <div class="sm:col-span-2">
                  <label for="guestEmail" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                    E-mail (opcjonalnie)
                  </label>
                  <input
                    id="guestEmail"
                    name="customerEmail"
                    type="email"
                    [(ngModel)]="customerEmail"
                    class="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
                  />
                </div>
              </div>
            }

            <div class="grid gap-4 border-t border-slate-100 pt-4 sm:grid-cols-2">
              <div>
                <label for="paymentMethod" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Metoda płatności
                </label>
                <select
                  id="paymentMethod"
                  name="paymentMethod"
                  [(ngModel)]="paymentMethod"
                  class="mt-1.5 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-sm"
                >
                  <option value="CASH">Gotówka przy odbiorze</option>
                  <option value="CARD_ON_DELIVERY">Karta przy odbiorze</option>
                </select>
              </div>
              <div>
                <label for="notes" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Uwagi dla kuchni / kuriera
                </label>
                <input
                  id="notes"
                  name="customerNotes"
                  type="text"
                  placeholder="np. kod do domofonu 42"
                  [(ngModel)]="customerNotes"
                  class="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
                />
              </div>
            </div>

            @if (errorMessage()) {
              <p class="rounded-xl bg-rose-50 px-4 py-3 text-sm font-medium text-rose-700">{{ errorMessage() }}</p>
            }

            <button
              type="submit"
              [disabled]="submitting() || (cartSummary() !== null && !cartSummary()!.meetsMinimumOrder)"
              class="w-full rounded-2xl bg-[#e95c35] px-6 py-3.5 text-sm font-semibold text-white shadow-sm transition hover:bg-[#d24c27] disabled:cursor-not-allowed disabled:bg-slate-300"
            >
              {{ submitting() ? 'Wysyłanie zamówienia...' : 'Złóż zamówienie' }}
            </button>
          </form>

          <aside class="h-fit space-y-4 rounded-3xl border border-slate-200 bg-white p-6 shadow-xs">
            <h2 class="text-xl font-bold text-slate-900">Twoje zamówienie</h2>
            <ul class="divide-y divide-slate-100 text-sm">
              @for (entry of cartService.entries(); track entry.key) {
                <li class="flex justify-between py-2.5">
                  <span>{{ entry.quantity }}x {{ entry.name }}</span>
                  <span class="font-semibold">
                    {{ entry.unitPrice * entry.quantity | currency: 'PLN' : 'symbol' : '1.2-2' }}
                  </span>
                </li>
              }
            </ul>

            @if (cartSummary(); as summary) {
              <div class="space-y-2 border-t border-slate-100 pt-3 text-sm">
                <div class="flex justify-between text-slate-600">
                  <span>Produkty</span>
                  <span>{{ summary.subtotal | currency: 'PLN' : 'symbol' : '1.2-2' }}</span>
                </div>
                @if (summary.discount > 0) {
                  <div class="flex justify-between text-emerald-700">
                    <span>Rabat ({{ summary.couponCode }})</span>
                    <span>-{{ summary.discount | currency: 'PLN' : 'symbol' : '1.2-2' }}</span>
                  </div>
                }
                <div class="flex justify-between text-slate-600">
                  <span>Dowóz</span>
                  <span>{{ summary.deliveryFee | currency: 'PLN' : 'symbol' : '1.2-2' }}</span>
                </div>
                <div class="flex justify-between border-t border-slate-100 pt-2 text-base font-bold text-slate-900">
                  <span>Do zapłaty</span>
                  <span>{{ summary.total | currency: 'PLN' : 'symbol' : '1.2-2' }}</span>
                </div>
                @if (!summary.meetsMinimumOrder) {
                  <p class="rounded-xl bg-amber-50 px-3 py-2 text-xs font-medium text-amber-800">
                    Kwota po rabacie jest niższa niż minimum dla wybranej strefy ({{ summary.minimumOrderAmount | currency: 'PLN' : 'symbol' : '1.2-2' }}).
                  </p>
                }
              </div>
            }
          </aside>
        </div>
      }
    </section>
  `,
})
export class CheckoutPageComponent implements OnInit {
  readonly authService = inject(AuthService);
  readonly cartService = inject(CartService);
  private readonly clientApi = inject(ClientApiService);
  private readonly router = inject(Router);

  readonly savedAddresses = signal<AddressResponse[]>([]);
  readonly deliveryEstimate = signal<DeliveryEstimateResponse | null>(null);
  readonly cartSummary = signal<CartSummary | null>(null);
  readonly estimating = signal<boolean>(false);
  readonly submitting = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);

  address = {
    street: 'Wittiga',
    houseNumber: '6',
    apartmentNumber: '',
    postalCode: '51-628',
    city: 'Wroclaw',
  };
  saveAddressToProfile = false;
  customerName = '';
  customerPhone = '';
  customerEmail = '';
  paymentMethod: PaymentMethod = 'CASH';
  customerNotes = '';

  ngOnInit(): void {
    if (this.authService.role() === 'CUSTOMER') {
      this.clientApi.getAddresses().subscribe({
        next: (addresses) => this.savedAddresses.set(addresses),
      });
    }
    this.validateCartForZone(1);
  }

  applySavedAddress(addr: AddressResponse): void {
    this.address = {
      street: addr.street,
      houseNumber: addr.houseNumber,
      apartmentNumber: addr.apartmentNumber ?? '',
      postalCode: addr.postalCode,
      city: addr.city,
    };
    this.checkDeliveryZone();
  }

  checkDeliveryZone(): void {
    this.estimating.set(true);
    this.errorMessage.set(null);
    this.clientApi.estimateDelivery(this.address).subscribe({
      next: (est) => {
        this.deliveryEstimate.set(est);
        this.estimating.set(false);
        this.validateCartForZone(est.zoneCode);
      },
      error: (err) => {
        this.estimating.set(false);
        this.errorMessage.set(err?.error?.message ?? 'Adres znajduje się poza zasięgiem dowozu (powyżej 10 km) lub jest niepoprawny.');
      },
    });
  }

  submitOrder(): void {
    this.submitting.set(true);
    this.errorMessage.set(null);

    if (this.authService.role() === 'CUSTOMER' && this.saveAddressToProfile) {
      this.clientApi.createAddress(this.address).subscribe();
    }

    this.clientApi
      .placeOrder({
        items: this.cartService.toCartItemRequests(),
        couponCode: this.cartService.couponCode() || null,
        deliveryAddress: {
          ...this.address,
          apartmentNumber: this.address.apartmentNumber || null,
        },
        paymentMethod: this.paymentMethod,
        customerName: this.authService.role() === 'CUSTOMER' ? null : this.customerName,
        customerPhone: this.authService.role() === 'CUSTOMER' ? null : this.customerPhone,
        customerEmail: this.authService.role() === 'CUSTOMER' ? null : this.customerEmail || null,
        customerNotes: this.customerNotes || null,
      })
      .subscribe({
        next: (response) => {
          this.submitting.set(false);
          this.cartService.clear();
          const cleanNumber = response.orderNumber.replace(/^#/, '');
          void this.router.navigate(['/status', cleanNumber], {
            queryParams: response.trackingToken ? { token: response.trackingToken } : {},
          });
        },
        error: (err) => {
          this.submitting.set(false);
          this.errorMessage.set(err?.error?.message ?? 'Nie udało się złożyć zamówienia.');
        },
      });
  }

  private validateCartForZone(zoneCode: number): void {
    const items = this.cartService.toCartItemRequests();
    if (items.length === 0) {
      return;
    }
    this.clientApi
      .validateCart({
        items,
        couponCode: this.cartService.couponCode() || null,
        deliveryZoneCode: zoneCode,
      })
      .subscribe({
        next: (summary) => this.cartSummary.set(summary),
      });
  }
}
