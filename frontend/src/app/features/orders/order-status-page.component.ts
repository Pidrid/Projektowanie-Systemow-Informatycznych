import { DatePipe } from '@angular/common';
import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { OrderStatus, OrderStatusEvent } from '../../core/models/api.models';
import { ORDER_STATUS_BADGE_CLASSES, ORDER_STATUS_LABELS } from '../../core/models/order-labels';
import { KitchenApiService } from '../../core/services/kitchen-api.service';

const STATUS_STEPS: OrderStatus[] = [
  'NEW',
  'ACCEPTED',
  'PREPARING',
  'BAKING',
  'READY',
  'IN_DELIVERY',
  'DELIVERED',
];

@Component({
  selector: 'app-order-status-page',
  imports: [DatePipe, RouterLink],
  template: `
    <section class="mx-auto max-w-3xl space-y-6">
      <div class="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p class="text-xs font-semibold uppercase tracking-wider text-[#c44727]">Śledzenie zamówienia na żywo (SSE)</p>
          <h1 class="mt-1 text-3xl font-bold tracking-tight text-slate-900">Zamówienie #{{ orderNumber() }}</h1>
        </div>
        <span
          [class]="connectionBadgeClass()"
          class="inline-flex w-fit items-center rounded-full px-3.5 py-1 text-xs font-semibold"
        >
          {{ connectionLabel() }}
        </span>
      </div>

      @if (errorMessage()) {
        <div class="rounded-2xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800">
          {{ errorMessage() }}
        </div>
      }

      <div class="rounded-3xl border border-slate-200 bg-white p-6 shadow-xs sm:p-8">
        <div class="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <p class="text-xs font-semibold uppercase tracking-wider text-slate-500">Aktualny etap</p>
            <span
              [class]="statusBadgeClasses[currentStatus()]"
              class="mt-2 inline-flex rounded-full px-4 py-1.5 text-sm font-bold"
            >
              {{ statusLabels[currentStatus()] }}
            </span>
          </div>

          <div class="text-left sm:text-right">
            <p class="text-xs font-semibold uppercase tracking-wider text-slate-500">Szacowany czas dostawy</p>
            <p class="mt-1 text-2xl font-bold text-slate-900">
              @if (currentStatus() === 'DELIVERED') {
                Dostarczono
              } @else if (currentStatus() === 'CANCELLED') {
                Anulowano
              } @else {
                ok. {{ estimatedDeliveryMinutes() }} min
              }
            </p>
            @if (lastUpdated()) {
              <p class="text-xs text-slate-400">Aktualizacja: {{ lastUpdated() | date: 'HH:mm:ss' }}</p>
            }
          </div>
        </div>

        @if (currentStatus() !== 'CANCELLED') {
          <div class="mt-8 grid grid-cols-2 gap-2 sm:grid-cols-7">
            @for (step of steps; track step; let idx = $index) {
              <div
                [class]="
                  idx <= currentStepIndex()
                    ? 'border-[#e95c35] bg-orange-50 text-[#c44727]'
                    : 'border-slate-200 bg-slate-50 text-slate-400'
                "
                class="rounded-2xl border p-2.5 text-center text-xs font-semibold transition"
              >
                {{ statusLabels[step] }}
              </div>
            }
          </div>
        }

        <div class="mt-6 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-5">
          @if (canCancel()) {
            <button
              type="button"
              (click)="cancelOrder()"
              [disabled]="cancelling()"
              class="rounded-xl border border-rose-300 bg-rose-50 px-4 py-2 text-sm font-semibold text-rose-700 hover:bg-rose-100 disabled:opacity-60"
            >
              {{ cancelling() ? 'Anulowanie...' : 'Anuluj zamówienie' }}
            </button>
          } @else {
            <span class="text-xs text-slate-500">
              Anulowanie jest możliwe wyłącznie przed rozpoczęciem przygotowania.
            </span>
          }

          <a routerLink="/" class="text-sm font-semibold text-[#c44727] hover:underline">
            Wróć do menu →
          </a>
        </div>
      </div>
    </section>
  `,
})
export class OrderStatusPageComponent implements OnInit, OnDestroy {
  private readonly route = inject(ActivatedRoute);
  private readonly kitchenApi = inject(KitchenApiService);

  readonly steps = STATUS_STEPS;
  readonly statusLabels = ORDER_STATUS_LABELS;
  readonly statusBadgeClasses = ORDER_STATUS_BADGE_CLASSES;

