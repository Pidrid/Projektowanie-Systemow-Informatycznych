import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

import { API_CONFIG } from '../config/api.config';
import {
  CourierView,
  DeliveryResponse,
  IngredientAvailabilityResult,
  IngredientView,
  KitchenQueueSnapshot,
  OrderStatus,
  OrderStatusResponse,
  ReadyOrderView,
} from '../models/api.models';

@Injectable({ providedIn: 'root' })
export class KitchenApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = API_CONFIG.kitchenApiBaseUrl;

  getOrderStatus(orderNumber: string, trackingToken?: string | null) {
    let params = new HttpParams();
    if (trackingToken) {
      params = params.set('trackingToken', trackingToken);
    }
    return this.http.get<OrderStatusResponse>(
      `${this.baseUrl}/orders/${encodeURIComponent(stripHash(orderNumber))}`,
      { params },
    );
  }

  cancelOrder(orderNumber: string, trackingToken?: string | null) {
    let params = new HttpParams();
    if (trackingToken) {
      params = params.set('trackingToken', trackingToken);
    }
    return this.http.post<OrderStatusResponse>(
      `${this.baseUrl}/orders/${encodeURIComponent(stripHash(orderNumber))}/cancel`,
      {},
      { params },
    );
  }

  buildSseUrl(orderNumber: string, trackingToken: string): string {
    const cleanNumber = encodeURIComponent(stripHash(orderNumber));
    return `${this.baseUrl}/orders/${cleanNumber}/events?trackingToken=${encodeURIComponent(trackingToken)}`;
  }

  getCookQueue() {
    return this.http.get<KitchenQueueSnapshot>(`${this.baseUrl}/cook/queue`);
  }

  updateDineInCount(dineInPizzaCount: number) {
    return this.http.patch<KitchenQueueSnapshot>(`${this.baseUrl}/cook/queue/dine-in`, {
      dineInPizzaCount,
    });
  }

  updateOrderStatus(orderId: number, status: OrderStatus) {
    return this.http.patch<OrderStatusResponse>(`${this.baseUrl}/cook/orders/${orderId}/status`, {
      status,
    });
  }

  listIngredients() {
    return this.http.get<IngredientView[]>(`${this.baseUrl}/ingredients`);
  }

  updateIngredientAvailability(id: number, available: boolean) {
    return this.http.patch<IngredientAvailabilityResult>(
      `${this.baseUrl}/ingredients/${id}/availability`,
      { available },
    );
  }

  listReadyOrders() {
    return this.http.get<ReadyOrderView[]>(`${this.baseUrl}/dispatch/ready-orders`);
  }

  listCouriers() {
    return this.http.get<CourierView[]>(`${this.baseUrl}/dispatch/couriers`);
  }

  assignDelivery(courierId: number, orderIds: number[]) {
    return this.http.post<DeliveryResponse>(`${this.baseUrl}/dispatch/deliveries`, {
      courierId,
      orderIds,
    });
  }

  listCourierDeliveries() {
    return this.http.get<DeliveryResponse[]>(`${this.baseUrl}/courier/deliveries`);
  }

  markOrderDelivered(deliveryId: number, orderId: number) {
    return this.http.patch<DeliveryResponse>(
      `${this.baseUrl}/courier/deliveries/${deliveryId}/orders/${orderId}/deliver`,
      {},
    );
  }
}

function stripHash(orderNumber: string): string {
  return orderNumber.startsWith('#') ? orderNumber.substring(1) : orderNumber;
}
