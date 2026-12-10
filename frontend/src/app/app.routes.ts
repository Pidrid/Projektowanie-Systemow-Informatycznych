import { Routes } from '@angular/router';

import { CartPageComponent } from './features/cart/cart-page.component';
import { MenuPageComponent } from './features/menu/menu-page.component';

export const routes: Routes = [
  { path: '', component: MenuPageComponent },
  { path: 'cart', component: CartPageComponent },
  { path: '**', redirectTo: '' },
];
