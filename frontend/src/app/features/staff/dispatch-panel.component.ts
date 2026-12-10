import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { forkJoin } from 'rxjs';

import { CourierView, DeliveryResponse, ReadyOrderView } from '../../core/models/api.models';
import { KitchenApiService } from '../../core/services/kitchen-api.service';

@Component({
  selector: 'app-dispatch-panel',
  imports: [CurrencyPipe, DatePipe],
  template: `
    <section class="space-y-6">
      <div class="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p class="text-xs font-semibold uppercase tracking-wider text-[#c44727]">Moduł logistyki</p>
          <h1 class="text-3xl font-bold tracking-tight text-slate-900">Panel dyspozytora</h1>
        </div>
        <button
          type="button"
          (click)="loadAll()"
          class="w-fit rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
        >
          Odśwież
        </button>
      </div>

      @if (lastDelivery(); as d) {
        <div
          [class]="d.fallbackUsed ? 'border-amber-300 bg-amber-50 text-amber-950' : 'border-emerald-200 bg-emerald-50 text-emerald-950'"
          class="rounded-2xl border p-4 text-sm"
        >
          <p class="font-semibold">
            Wydano kurs #{{ d.deliveryId }} dla kuriera {{ d.courierName }} (Strefa {{ d.deliveryZoneCode }}, szacowany czas: {{ d.estimatedRouteMinutes }} min).
          </p>
          @if (d.fallbackUsed) {
            <p class="mt-1 text-xs">Uwaga: użyto awaryjnego czasu przejazdu (API OpenRouteService niedostępne lub brak klucza).</p>
          }
        </div>
      }

      @if (errorMessage()) {
        <div class="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-800">
          {{ errorMessage() }}
        </div>
      }

      <div class="grid gap-6 lg:grid-cols-[1.35fr_0.9fr]">
        <div class="space-y-4">
          <div class="flex items-center justify-between">
            <h2 class="text-xl font-bold text-slate-900">Zamówienia gotowe do wyjazdu ({{ readyOrders().length }})</h2>
            <span class="text-xs font-medium text-slate-500">Wybierz 1–3 z tej samej strefy</span>
          </div>

          @if (readyOrders().length === 0) {
            <div class="rounded-3xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
              Brak zamówień gotowych do wydania.
            </div>
          } @else {
            <div class="space-y-3">
              @for (order of readyOrders(); track order.orderId) {
                <label
                  [class]="
                    isSelected(order.orderId)
                      ? 'border-[#e95c35] bg-orange-50/60'
                      : 'border-slate-200 bg-white hover:border-slate-300'
                  "
                  class="flex cursor-pointer items-start justify-between gap-4 rounded-2xl border p-4 shadow-xs transition"
                >
                  <div class="flex items-start gap-3">
                    <input
                      type="checkbox"
                      [checked]="isSelected(order.orderId)"
                      (change)="toggleOrder(order)"
                      class="mt-1 size-4 accent-[#e95c35]"
                    />
                    <div>
                      <div class="flex flex-wrap items-center gap-2">
                        <span class="font-bold text-slate-900">#{{ order.orderNumber }}</span>
                        <span class="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700">
                          Strefa {{ order.deliveryZoneCode }}
                        </span>
                      </div>
                      <p class="mt-1 text-sm text-slate-700">
                        ul. {{ order.street }} {{ order.houseNumber }}{{ order.apartmentNumber ? '/' + order.apartmentNumber : '' }}, {{ order.postalCode }} {{ order.city }}
                      </p>
                      <p class="mt-0.5 text-xs text-slate-500">
                        Złożono: {{ order.placedAt | date: 'HH:mm' }} · Trasa: ~{{ order.routeMinutes }} min
                      </p>
                    </div>
                  </div>
                  <span class="font-bold text-slate-900">
                    {{ order.total | currency: 'PLN' : 'symbol' : '1.2-2' }}
                  </span>
                </label>
              }
            </div>
          }
        </div>

        <aside class="h-fit space-y-5 rounded-3xl border border-slate-200 bg-white p-6 shadow-xs">
          <h2 class="text-xl font-bold text-slate-900">Kurierzy</h2>

          <div class="space-y-2">
            @for (courier of couriers(); track courier.id) {
              <label
                [class]="
                  !courier.available
                    ? 'cursor-not-allowed border-slate-100 bg-slate-50 text-slate-400'
                    : selectedCourierId() === courier.id
                      ? 'cursor-pointer border-[#193329] bg-emerald-50/70'
                      : 'cursor-pointer border-slate-200 hover:border-slate-300'
                "
                class="flex items-center justify-between rounded-xl border px-3.5 py-2.5 text-sm"
              >
                <span class="flex items-center gap-2.5">
                  <input
                    type="radio"
                    name="courier"
                    [disabled]="!courier.available"
                    [checked]="selectedCourierId() === courier.id"
                    (change)="selectedCourierId.set(courier.id)"
                    class="accent-[#193329]"
                  />
                  <span class="font-semibold">{{ courier.fullName }}</span>
                </span>
                <span
                  [class]="courier.available ? 'bg-emerald-100 text-emerald-800' : 'bg-slate-200 text-slate-600'"
                  class="rounded-full px-2.5 py-0.5 text-xs font-semibold"
                >
                  {{ courier.available ? 'Wolny' : 'W trasie' }}
                </span>
              </label>
            }
          </div>

          <div class="border-t border-slate-100 pt-4 text-xs text-slate-600">
            Wybrane zamówienia: <strong>{{ selectedOrderIds().length }} / 3</strong>
          </div>

          <button
            type="button"
            (click)="assignDelivery()"
            [disabled]="assigning() || selectedOrderIds().length === 0 || selectedCourierId() === null"
            class="w-full rounded-2xl bg-[#193329] px-5 py-3.5 text-sm font-semibold text-white transition hover:bg-emerald-950 disabled:cursor-not-allowed disabled:bg-slate-300"
          >
            {{ assigning() ? 'Przydzielanie...' : 'Zatwierdź kurs i wydaj zamówienia' }}
          </button>
        </aside>
      </div>
    </section>
  `,
})
export class DispatchPanelComponent implements OnInit, OnDestroy {
  private readonly kitchenApi = inject(KitchenApiService);

