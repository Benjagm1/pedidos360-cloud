import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { AuditRecord, KpiReport, Order } from '../../core/models/api.models';
import { Pedidos360ApiService } from '../../core/services/pedidos360-api.service';
import { DataTableComponent } from '../../shared/components/data-table.component';
import { KpiCardComponent } from '../../shared/components/kpi-card.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [
    RouterLink,
    CurrencyPipe,
    DatePipe,
    KpiCardComponent,
    DataTableComponent,
    StatusBadgeComponent,
  ],
  template: `
    <div class="page-header">
      <div>
        <div class="page-eyebrow">Resumen Operativo</div>
        <h1 class="page-title">Hola, {{ auth.user()?.username || 'Equipo' }}</h1>
        <p class="page-subtitle">{{ roleHeadline() }}</p>
      </div>
      <div class="page-actions">
        @if (auth.hasAnyRole(['Admin', 'Operator', 'Customer'])) {
          <a routerLink="/orders" class="btn btn-primary">Ir a Pedidos</a>
        }
        @if (auth.isAdmin()) {
          <a routerLink="/report" class="btn btn-secondary">Ver Reportes Completos</a>
        }
      </div>
    </div>

    @if (deniedPath()) {
      <div class="alert alert-error" role="alert">
        <span>No tienes permisos para acceder a <strong>{{ deniedPath() }}</strong> con tu perfil actual.</span>
      </div>
    }

    @if (error()) {
      <div class="alert alert-error" role="alert">
        <span>{{ error() }}</span>
      </div>
    }

    <!-- Vista Admin: KPIs globales 24h -->
    @if (auth.isAdmin()) {
      <section class="kpi-grid" aria-label="KPIs Globales">
        <app-kpi-card
          label="Ventas Últimas 24h"
          [value]="(kpis()?.totalSales ?? 0) | currency : 'CLP' : 'symbol-narrow' : '1.0-0'"
          badge="24h"
          [accent]="true"
          hint="Excluye pedidos cancelados"
        />
        <app-kpi-card
          label="Pedidos Recibidos"
          [value]="kpis()?.totalOrders ?? 0"
          [hint]="'Entregados: ' + (kpis()?.deliveredOrdersCount ?? 0)"
        />
        <app-kpi-card
          label="Lead Time Promedio"
          [value]="(kpis()?.averageLeadTimeMinutes ?? 0) + ' min'"
          hint="Desde CREADO hasta ENTREGADO"
        />
        <app-kpi-card
          label="Pedidos En Curso"
          [value]="activeOrdersCount()"
          hint="Creado, aceptado, preparación y despacho"
        />
      </section>
    }

    <!-- Vista Operator / Customer / Admin: Tabla de pedidos relevantes -->
    @if (auth.hasAnyRole(['Admin', 'Operator', 'Customer'])) {
      <section class="section-block">
        <div class="section-head">
          <h2>{{ ordersSectionTitle() }}</h2>
          <a routerLink="/orders" class="btn btn-ghost btn-sm">Ver todos →</a>
        </div>

        <app-data-table
          [loading]="loading()"
          [empty]="highlightedOrders().length === 0"
          emptyTitle="Sin pedidos recientes"
          emptyDescription="Los pedidos creados aparecerán aquí en tiempo real."
          [totalCount]="highlightedOrders().length"
          countLabel="pedidos"
        >
          <table class="ops-table">
            <thead>
              <tr>
                <th>Pedido</th>
                <th>Cliente</th>
                <th>Estado</th>
                <th>Ítems</th>
                <th class="col-num">Total</th>
                <th>Fecha</th>
              </tr>
            </thead>
            <tbody>
              @for (order of highlightedOrders(); track order.id) {
                <tr>
                  <td class="font-mono tabular-nums">#{{ order.id }}</td>
                  <td>{{ order.customerEmail }}</td>
                  <td><app-status-badge [status]="order.status" /></td>
                  <td class="tabular-nums">{{ order.items.length }} prod.</td>
                  <td class="col-num">
                    <strong>{{ order.totalAmount | currency : 'CLP' : 'symbol-narrow' : '1.0-0' }}</strong>
                  </td>
                  <td class="tabular-nums">{{ order.createdAt | date : 'dd/MM HH:mm' }}</td>
                </tr>
              }
            </tbody>
          </table>
        </app-data-table>
      </section>
    }

    <!-- Vista Auditor (o Admin): Últimos registros de auditoría -->
    @if (auth.hasAnyRole(['Auditor']) && !auth.hasAnyRole(['Admin', 'Operator', 'Customer'])) {
      <section class="section-block">
        <div class="section-head">
          <h2>Últimos Eventos de Auditoría Inmutable</h2>
          <a routerLink="/audit" class="btn btn-ghost btn-sm">Explorar bitácora →</a>
        </div>

        <app-data-table
          [loading]="loading()"
          [empty]="recentAudit().length === 0"
          emptyTitle="Sin eventos de auditoría registrados"
          emptyDescription="Los eventos publicados en orders.events y audit.timeline aparecerán aquí."
          [totalCount]="recentAudit().length"
          countLabel="eventos"
        >
          <table class="ops-table">
            <thead>
              <tr>
                <th>Fecha</th>
                <th>Pedido</th>
                <th>Actor</th>
                <th>Acción</th>
                <th>Transición</th>
                <th>Origen</th>
              </tr>
            </thead>
            <tbody>
              @for (rec of recentAudit(); track rec.id) {
                <tr>
                  <td class="tabular-nums">{{ rec.timestamp | date : 'dd/MM HH:mm:ss' }}</td>
                  <td class="font-mono">{{ rec.orderId ? '#' + rec.orderId : '—' }}</td>
                  <td>{{ rec.actorEmail || 'system' }}</td>
                  <td><span class="code-chip">{{ rec.action }}</span></td>
                  <td>
                    @if (rec.newStatus) {
                      <app-status-badge [status]="rec.newStatus" />
                    } @else {
                      <span>—</span>
                    }
                  </td>
                  <td class="font-mono">{{ rec.sourceIp || '—' }}</td>
                </tr>
              }
            </tbody>
          </table>
        </app-data-table>
      </section>
    }
  `,
  styles: [
    `
      .section-block {
        margin-top: var(--space-2);
      }

      .section-head {
        display: flex;
        align-items: center;
        justify-content: space-between;
        margin-bottom: var(--space-3);

        h2 {
          font-size: 16px;
          font-weight: 700;
        }
      }
    `,
  ],
})
export class DashboardComponent implements OnInit {
  readonly auth = inject(AuthService);
  private readonly api = inject(Pedidos360ApiService);
  private readonly route = inject(ActivatedRoute);

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly deniedPath = signal<string | null>(null);

