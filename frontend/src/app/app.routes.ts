import { Routes } from '@angular/router';

import { roleGuard } from './core/guards/role.guard';
import { LoginPageComponent } from './features/auth/login-page.component';
import { CartPageComponent } from './features/cart/cart-page.component';
import { CheckoutPageComponent } from './features/checkout/checkout-page.component';
import { MenuPageComponent } from './features/menu/menu-page.component';
import { OrderHistoryPageComponent } from './features/orders/order-history-page.component';
import { OrderStatusPageComponent } from './features/orders/order-status-page.component';
import { CookPanelComponent } from './features/staff/cook-panel.component';
import { CourierPanelComponent } from './features/staff/courier-panel.component';
import { DispatchPanelComponent } from './features/staff/dispatch-panel.component';

export const routes: Routes = [
  { path: '', component: MenuPageComponent },
  { path: 'cart', component: CartPageComponent },
  { path: 'checkout', component: CheckoutPageComponent },
  { path: 'login', component: LoginPageComponent },
  { path: 'status/:orderNumber', component: OrderStatusPageComponent },
  { path: 'orders', component: OrderHistoryPageComponent, canActivate: [roleGuard(['CUSTOMER'])] },
  {
    path: 'staff/cook',
    component: CookPanelComponent,
    canActivate: [roleGuard(['COOK', 'DISPATCHER'])],
  },
  {
    path: 'staff/dispatch',
    component: DispatchPanelComponent,
    canActivate: [roleGuard(['DISPATCHER'])],
  },
  {
    path: 'staff/courier',
    component: CourierPanelComponent,
    canActivate: [roleGuard(['COURIER'])],
  },
  { path: '**', redirectTo: '' },
];
