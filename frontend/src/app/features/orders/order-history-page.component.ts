import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { OrderHistoryItem } from '../../core/models/api.models';
import { ORDER_STATUS_BADGE_CLASSES, ORDER_STATUS_LABELS } from '../../core/models/order-labels';
import { ClientApiService } from '../../core/services/client-api.service';

@Component({
  selector: 'app-order-history-page',
  imports: [CurrencyPipe, DatePipe, RouterLink],
  template: `
    <section class="space-y-6">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-3xl font-bold tracking-tight text-slate-900">Moje zamówienia</h1>
          <p class="text-sm text-slate-600">Historia zamówień i szybki podgląd statusu na żywo.</p>
        </div>
        <a routerLink="/" class="text-sm font-semibold text-[#c44727] hover:underline">← Zamów ponownie</a>
      </div>

      @if (loading()) {
        <div class="space-y-3">
          @for (item of [1, 2, 3]; track item) {
            <div class="h-24 animate-pulse rounded-2xl bg-white"></div>
          }
        </div>
      } @else if (errorMessage()) {
        <div class="rounded-2xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800">
          {{ errorMessage() }}
        </div>
      } @else if (orders().length === 0) {
        <div class="rounded-3xl border border-slate-200 bg-white p-10 text-center">
          <p class="font-semibold text-slate-800">Nie masz jeszcze żadnych zamówień.</p>
          <a routerLink="/" class="mt-4 inline-flex rounded-xl bg-[#e95c35] px-5 py-2.5 text-sm font-semibold text-white">
            Przejdź do menu
          </a>
        </div>
      } @else {
        <div class="grid gap-4">
          @for (order of orders(); track order.orderId) {
            <article class="flex flex-col gap-3 rounded-3xl border border-slate-200 bg-white p-5 shadow-xs sm:flex-row sm:items-center sm:justify-between">
              <div>
                <div class="flex items-center gap-3">
                  <h2 class="text-lg font-bold text-slate-900">#{{ order.orderNumber }}</h2>
                  <span
                    [class]="statusBadgeClasses[order.status]"
                    class="rounded-full px-3 py-0.5 text-xs font-semibold"
                  >
                    {{ statusLabels[order.status] }}
                  </span>
                </div>
                <p class="mt-1 text-xs text-slate-500">
                  Złożono: {{ order.placedAt | date: 'dd.MM.yyyy HH:mm' }} · Szacowany czas: {{ order.estimatedDeliveryMinutes }} min
                </p>
              </div>

              <div class="flex items-center justify-between gap-4 sm:justify-end">
                <span class="text-lg font-bold text-slate-900">
                  {{ order.total | currency: 'PLN' : 'symbol' : '1.2-2' }}
                </span>
                <a
                  [routerLink]="['/status', order.orderNumber]"
                  class="rounded-xl bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-700"
                >
                  Śledź status
                </a>
              </div>
            </article>
          }
        </div>
      }
    </section>
  `,
})
export class OrderHistoryPageComponent implements OnInit {
  private readonly clientApi = inject(ClientApiService);

  readonly statusLabels = ORDER_STATUS_LABELS;
  readonly statusBadgeClasses = ORDER_STATUS_BADGE_CLASSES;

  readonly orders = signal<OrderHistoryItem[]>([]);
  readonly loading = signal<boolean>(true);
  readonly errorMessage = signal<string | null>(null);

  ngOnInit(): void {
    this.clientApi.getOrderHistory().subscribe({
      next: (list) => {
        this.orders.set(list);
        this.loading.set(false);
      },
      error: (err) => {
        this.errorMessage.set(err?.error?.message ?? 'Nie udało się pobrać historii zamówień.');
        this.loading.set(false);
      },
    });
  }
}
