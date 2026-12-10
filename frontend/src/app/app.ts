import { Component, computed, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { AuthService } from './core/services/auth.service';
import { CartService } from './core/services/cart.service';

@Component({
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  selector: 'app-root',
  templateUrl: './app.html',
})
export class App {
  readonly authService = inject(AuthService);
  readonly cartService = inject(CartService);
  private readonly router = inject(Router);

  readonly mobileMenuOpen = signal(false);

  readonly staffRoute = computed(() => {
    switch (this.authService.role()) {
      case 'COOK':
        return '/staff/cook';
      case 'DISPATCHER':
        return '/staff/dispatch';
      case 'COURIER':
        return '/staff/courier';
      default:
        return null;
    }
  });

  toggleMobileMenu(): void {
    this.mobileMenuOpen.update((open) => !open);
  }

  closeMobileMenu(): void {
    this.mobileMenuOpen.set(false);
  }

  logout(): void {
    this.authService.logout();
    this.closeMobileMenu();
    void this.router.navigate(['/']);
  }
}
