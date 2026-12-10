import { CurrencyPipe } from '@angular/common';
import { Component, EventEmitter, Input, OnInit, Output, inject, signal } from '@angular/core';

import { Addon, DoughThickness, MenuItem, PizzaSize } from '../../core/models/api.models';
import { DOUGH_LABELS, PIZZA_SIZE_LABELS } from '../../core/models/order-labels';
import { CartService } from '../../core/services/cart.service';
import { ClientApiService } from '../../core/services/client-api.service';

@Component({
  selector: 'app-pizza-configurator-modal',
  imports: [CurrencyPipe],
  template: `
    <div
      class="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/60 p-4 backdrop-blur-xs"
      role="dialog"
      aria-modal="true"
      [attr.aria-label]="'Konfigurator pizzy ' + pizza.name"
    >
      <div class="max-h-[90vh] w-full max-w-lg overflow-y-auto rounded-3xl bg-white p-6 shadow-2xl">
        <div class="flex items-start justify-between gap-4 border-b border-slate-100 pb-4">
          <div>
            <p class="text-xs font-semibold uppercase tracking-wider text-[#c44727]">Konfigurator pizzy</p>
            <h2 class="mt-1 text-2xl font-bold text-slate-900">{{ pizza.name }}</h2>
            <p class="mt-1 text-sm text-slate-500">{{ pizza.ingredientsDescription }}</p>
          </div>
          <button
            type="button"
            (click)="closed.emit()"
            aria-label="Zamknij konfigurator"
            class="rounded-full border border-slate-200 px-3 py-1 text-sm font-medium text-slate-600 hover:bg-slate-100"
          >
            Zamknij
          </button>
        </div>

        <div class="mt-5 space-y-5">
          <div>
            <p class="text-sm font-semibold text-slate-800">1. Wybierz rozmiar</p>
            <div class="mt-2 grid grid-cols-1 gap-2 sm:grid-cols-3">
              @for (sizeOption of sizeOptions; track sizeOption) {
                <button
                  type="button"
                  (click)="selectSize(sizeOption)"
                  [class]="
                    selectedSize() === sizeOption
                      ? 'border-[#e95c35] bg-orange-50 text-[#c44727]'
                      : 'border-slate-200 bg-white text-slate-700 hover:border-slate-300'
                  "
                  class="rounded-xl border px-3 py-2.5 text-left text-sm font-medium transition"
                >
                  {{ sizeLabels[sizeOption] }}
                </button>
              }
            </div>
          </div>

          <div>
            <p class="text-sm font-semibold text-slate-800">2. Wybierz ciasto</p>
            <div class="mt-2 grid grid-cols-1 gap-2 sm:grid-cols-3">
              @for (doughOption of doughOptions; track doughOption) {
                <button
                  type="button"
                  (click)="selectDough(doughOption)"
                  [class]="
                    selectedDough() === doughOption
                      ? 'border-[#e95c35] bg-orange-50 text-[#c44727]'
                      : 'border-slate-200 bg-white text-slate-700 hover:border-slate-300'
                  "
                  class="rounded-xl border px-3 py-2.5 text-left text-sm font-medium transition"
                >
                  {{ doughLabels[doughOption] }}
                </button>
              }
            </div>
          </div>

          <div>
            <div class="flex items-center justify-between">
              <p class="text-sm font-semibold text-slate-800">3. Dodatki (maks. 4)</p>
              <span class="text-xs font-medium text-slate-500">
                Wybrano {{ selectedAddonIds().length }} / 4
              </span>
            </div>
            <div class="mt-2 grid gap-2">
              @for (addon of addons; track addon.id) {
                <label
                  [class]="
                    !addon.available
                      ? 'cursor-not-allowed border-slate-100 bg-slate-50 text-slate-400'
                      : isAddonSelected(addon.id)
                        ? 'cursor-pointer border-[#e95c35] bg-orange-50/70'
                        : 'cursor-pointer border-slate-200 hover:border-slate-300'
                  "
                  class="flex items-center justify-between rounded-xl border px-3.5 py-2.5 text-sm transition"
                >
                  <span class="flex items-center gap-2.5">
                    <input
                      type="checkbox"
                      [checked]="isAddonSelected(addon.id)"
                      [disabled]="!addon.available || (!isAddonSelected(addon.id) && selectedAddonIds().length >= 4)"
                      (change)="toggleAddon(addon.id)"
                      class="size-4 accent-[#e95c35]"
                    />
                    <span class="font-medium">{{ addon.name }}</span>
                    @if (!addon.available) {
                      <span class="rounded-full bg-rose-100 px-2 py-0.5 text-xs font-semibold text-rose-700">
                        Niedostępny
                      </span>
                    }
                  </span>
                  <span class="font-semibold">+{{ addon.price | currency: 'PLN' : 'symbol' : '1.2-2' }}</span>
                </label>
              }
            </div>
          </div>

          @if (errorMessage()) {
            <p class="rounded-xl bg-rose-50 px-3.5 py-2.5 text-sm text-rose-700">{{ errorMessage() }}</p>
          }
        </div>

        <div class="mt-6 flex flex-col gap-3 border-t border-slate-100 pt-4 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <p class="text-xs text-slate-500">Cena za sztukę</p>
            <p class="text-2xl font-bold text-slate-900">
              {{ unitPrice() | currency: 'PLN' : 'symbol' : '1.2-2' }}
            </p>
          </div>
          <button
            type="button"
            (click)="addToCart()"
            [disabled]="loadingPrice()"
            class="rounded-2xl bg-[#e95c35] px-6 py-3 text-sm font-semibold text-white shadow-sm transition hover:bg-[#d24c27] disabled:opacity-60"
          >
            {{ loadingPrice() ? 'Przeliczanie...' : 'Dodaj do koszyka' }}
          </button>
        </div>
      </div>
    </div>
  `,
})
export class PizzaConfiguratorModalComponent implements OnInit {
  @Input({ required: true }) pizza!: MenuItem;
  @Input({ required: true }) addons: Addon[] = [];
  @Output() closed = new EventEmitter<void>();
  @Output() added = new EventEmitter<string>();

