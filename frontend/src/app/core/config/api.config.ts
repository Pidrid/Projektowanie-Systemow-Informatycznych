export interface RuntimeApiConfig {
  clientApiBaseUrl?: string;
  kitchenApiBaseUrl?: string;
}

declare global {
  interface Window {
    __PIZZAFLOW_CONFIG__?: RuntimeApiConfig;
  }
}

const runtimeConfig = typeof window !== 'undefined' ? window.__PIZZAFLOW_CONFIG__ : undefined;

export const API_CONFIG = {
  clientApiBaseUrl: runtimeConfig?.clientApiBaseUrl ?? 'http://localhost:8081/api/client',
  kitchenApiBaseUrl: runtimeConfig?.kitchenApiBaseUrl ?? 'http://localhost:8082/api/kitchen',
};
