import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';

import { API_CONFIG } from '../config/api.config';
import { AuthService } from '../services/auth.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const token = authService.accessToken();

  const targetsPizzaFlowApi =
    req.url.startsWith(API_CONFIG.clientApiBaseUrl) || req.url.startsWith(API_CONFIG.kitchenApiBaseUrl);

  if (!token || !targetsPizzaFlowApi) {
    return next(req);
  }

  return next(
    req.clone({
      setHeaders: {
        Authorization: `Bearer ${token}`,
      },
    }),
  );
};