  readonly orderNumber = signal<string>('');
  readonly trackingToken = signal<string | null>(null);
  readonly currentStatus = signal<OrderStatus>('NEW');
  readonly estimatedDeliveryMinutes = signal<number>(0);
  readonly lastUpdated = signal<string | null>(null);
  readonly connectionState = signal<'connecting' | 'connected' | 'reconnecting' | 'closed' | 'error'>('connecting');
  readonly errorMessage = signal<string | null>(null);
  readonly cancelling = signal<boolean>(false);

  private eventSource: EventSource | null = null;

  readonly currentStepIndex = computed(() => STATUS_STEPS.indexOf(this.currentStatus()));
  readonly canCancel = computed(() => {
    const status = this.currentStatus();
    return status === 'NEW' || status === 'ACCEPTED';
  });

  readonly connectionLabel = computed(() => {
    switch (this.connectionState()) {
      case 'connected':
        return 'Połączono na żywo (SSE)';
      case 'reconnecting':
        return 'Ponowne łączenie...';
      case 'closed':
        return 'Zakończono śledzenie';
      case 'error':
        return 'Błąd połączenia';
      default:
        return 'Łączenie...';
    }
  });

  readonly connectionBadgeClass = computed(() => {
    switch (this.connectionState()) {
      case 'connected':
        return 'bg-emerald-100 text-emerald-800';
      case 'reconnecting':
        return 'bg-amber-100 text-amber-800';
      case 'closed':
        return 'bg-slate-100 text-slate-700';
      case 'error':
        return 'bg-rose-100 text-rose-800';
      default:
        return 'bg-sky-100 text-sky-800';
    }
  });

  ngOnInit(): void {
    const num = (this.route.snapshot.paramMap.get('orderNumber') ?? '').replace(/^#/, '');
    const token = this.route.snapshot.queryParamMap.get('token');
    this.orderNumber.set(num);
    this.trackingToken.set(token);

    if (token) {
      this.connectSse(num, token);
      return;
    }

    this.kitchenApi.getOrderStatus(num).subscribe({
      next: (status) => {
        this.currentStatus.set(status.status);
        this.estimatedDeliveryMinutes.set(status.estimatedDeliveryMinutes);
        this.lastUpdated.set(status.updatedAt);
        if (status.trackingToken) {
          this.trackingToken.set(status.trackingToken);
          this.connectSse(num, status.trackingToken);
        } else {
          this.connectionState.set('closed');
        }
      },
      error: (err) => {
        this.connectionState.set('error');
        this.errorMessage.set(err?.error?.message ?? 'Nie udało się pobrać statusu zamówienia.');
      },
    });
  }

  ngOnDestroy(): void {
    this.closeSse();
  }

  cancelOrder(): void {
    this.cancelling.set(true);
    this.errorMessage.set(null);
    this.kitchenApi.cancelOrder(this.orderNumber(), this.trackingToken()).subscribe({
      next: (res) => {
        this.cancelling.set(false);
        this.currentStatus.set(res.status);
        this.estimatedDeliveryMinutes.set(res.estimatedDeliveryMinutes);
        this.lastUpdated.set(res.updatedAt);
      },
      error: (err) => {
        this.cancelling.set(false);
        this.errorMessage.set(err?.error?.message ?? 'Nie można anulować tego zamówienia.');
      },
    });
  }

  private connectSse(orderNumber: string, token: string): void {
    this.closeSse();
    this.connectionState.set('connecting');
    const url = this.kitchenApi.buildSseUrl(orderNumber, token);
    const source = new EventSource(url);
    this.eventSource = source;

    source.onopen = () => {
      this.connectionState.set('connected');
      this.errorMessage.set(null);
    };

    source.addEventListener('order-status', (rawEvent: MessageEvent<string>) => {
      const payload = JSON.parse(rawEvent.data) as OrderStatusEvent;
      this.currentStatus.set(payload.status);
      this.estimatedDeliveryMinutes.set(payload.estimatedDeliveryMinutes);
      this.lastUpdated.set(payload.timestamp);
      this.connectionState.set('connected');

      if (payload.status === 'DELIVERED' || payload.status === 'CANCELLED') {
        this.closeSse();
        this.connectionState.set('closed');
      }
    });

    source.onerror = () => {
      if (this.currentStatus() === 'DELIVERED' || this.currentStatus() === 'CANCELLED') {
        this.closeSse();
        this.connectionState.set('closed');
        return;
      }
      this.connectionState.set('reconnecting');
    };
  }

  private closeSse(): void {
    if (this.eventSource) {
      this.eventSource.close();
      this.eventSource = null;
    }
  }
}
