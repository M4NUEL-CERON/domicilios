import { Routes } from '@angular/router';
import { authGuard } from './core/auth.guard';
import { LoginPage } from './login/login-page';

// screen paths must never start like an API path (/auth, /pedidos...): the dev proxy and the hosting send those to the API
export const routes: Routes = [
  { path: 'login', component: LoginPage },
  // lazy: the orders screen is downloaded only after logging in
  {
    path: 'tablero',
    canActivate: [authGuard],
    loadComponent: () => import('./pedidos/pedidos-page').then((m) => m.PedidosPage),
  },
  { path: '', pathMatch: 'full', redirectTo: 'tablero' },
  { path: '**', redirectTo: 'tablero' },
];