  readonly kpis = signal<KpiReport | null>(null);
  readonly orders = signal<Order[]>([]);
  readonly recentAudit = signal<AuditRecord[]>([]);

  readonly roleHeadline = computed(() => {
    if (this.auth.isAdmin()) {
      return 'Vista ejecutiva de ventas, despacho en curso e infraestructura de eventos.';
    }
    if (this.auth.isOperator()) {
      return 'Pedidos activos en cola de aceptación, obrador y despacho.';
    }
    if (this.auth.isAuditor()) {
      return 'Supervisión de trazabilidad inmutable y cumplimiento operativo.';
    }
    return 'Seguimiento actualizado de tus últimos pedidos.';
  });

  readonly ordersSectionTitle = computed(() => {
    if (this.auth.isOperator() && !this.auth.isAdmin()) {
      return 'Pedidos En Curso (Atención Inmediata)';
    }
    if (this.auth.isCustomer() && !this.auth.isAdmin() && !this.auth.isOperator()) {
      return 'Tus Últimos Pedidos';
    }
    return 'Actividad Reciente de Pedidos';
  });

  readonly activeOrdersCount = computed(() => {
    const active = this.kpis()?.activeOrdersByStatus;
    if (!active) return 0;
    return Object.values(active).reduce((acc, v) => acc + v, 0);
  });

  readonly highlightedOrders = computed(() => {
    const all = this.orders();
    if (this.auth.isOperator() && !this.auth.isAdmin()) {
      return all
        .filter((o) => o.status !== 'ENTREGADO' && o.status !== 'CANCELADO')
        .slice(0, 10);
    }
    if (this.auth.isCustomer() && !this.auth.isAdmin() && !this.auth.isOperator()) {
      const email = this.auth.user()?.email?.toLowerCase();
      const filtered = email ? all.filter((o) => o.customerEmail.toLowerCase() === email) : all;
      return filtered.slice(0, 10);
    }
    return all.slice(0, 8);
  });

  ngOnInit(): void {
    const denied = this.route.snapshot.queryParamMap.get('denied');
    if (denied) {
      this.deniedPath.set(denied);
    }
    this.loadData();
  }

  private loadData(): void {
    this.loading.set(true);
    this.error.set(null);

    if (this.auth.isAdmin()) {
      this.api.getKpis('last24h').subscribe({
        next: (res) => this.kpis.set(res.data),
        error: () => {},
      });
    }

    if (this.auth.hasAnyRole(['Admin', 'Operator', 'Customer'])) {
      this.api.getOrders().subscribe({
        next: (res) => {
          this.orders.set(res.data ?? []);
          this.loading.set(false);
        },
        error: (err) => {
          this.error.set(err?.error?.message || 'No se pudieron cargar los pedidos desde el BFF.');
          this.loading.set(false);
        },
      });
    } else if (this.auth.isAuditor()) {
      this.api.getAuditRecords().subscribe({
        next: (res) => {
          this.recentAudit.set((res.data ?? []).slice(0, 10));
          this.loading.set(false);
        },
        error: (err) => {
          this.error.set(err?.error?.message || 'No se pudieron cargar los eventos de auditoría.');
          this.loading.set(false);
        },
      });
    } else {
      this.loading.set(false);
    }
  }
}