  readonly readyOrders = signal<ReadyOrderView[]>([]);
  readonly couriers = signal<CourierView[]>([]);
  readonly selectedOrderIds = signal<number[]>([]);
  readonly selectedCourierId = signal<number | null>(null);
  readonly assigning = signal<boolean>(false);
  readonly lastDelivery = signal<DeliveryResponse | null>(null);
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
      orders: this.kitchenApi.listReadyOrders(),
      couriers: this.kitchenApi.listCouriers(),
    }).subscribe({
      next: ({ orders, couriers }) => {
        this.readyOrders.set(orders);
        this.couriers.set(couriers);
      },
      error: (err) => {
        this.errorMessage.set(err?.error?.message ?? 'Nie udało się pobrać danych dyspozytora.');
      },
    });
  }

  isSelected(orderId: number): boolean {
    return this.selectedOrderIds().includes(orderId);
  }

  toggleOrder(order: ReadyOrderView): void {
    this.errorMessage.set(null);
    if (this.isSelected(order.orderId)) {
      this.selectedOrderIds.update((ids) => ids.filter((id) => id !== order.orderId));
      return;
    }

    const currentIds = this.selectedOrderIds();
    if (currentIds.length >= 3) {
      this.errorMessage.set('Możesz przypisać maksymalnie 3 zamówienia do jednego kursu.');
      return;
    }

    const firstSelected = this.readyOrders().find((item) => item.orderId === currentIds[0]);
    if (firstSelected && firstSelected.deliveryZoneCode !== order.deliveryZoneCode) {
      this.errorMessage.set('Wszystkie zamówienia w jednym kursie muszą należeć do tej samej strefy dowozu.');
      return;
    }

    this.selectedOrderIds.update((ids) => [...ids, order.orderId]);
  }

  assignDelivery(): void {
    const courierId = this.selectedCourierId();
    const orderIds = this.selectedOrderIds();
    if (courierId === null || orderIds.length === 0) {
      return;
    }

    this.assigning.set(true);
    this.errorMessage.set(null);
    this.kitchenApi.assignDelivery(courierId, orderIds).subscribe({
      next: (delivery) => {
        this.assigning.set(false);
        this.lastDelivery.set(delivery);
        this.selectedOrderIds.set([]);
        this.selectedCourierId.set(null);
        this.loadAll();
      },
      error: (err) => {
        this.assigning.set(false);
        this.errorMessage.set(err?.error?.message ?? 'Nie udało się przypisać kursu.');
      },
    });
  }
}
