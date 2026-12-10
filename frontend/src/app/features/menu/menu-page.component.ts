import { CurrencyPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';

import { Addon, MenuCategory, MenuItem } from '../../core/models/api.models';
import { CartService } from '../../core/services/cart.service';
import { ClientApiService } from '../../core/services/client-api.service';
import { PizzaConfiguratorModalComponent } from './pizza-configurator-modal.component';

type CategoryFilter = 'ALL' | MenuCategory;

@Component({
  selector: 'app-menu-page',
  imports: [CurrencyPipe, RouterLink, PizzaConfiguratorModalComponent],
  template: `
    <section class="space-y-8">
      <div class="rounded-3xl bg-[#193329] p-6 text-white shadow-lg sm:p-8">
        <div class="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
          <div>
            <p class="text-xs font-semibold uppercase tracking-[0.2em] text-emerald-200">PizzaFlow · Zamów online</p>
            <h1 class="mt-2 text-3xl font-bold tracking-tight sm:text-4xl">Menu pizzerii</h1>
            <p class="mt-2 max-w-2xl text-sm text-emerald-100/80 sm:text-base">
              Wybierz pizzę, skonfiguruj rozmiar, ciasto oraz maksymalnie 4 dodatki i śledź realizację zamówienia na żywo.
            </p>
          </div>
          <a
            routerLink="/cart"
            class="inline-flex items-center justify-center rounded-2xl bg-[#e95c35] px-5 py-3 text-sm font-semibold text-white shadow-sm transition hover:bg-[#d24c27]"
          >
            Przejdź do koszyka ({{ cartService.totalItems() }})
          </a>
        </div>
      </div>

      @if (toastMessage()) {
        <div class="rounded-2xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
          {{ toastMessage() }}
        </div>
      }

      <div class="flex flex-wrap gap-2" role="tablist" aria-label="Kategorie menu">
        @for (tab of categoryTabs; track tab.value) {
          <button
            type="button"
            (click)="selectedCategory.set(tab.value)"
            [class]="
              selectedCategory() === tab.value
                ? 'bg-slate-900 text-white shadow-sm'
                : 'border border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
            "
            class="rounded-full px-4 py-2 text-sm font-semibold transition"
          >
            {{ tab.label }}
          </button>
        }
      </div>

      @if (loading()) {
        <div class="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          @for (item of [1, 2, 3, 4, 5, 6]; track item) {
            <div class="h-48 animate-pulse rounded-3xl bg-white/80 p-6 shadow-xs"></div>
          }
        </div>
      } @else if (errorMessage()) {
        <div class="rounded-2xl border border-rose-200 bg-rose-50 p-5 text-sm text-rose-800">
          <p class="font-semibold">Nie udało się pobrać menu.</p>
          <p class="mt-1">{{ errorMessage() }}</p>
          <button
            type="button"
            (click)="loadMenu()"
            class="mt-3 rounded-xl bg-rose-700 px-4 py-2 text-xs font-semibold text-white"
          >
            Spróbuj ponownie
          </button>
        </div>
      } @else {
        <div class="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          @for (item of filteredItems(); track item.id) {
            <article
              [class]="!item.available ? 'opacity-70 bg-slate-50' : 'bg-white'"
              class="flex flex-col justify-between rounded-3xl border border-slate-200/80 p-6 shadow-xs transition hover:shadow-md"
            >
              <div>
                <div class="flex items-start justify-between gap-2">
                  <span class="rounded-full bg-slate-100 px-3 py-1 text-xs font-semibold text-slate-600">
                    {{ categoryLabel(item.category) }}
                  </span>
                  @if (!item.available) {
                    <span class="rounded-full bg-rose-100 px-3 py-1 text-xs font-semibold text-rose-700">
                      Niedostępne
                    </span>
                  }
                </div>
                <h2 class="mt-3 text-xl font-bold text-slate-900">{{ item.name }}</h2>
                <p class="mt-2 text-sm leading-relaxed text-slate-600">{{ item.ingredientsDescription }}</p>
              </div>

              <div class="mt-6 flex items-center justify-between border-t border-slate-100 pt-4">
                <span class="text-lg font-bold text-slate-900">
                  {{ item.basePrice | currency: 'PLN' : 'symbol' : '1.2-2' }}
                </span>

                @if (item.category === 'PIZZA') {
                  <button
                    type="button"
                    [disabled]="!item.available"
                    (click)="openConfigurator(item)"
                    class="rounded-xl bg-[#e95c35] px-4 py-2 text-sm font-semibold text-white transition hover:bg-[#d24c27] disabled:cursor-not-allowed disabled:bg-slate-300"
                  >
                    {{ item.available ? 'Konfiguruj' : 'Niedostępne' }}
                  </button>
                } @else {
                  <button
                    type="button"
                    [disabled]="!item.available"
                    (click)="addSimpleItem(item)"
                    class="rounded-xl bg-slate-900 px-4 py-2 text-sm font-semibold text-white transition hover:bg-slate-700 disabled:cursor-not-allowed disabled:bg-slate-300"
                  >
                    {{ item.available ? 'Dodaj' : 'Niedostępne' }}
                  </button>
                }
              </div>
            </article>
          }
        </div>

        @if (unavailableAddons().length > 0) {
          <div class="rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
            <span class="font-semibold">Chwilowo niedostępne dodatki:</span>
            @for (addon of unavailableAddons(); track addon.id; let isLast = $last) {
              <span> {{ addon.name }}{{ isLast ? '' : ',' }}</span>
            }
          </div>
        }
      }

      @if (configuringPizza(); as pizza) {
        <app-pizza-configurator-modal
          [pizza]="pizza"
          [addons]="allAddons()"
          (closed)="configuringPizza.set(null)"
          (added)="showToast('Dodano do koszyka: ' + $event)"
        />
      }
    </section>
  `,
})
export class MenuPageComponent implements OnInit {
  private readonly clientApi = inject(ClientApiService);
  readonly cartService = inject(CartService);

  readonly categoryTabs: { value: CategoryFilter; label: string }[] = [
    { value: 'ALL', label: 'Wszystkie' },
    { value: 'PIZZA', label: 'Pizze' },
    { value: 'DRINK', label: 'Napoje' },
    { value: 'SAUCE', label: 'Sosy' },
  ];

  readonly selectedCategory = signal<CategoryFilter>('ALL');
  readonly allItems = signal<MenuItem[]>([]);
  readonly allAddons = signal<Addon[]>([]);
  readonly loading = signal<boolean>(true);
  readonly errorMessage = signal<string | null>(null);
  readonly configuringPizza = signal<MenuItem | null>(null);
  readonly toastMessage = signal<string | null>(null);

  readonly filteredItems = computed(() => {
    const category = this.selectedCategory();
    const items = this.allItems();
    return category === 'ALL' ? items : items.filter((item) => item.category === category);
  });

  readonly unavailableAddons = computed(() => this.allAddons().filter((addon) => !addon.available));

  ngOnInit(): void {
    this.loadMenu();
  }

  loadMenu(): void {
    this.loading.set(true);
    this.errorMessage.set(null);

    forkJoin({
      available: this.clientApi.getMenu(null, true),
      unavailable: this.clientApi.getMenu(null, false),
    }).subscribe({
      next: ({ available, unavailable }) => {
        const mergedItems = [...available.items, ...unavailable.items].sort((a, b) => a.id - b.id);
        const mergedAddons = [...available.addons, ...unavailable.addons].sort((a, b) => a.id - b.id);
        this.allItems.set(mergedItems);
        this.allAddons.set(mergedAddons);
        this.loading.set(false);
      },
      error: (err) => {
        this.errorMessage.set(err?.error?.message ?? 'Sprawdź połączenie z backendem client-service (:8081).');
        this.loading.set(false);
      },
    });
  }

  openConfigurator(pizza: MenuItem): void {
    this.configuringPizza.set(pizza);
  }

  addSimpleItem(item: MenuItem): void {
    this.cartService.addItem({
      menuItemId: item.id,
      name: item.name,
      category: item.category,
      quantity: 1,
      addons: [],
      unitPrice: item.basePrice,
    });
    this.showToast(`Dodano do koszyka: ${item.name}`);
  }

  categoryLabel(category: MenuCategory): string {
    switch (category) {
      case 'PIZZA':
        return 'Pizza';
      case 'DRINK':
        return 'Napój';
      case 'SAUCE':
        return 'Sos';
    }
  }

  showToast(message: string): void {
    this.toastMessage.set(message);
    setTimeout(() => {
      if (this.toastMessage() === message) {
        this.toastMessage.set(null);
      }
    }, 3000);
  }
}
