import { DatePipe } from '@angular/common';
import { Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { forkJoin } from 'rxjs';

import {
  IngredientView,
  KitchenQueueSnapshot,
  KitchenTaskView,
  OrderStatus,
} from '../../core/models/api.models';
import {
  DOUGH_LABELS,
  ORDER_STATUS_BADGE_CLASSES,
  ORDER_STATUS_LABELS,
  PIZZA_SIZE_LABELS,
} from '../../core/models/order-labels';
import { KitchenApiService } from '../../core/services/kitchen-api.service';

@Component({
  selector: 'app-cook-panel',
  imports: [DatePipe],
  template: `
    <section class="space-y-6">
      <div class="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p class="text-xs font-semibold uppercase tracking-wider text-[#c44727]">Moduł kuchni</p>
          <h1 class="text-3xl font-bold tracking-tight text-slate-900">Panel kucharza</h1>
        </div>
        <button
          type="button"
          (click)="loadAll()"
          class="w-fit rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
        >
          Odśwież kolejkę
        </button>
      </div>

      @if (message()) {
        <div class="rounded-2xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
          {{ message() }}
        </div>
      }
      @if (errorMessage()) {
        <div class="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-800">
          {{ errorMessage() }}
        </div>
      }

      @if (queue(); as q) {
        <div class="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <div class="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs">
            <p class="text-xs font-semibold uppercase text-slate-500">Pizze online w kolejce</p>
            <p class="mt-1 text-2xl font-bold text-slate-900">{{ q.activeOnlinePizzaCount }}</p>
          </div>
          <div class="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs">
            <p class="text-xs font-semibold uppercase text-slate-500">Pojemność pieca / cykl</p>
            <p class="mt-1 text-2xl font-bold text-slate-900">{{ q.ovenCapacity }} szt. / {{ q.bakeCycleMinutes }} min</p>
          </div>
          <div class="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs">
            <p class="text-xs font-semibold uppercase text-slate-500">Szacowany czas kuchni</p>
            <p class="mt-1 text-2xl font-bold text-[#c44727]">{{ q.estimatedNextOrderWaitingMinutes }} min</p>
          </div>
          <div class="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs">
            <p class="text-xs font-semibold uppercase text-slate-500">Pizze stacjonarne (lokal)</p>
            <div class="mt-2 flex items-center gap-3">
              <button
                type="button"
                (click)="adjustDineIn(-1)"
                [disabled]="q.dineInPizzaCount <= 0"
                class="rounded-lg border border-slate-300 px-3 py-1 text-sm font-bold hover:bg-slate-100 disabled:opacity-40"
              >
                -
              </button>
              <span class="text-xl font-bold">{{ q.dineInPizzaCount }}</span>
              <button
                type="button"
                (click)="adjustDineIn(1)"
                class="rounded-lg border border-slate-300 px-3 py-1 text-sm font-bold hover:bg-slate-100"
              >
                +
              </button>
            </div>
          </div>
        </div>

        <div class="grid gap-6 lg:grid-cols-[1.5fr_0.9fr]">
          <div class="space-y-4">
            <h2 class="text-xl font-bold text-slate-900">Kolejka FIFO ({{ q.tasks.length }})</h2>
            @if (q.tasks.length === 0) {
              <div class="rounded-3xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
                Brak aktywnych zamówień w kolejce kuchni.
              </div>
            } @else {
              @for (task of q.tasks; track task.taskId) {
                <article class="rounded-3xl border border-slate-200 bg-white p-5 shadow-xs">
                  <div class="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-3">
                    <div class="flex items-center gap-3">
                      <span class="text-lg font-bold text-slate-900">#{{ task.orderNumber }}</span>
                      <span
                        [class]="statusBadgeClasses[task.orderStatus]"
                        class="rounded-full px-3 py-0.5 text-xs font-semibold"
                      >
                        {{ statusLabels[task.orderStatus] }}
                      </span>
                    </div>
                    <span class="text-xs text-slate-500">
                      Złożono: {{ task.placedAt | date: 'HH:mm' }} · Strefa {{ task.deliveryZoneCode }} · {{ task.pizzaCount }} pizz
                    </span>
                  </div>

                  <ul class="mt-3 space-y-2 text-sm">
                    @for (item of task.items; track $index) {
                      <li class="rounded-xl bg-slate-50 px-3 py-2">
                        <span class="font-semibold">{{ item.quantity }}x {{ item.name }}</span>
                        @if (item.size && item.dough) {
                          <span class="text-slate-600">
                            ({{ sizeLabels[item.size] }}, {{ doughLabels[item.dough] }})
                          </span>
                        }
                        @if (item.addonsDescription) {
                          <p class="mt-0.5 text-xs text-slate-500">Dodatki: {{ item.addonsDescription }}</p>
                        }
                      </li>
                    }
                  </ul>

                  @if (task.customerNotes) {
                    <p class="mt-3 rounded-xl bg-amber-50 px-3 py-2 text-xs font-medium text-amber-900">
                      Uwagi: {{ task.customerNotes }}
                    </p>
                  }

                  <div class="mt-4 flex flex-wrap items-center justify-between gap-3">
                    <span class="text-xs font-medium text-slate-500">
                      Szacowany czas kuchni: {{ task.estimatedKitchenMinutes }} min
                    </span>
                    @if (nextStatusFor(task.orderStatus); as next) {
                      <button
                        type="button"
                        (click)="advanceStatus(task, next)"
                        class="rounded-xl bg-[#193329] px-4 py-2 text-xs font-semibold text-white transition hover:bg-emerald-950"
                      >
                        Zmień status: {{ statusLabels[next] }}
                      </button>
                    }
                  </div>
                </article>
              }
            }
          </div>

          <aside class="h-fit space-y-4 rounded-3xl border border-slate-200 bg-white p-5 shadow-xs">
            <h2 class="text-xl font-bold text-slate-900">Dostępność składników</h2>
            <p class="text-xs text-slate-500">
              Wyłączenie składnika automatycznie odświeża cache menu klienta.
            </p>
            <div class="space-y-2">
              @for (ing of ingredients(); track ing.id) {
                <div class="flex items-center justify-between rounded-xl border border-slate-200 px-3.5 py-2.5">
                  <span class="text-sm font-medium text-slate-800">{{ ing.name }}</span>
                  <button
                    type="button"
                    (click)="toggleIngredient(ing)"
                    [class]="
                      ing.available
                        ? 'bg-emerald-100 text-emerald-800 hover:bg-emerald-200'
                        : 'bg-rose-100 text-rose-800 hover:bg-rose-200'
                    "
                    class="rounded-full px-3 py-1 text-xs font-semibold transition"
                  >
                    {{ ing.available ? 'Dostępny' : 'Zablokowany' }}
                  </button>
                </div>
              }
            </div>
          </aside>
        </div>
      }
    </section>
  `,
})
export class CookPanelComponent implements OnInit, OnDestroy {
  private readonly kitchenApi = inject(KitchenApiService);

  readonly statusLabels = ORDER_STATUS_LABELS;
  readonly statusBadgeClasses = ORDER_STATUS_BADGE_CLASSES;
  readonly sizeLabels = PIZZA_SIZE_LABELS;
  readonly doughLabels = DOUGH_LABELS;

  readonly queue = signal<KitchenQueueSnapshot | null>(null);
  readonly ingredients = signal<IngredientView[]>([]);
  readonly message = signal<string | null>(null);
  readonly errorMessage = signal<string | null>(null);

  private pollHandle: ReturnType<typeof setInterval> | null = null;

  ngOnInit(): void {
    this.loadAll();
    this.pollHandle = setInterval(() => this.loadAll(), 10_000);
  }

  ngOnDestroy(): void {
    if (this.pollHandle !== null) {
      clearInterval(this.pollHandle);
      this.pollHandle = null;
    }
  }

  loadAll(): void {
    forkJoin({
      queue: this.kitchenApi.getCookQueue(),
      ingredients: this.kitchenApi.listIngredients(),
    }).subscribe({
      next: ({ queue, ingredients }) => {
        this.queue.set(queue);
        this.ingredients.set(ingredients);
      },
      error: (err) => {
        this.errorMessage.set(err?.error?.message ?? 'Nie udało się pobrać danych kuchni.');
      },
    });
  }

  adjustDineIn(delta: number): void {
    const current = this.queue()?.dineInPizzaCount ?? 0;
    const next = Math.max(0, current + delta);
    this.errorMessage.set(null);
    this.kitchenApi.updateDineInCount(next).subscribe({
      next: (updated) => {
        this.queue.set(updated);
        this.message.set(`Zaktualizowano liczbę pizz stacjonarnych: ${updated.dineInPizzaCount}`);
      },
      error: (err) => {
        this.errorMessage.set(err?.error?.message ?? 'Nie udało się zmienić licznika pizz stacjonarnych.');
      },
    });
  }

  nextStatusFor(status: OrderStatus): OrderStatus | null {
    switch (status) {
      case 'NEW':
        return 'ACCEPTED';
      case 'ACCEPTED':
        return 'PREPARING';
      case 'PREPARING':
        return 'BAKING';
      case 'BAKING':
        return 'READY';
      default:
        return null;
    }
  }

  advanceStatus(task: KitchenTaskView, nextStatus: OrderStatus): void {
    this.errorMessage.set(null);
    this.kitchenApi.updateOrderStatus(task.orderId, nextStatus).subscribe({
      next: () => {
        this.message.set(`Zamówienie #${task.orderNumber} -> ${ORDER_STATUS_LABELS[nextStatus]}`);
        this.loadAll();
      },
      error: (err) => {
        this.errorMessage.set(err?.error?.message ?? 'Nie udało się zmienić statusu zamówienia.');
      },
    });
  }

  toggleIngredient(ingredient: IngredientView): void {
    this.errorMessage.set(null);
    this.kitchenApi.updateIngredientAvailability(ingredient.id, !ingredient.available).subscribe({
      next: (res) => {
        this.ingredients.update((list) =>
          list.map((item) => (item.id === res.id ? { ...item, available: res.available } : item)),
        );
        this.message.set(
          `${res.name}: ${res.available ? 'dostępny' : 'zablokowany'}${
            res.clientMenuSynced ? ' (menu klienta odświeżone)' : ''
          }`,
        );
      },
      error: (err) => {
        this.errorMessage.set(err?.error?.message ?? 'Nie udało się zmienić dostępności składnika.');
      },
    });
  }
}
