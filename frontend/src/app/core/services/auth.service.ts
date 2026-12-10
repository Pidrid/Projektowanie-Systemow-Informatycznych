import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { tap } from 'rxjs';

import { API_CONFIG } from '../config/api.config';
import { AuthResponse, LoginRequest, RegistrationRequest, UserRole } from '../models/api.models';

const SESSION_STORAGE_KEY = 'pizzaflow_session';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly sessionState = signal<AuthResponse | null>(this.loadInitialSession());

  readonly session = this.sessionState.asReadonly();
  readonly isAuthenticated = computed(() => {
    const current = this.sessionState();
    return current !== null && new Date(current.expiresAt).getTime() > Date.now();
  });
  readonly role = computed(() => (this.isAuthenticated() ? this.sessionState()!.role : null));
  readonly userId = computed(() => (this.isAuthenticated() ? this.sessionState()!.userId : null));
  readonly fullName = computed(() => (this.isAuthenticated() ? this.sessionState()!.fullName : null));
  readonly accessToken = computed(() => (this.isAuthenticated() ? this.sessionState()!.accessToken : null));

  login(request: LoginRequest) {
    return this.http
      .post<AuthResponse>(`${API_CONFIG.clientApiBaseUrl}/auth/login`, request)
      .pipe(tap((response) => this.saveSession(response)));
  }

  register(request: RegistrationRequest) {
    return this.http
      .post<AuthResponse>(`${API_CONFIG.clientApiBaseUrl}/auth/register`, request)
      .pipe(tap((response) => this.saveSession(response)));
  }

  logout(): void {
    this.sessionState.set(null);
    if (typeof sessionStorage !== 'undefined') {
      sessionStorage.removeItem(SESSION_STORAGE_KEY);
    }
  }

  hasAnyRole(allowedRoles: UserRole[]): boolean {
    const currentRole = this.role();
    return currentRole !== null && allowedRoles.includes(currentRole);
  }

  private saveSession(response: AuthResponse): void {
    this.sessionState.set(response);
    if (typeof sessionStorage !== 'undefined') {
      sessionStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(response));
    }
  }

  private loadInitialSession(): AuthResponse | null {
    if (typeof sessionStorage === 'undefined') {
      return null;
    }
    const raw = sessionStorage.getItem(SESSION_STORAGE_KEY);
    if (!raw) {
      return null;
    }
    try {
      const parsed = JSON.parse(raw) as AuthResponse;
      if (!parsed.accessToken || !parsed.expiresAt || new Date(parsed.expiresAt).getTime() <= Date.now()) {
        sessionStorage.removeItem(SESSION_STORAGE_KEY);
        return null;
      }
      return parsed;
    } catch {
      sessionStorage.removeItem(SESSION_STORAGE_KEY);
      return null;
    }
  }
}
