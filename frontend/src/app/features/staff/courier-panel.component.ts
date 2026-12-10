import { CurrencyPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';

import { DeliveryResponse } from '../../core/models/api.models';
import { ORDER_STATUS_BADGE_CLASSES, ORDER_STATUS_LABELS } from '../../core/models/order-labels';
import { KitchenApiService } from '../../core/services/kitchen-api.service';

@Component({
  selector: 'app-courier-panel',
  imports: [CurrencyPipe],
  template: `
    <section class="mx-auto max-w-xl space-y-5">
      <div class="flex items-center justify-between">
        <div>
          <p class="text-xs font-semibold uppercase tracking-wider text-[#c44727]">Panel mobilny</p>
          <h1 class="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">Moje dostawy</h1>
        </div>
        <button
          type="button"
          (click)="loadDeliveries()"
          class="rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
        >
          Odśwież
        </button>
      </div>

      @if (message()) {
        <div class="rounded-2xl border border-emerald-200 bg-emerald-50 p-4 text-sm font-medium text-emerald-900">
          {{ message() }}
        </div>
      }
      @if (errorMessage()) {
        <div class="rounded-2xl border border-rose-200 bg-rose-50 p-4 text-sm font-medium text-rose-800">
          {{ errorMessage() }}
        </div>
      }

      @if (loading()) {
        <div class="h-40 animate-pulse rounded-3xl bg-white"></div>
      } @else if (deliveries().length === 0) {
        <div class="rounded-3xl border border-slate-200 bg-white p-8 text-center">
          <p class="text-base font-semibold text-slate-800">Brak aktywnych kursów</p>
          <p class="mt-1 text-sm text-slate-500">Twój status to WOLNY. Oczekuj na przydział od dyspozytora.</p>
        </div>
      } @else {
        @for (delivery of deliveries(); track delivery.deliveryId) {
          <div class="space-y-4 rounded-3xl border border-slate-200 bg-white p-5 shadow-xs">
            <div class="flex items-center justify-between border-b border-slate-100 pb-3">
              <div>
                <h2 class="text-lg font-bold text-slate-900">Kurs #{{ delivery.deliveryId }}</h2>
                <p class="text-xs text-slate-500">
                  Strefa {{ delivery.deliveryZoneCode }} · Szacowana trasa: {{ delivery.estimatedRouteMinutes }} min
                </p>
              </div>
              <span class="rounded-full bg-purple-100 px-3 py-1 text-xs font-semibold text-purple-800">
                W trasie
              </span>
            </div>

            <div class="space-y-3">
              @for (order of delivery.orders; track order.orderId) {
                <article class="rounded-2xl border border-slate-200 bg-slate-50/70 p-4 space-y-2">
                  <div class="flex items-center justify-between gap-2">
                    <span class="text-base font-bold text-slate-900">#{{ order.orderNumber }}</span>
                    <span
                      [class]="statusBadgeClasses[order.status]"
                      class="rounded-full px-2.5 py-0.5 text-xs font-semibold"
                    >
                      {{ statusLabels[order.status] }}
                    </span>
                  </div>

                  <p class="text-sm font-medium text-slate-800">
                    ul. {{ order.street }} {{ order.houseNumber }}{{ order.apartmentNumber ? '/' + order.apartmentNumber : '' }}, {{ order.postalCode }} {{ order.city }}
                  </p>
                  <p class="text-xs text-slate-600">
                    Klient: {{ order.customerName }} ·
                    <a [href]="'tel:' + order.customerPhone" class="font-semibold text-[#c44727] underline">
                      {{ order.customerPhone }}
                    </a>
                  </p>
                  <p class="text-xs font-semibold text-slate-800">
                    Płatność: {{ order.paymentMethod === 'CASH' ? 'Gotówka' : 'Karta przy odbiorze' }} ·
                    {{ order.total | currency: 'PLN' : 'symbol' : '1.2-2' }}
                  </p>
                  @if (order.customerNotes) {
                    <p class="rounded-xl bg-amber-50 px-3 py-1.5 text-xs text-amber-900">
                      Uwagi: {{ order.customerNotes }}
                    </p>
                  }

                  @if (order.status === 'IN_DELIVERY') {
                    <button
                      type="button"
                      (click)="confirmDelivered(delivery.deliveryId, order.orderId, order.orderNumber)"
                      class="mt-2 w-full rounded-xl bg-[#193329] py-2.5 text-sm font-semibold text-white transition hover:bg-emerald-950"
                    >
                      Potwierdź dostarczenie
                    </button>
                  }
                </article>
              }
            </div>
          </div>
        }
      }
    </section>
  `,
})
export class CourierPanelComponent implements OnInit {
  private readonly kitchenApi = inject(KitchenApiService);

  readonly statusLabels = ORDER_STATUS_LABELS;
  readonly statusBadgeClasses = ORDER_STATUS_BADGE_CLASSES;

  readonly deliveries = signal<DeliveryResponse[]>([]);
  readonly loading = signal<boolean>(true);
  readonly message = signal<string | null>(null);
  readonly errorMessage = signal<string | null>(null);

  ngOnInit(): void {
    this.loadDeliveries();
  }

  loadDeliveries(): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.kitchenApi.listCourierDeliveries().subscribe({
      next: (list) => {
        this.deliveries.set(list);
        this.loading.set(false);
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(err?.error?.message ?? 'Nie udało się pobrać przypisanych dostaw.');
      },
    });
  }

  confirmDelivered(deliveryId: number, orderId: number, orderNumber: string): void {
    this.errorMessage.set(null);
    this.kitchenApi.markOrderDelivered(deliveryId, orderId).subscribe({
      next: (updated) => {
        if (updated.status === 'COMPLETED') {
          this.message.set(`Zamówienie #${orderNumber} dostarczone. Kurs #${deliveryId} zakończony — status WOLNY.`);
        } else {
          this.message.set(`Zamówienie #${orderNumber} oznaczone jako dostarczone.`);
        }
        this.loadDeliveries();
      },
      error: (err) => {
        this.errorMessage.set(err?.error?.message ?? 'Nie udało się potwierdzić dostarczenia.');
      },
    });
  }
}
