import { Routes } from '@angular/router';
import { roleGuard } from './core/auth/role.guard';
import { AppShellComponent } from './shared/components/app-shell.component';

export const routes: Routes = [
  {
    path: 'login',
    loadComponent: () =>
      import('./features/auth/login.component').then((m) => m.LoginComponent),
  },
  {
    path: 'auth/callback',
    loadComponent: () =>
      import('./features/auth/auth-callback.component').then((m) => m.AuthCallbackComponent),
  },
  {
    path: '',
    component: AppShellComponent,
    canActivate: [roleGuard],
    children: [
      {
        path: 'dashboard',
        canActivate: [roleGuard],
        data: { roles: ['Admin', 'Operator', 'Customer', 'Auditor'] },
        loadComponent: () =>
          import('./features/dashboard/dashboard.component').then((m) => m.DashboardComponent),
      },
      {
        path: 'orders',
        canActivate: [roleGuard],
        data: { roles: ['Admin', 'Operator', 'Customer'] },
        loadComponent: () =>
          import('./features/orders/orders.component').then((m) => m.OrdersComponent),
      },
      {
        path: 'catalog',
        canActivate: [roleGuard],
        data: { roles: ['Admin', 'Operator', 'Customer'] },
        loadComponent: () =>
          import('./features/catalog/catalog.component').then((m) => m.CatalogComponent),
      },
      {
        path: 'report',
        canActivate: [roleGuard],
        data: { roles: ['Admin'] },
        loadComponent: () =>
          import('./features/report/report.component').then((m) => m.ReportComponent),
      },
      {
        path: 'audit',
        canActivate: [roleGuard],
        data: { roles: ['Admin', 'Auditor'] },
        loadComponent: () =>
          import('./features/audit/audit.component').then((m) => m.AuditComponent),
      },
      {
        path: 'admin/mq',
        canActivate: [roleGuard],
        data: { roles: ['Admin'] },
        loadComponent: () =>
          import('./features/admin/mq-admin.component').then((m) => m.MqAdminComponent),
      },
      {
        path: 'admin/kafka',
        canActivate: [roleGuard],
        data: { roles: ['Admin'] },
        loadComponent: () =>
          import('./features/admin/kafka-admin.component').then((m) => m.KafkaAdminComponent),
      },
      {
        path: '',
        pathMatch: 'full',
        redirectTo: 'dashboard',
      },
    ],
  },
  {
    path: '**',
    redirectTo: 'dashboard',
  },
];
