import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';

import { AuthResponse } from '../../core/models/api.models';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-login-page',
  imports: [FormsModule],
  template: `
    <section class="mx-auto max-w-md py-6">
      <div class="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
        <div class="flex rounded-2xl bg-slate-100 p-1">
          <button
            type="button"
            (click)="mode.set('login'); errorMessage.set(null)"
            [class]="mode() === 'login' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600'"
            class="flex-1 rounded-xl py-2 text-sm font-semibold transition"
          >
            Logowanie
          </button>
          <button
            type="button"
            (click)="mode.set('register'); errorMessage.set(null)"
            [class]="mode() === 'register' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600'"
            class="flex-1 rounded-xl py-2 text-sm font-semibold transition"
          >
            Rejestracja klienta
          </button>
        </div>

        @if (errorMessage()) {
          <p class="mt-4 rounded-xl bg-rose-50 px-3.5 py-2.5 text-sm text-rose-700">{{ errorMessage() }}</p>
        }

        @if (mode() === 'login') {
          <form (ngSubmit)="submitLogin()" class="mt-6 space-y-4">
            <div>
              <label for="loginField" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                Login lub e-mail
              </label>
              <input
                id="loginField"
                name="login"
                type="text"
                required
                [(ngModel)]="loginForm.login"
                class="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>
            <div>
              <label for="passwordField" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                Hasło
              </label>
              <input
                id="passwordField"
                name="password"
                type="password"
                required
                [(ngModel)]="loginForm.password"
                class="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>
            <button
              type="submit"
              [disabled]="submitting()"
              class="w-full rounded-2xl bg-[#e95c35] py-3 text-sm font-semibold text-white transition hover:bg-[#d24c27] disabled:opacity-60"
            >
              {{ submitting() ? 'Logowanie...' : 'Zaloguj się' }}
            </button>
          </form>
        } @else {
          <form (ngSubmit)="submitRegister()" class="mt-6 space-y-4">
            <div>
              <label for="regName" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                Imię i nazwisko
              </label>
              <input
                id="regName"
                name="fullName"
                type="text"
                required
                [(ngModel)]="registerForm.fullName"
                class="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>
            <div>
              <label for="regEmail" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                E-mail
              </label>
              <input
                id="regEmail"
                name="email"
                type="email"
                required
                [(ngModel)]="registerForm.email"
                class="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>
            <div>
              <label for="regPhone" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                Telefon
              </label>
              <input
                id="regPhone"
                name="phone"
                type="tel"
                required
                [(ngModel)]="registerForm.phone"
                class="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>
            <div>
              <label for="regLogin" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                Login
              </label>
              <input
                id="regLogin"
                name="login"
                type="text"
                required
                [(ngModel)]="registerForm.login"
                class="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>
            <div>
              <label for="regPassword" class="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                Hasło
              </label>
              <input
                id="regPassword"
                name="password"
                type="password"
                required
                minlength="8"
                [(ngModel)]="registerForm.password"
                class="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
              />
            </div>
            <button
              type="submit"
              [disabled]="submitting()"
              class="w-full rounded-2xl bg-[#193329] py-3 text-sm font-semibold text-white transition hover:bg-emerald-950 disabled:opacity-60"
            >
              {{ submitting() ? 'Tworzenie konta...' : 'Utwórz konto' }}
            </button>
          </form>
        }
      </div>
    </section>
  `,
})
export class LoginPageComponent {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  readonly mode = signal<'login' | 'register'>('login');
  readonly submitting = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);

  loginForm = { login: '', password: '' };
  registerForm = { fullName: '', email: '', phone: '', login: '', password: '' };

  submitLogin(): void {
    this.submitting.set(true);
    this.errorMessage.set(null);
    this.authService.login(this.loginForm).subscribe({
      next: (res) => {
        this.submitting.set(false);
        this.redirectByRole(res);
      },
      error: (err) => {
        this.submitting.set(false);
        this.errorMessage.set(err?.error?.message ?? 'Nieprawidłowy login lub hasło.');
      },
    });
  }

  submitRegister(): void {
    this.submitting.set(true);
    this.errorMessage.set(null);
    this.authService.register(this.registerForm).subscribe({
      next: (res) => {
        this.submitting.set(false);
        this.redirectByRole(res);
      },
      error: (err) => {
        this.submitting.set(false);
        this.errorMessage.set(err?.error?.message ?? 'Nie udało się utworzyć konta.');
      },
    });
  }

  private redirectByRole(auth: AuthResponse): void {
    switch (auth.role) {
      case 'COOK':
        void this.router.navigate(['/staff/cook']);
        break;
      case 'DISPATCHER':
        void this.router.navigate(['/staff/dispatch']);
        break;
      case 'COURIER':
        void this.router.navigate(['/staff/courier']);
        break;
      default:
        void this.router.navigate(['/']);
        break;
    }
  }
}
