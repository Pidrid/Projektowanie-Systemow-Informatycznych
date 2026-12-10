import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

import { API_CONFIG } from '../config/api.config';
import {
  AddressResponse,
  CartSummary,
  CartValidationRequest,
  ConfigurePizzaRequest,
  DeliveryEstimateRequest,
  DeliveryEstimateResponse,
  MenuCategory,
  MenuResponse,
  OrderHistoryItem,
  PizzaConfigurationResponse,
  PlaceOrderRequest,
  PlaceOrderResponse,
} from '../models/api.models';

@Injectable({ providedIn: 'root' })
export class ClientApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = API_CONFIG.clientApiBaseUrl;

  getMenu(category?: MenuCategory | null, available: boolean | null = true) {
    let params = new HttpParams();
    if (category) {
      params = params.set('category', category);
    }
    if (available !== null) {
      params = params.set('available', String(available));
    }
    return this.http.get<MenuResponse>(`${this.baseUrl}/menu`, { params });
  }

  configurePizza(request: ConfigurePizzaRequest) {
    return this.http.post<PizzaConfigurationResponse>(`${this.baseUrl}/menu/configurations`, request);
  }

  validateCart(request: CartValidationRequest) {
    return this.http.post<CartSummary>(`${this.baseUrl}/cart/validate`, request);
  }

  estimateDelivery(request: DeliveryEstimateRequest) {
    return this.http.post<DeliveryEstimateResponse>(`${this.baseUrl}/delivery/estimate`, request);
  }

  getAddresses() {
    return this.http.get<AddressResponse[]>(`${this.baseUrl}/addresses`);
  }

  createAddress(request: DeliveryEstimateRequest) {
    return this.http.post<AddressResponse>(`${this.baseUrl}/addresses`, request);
  }

  placeOrder(request: PlaceOrderRequest) {
    return this.http.post<PlaceOrderResponse>(`${this.baseUrl}/orders`, request);
  }

  getOrderHistory() {
    return this.http.get<OrderHistoryItem[]>(`${this.baseUrl}/orders`);
  }
}