  private readonly clientApi = inject(ClientApiService);
  private readonly cartService = inject(CartService);

  readonly sizeOptions: PizzaSize[] = ['SMALL', 'MEDIUM', 'LARGE'];
  readonly doughOptions: DoughThickness[] = ['THIN', 'CLASSIC', 'THICK'];
  readonly sizeLabels = PIZZA_SIZE_LABELS;
  readonly doughLabels = DOUGH_LABELS;

  readonly selectedSize = signal<PizzaSize>('MEDIUM');
  readonly selectedDough = signal<DoughThickness>('CLASSIC');
  readonly selectedAddonIds = signal<number[]>([]);
  readonly unitPrice = signal<number>(0);
  readonly loadingPrice = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);

  ngOnInit(): void {
    this.unitPrice.set(this.pizza.basePrice);
    this.refreshPrice();
  }

  selectSize(size: PizzaSize): void {
    this.selectedSize.set(size);
    this.refreshPrice();
  }

  selectDough(dough: DoughThickness): void {
    this.selectedDough.set(dough);
    this.refreshPrice();
  }

  isAddonSelected(addonId: number): boolean {
    return this.selectedAddonIds().includes(addonId);
  }

  toggleAddon(addonId: number): void {
    this.selectedAddonIds.update((current) => {
      if (current.includes(addonId)) {
        return current.filter((id) => id !== addonId);
      }
      if (current.length >= 4) {
        return current;
      }
      return [...current, addonId];
    });
    this.refreshPrice();
  }

  addToCart(): void {
    const selectedAddons = this.addons.filter((addon) => this.selectedAddonIds().includes(addon.id));
    this.cartService.addItem({
      menuItemId: this.pizza.id,
      name: this.pizza.name,
      category: 'PIZZA',
      quantity: 1,
      size: this.selectedSize(),
      dough: this.selectedDough(),
      addons: selectedAddons,
      unitPrice: this.unitPrice(),
    });
    this.added.emit(this.pizza.name);
    this.closed.emit();
  }

  private refreshPrice(): void {
    this.loadingPrice.set(true);
    this.errorMessage.set(null);
    this.clientApi
      .configurePizza({
        menuItemId: this.pizza.id,
        size: this.selectedSize(),
        dough: this.selectedDough(),
        addonIds: this.selectedAddonIds(),
      })
      .subscribe({
        next: (response) => {
          this.unitPrice.set(response.unitPrice);
          this.loadingPrice.set(false);
        },
        error: (err) => {
          this.errorMessage.set(err?.error?.message ?? 'Nie udało się przeliczyć ceny konfiguracji.');
          this.loadingPrice.set(false);
        },
      });
  }
}
