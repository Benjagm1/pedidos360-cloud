import { CurrencyPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { KpiReport, TopProduct } from '../../core/models/api.models';
import { Pedidos360ApiService } from '../../core/services/pedidos360-api.service';
import { DataTableComponent } from '../../shared/components/data-table.component';
import { KpiCardComponent } from '../../shared/components/kpi-card.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';

@Component({
  selector: 'app-report',
  standalone: true,
  imports: [CurrencyPipe, KpiCardComponent, DataTableComponent, StatusBadgeComponent],
  template: `
    <div class="page-header">
      <div>
        <div class="page-eyebrow">Analítica de Streaming · Kafka</div>
        <h1 class="page-title">Reportes y KPIs Operativos</h1>
        <p class="page-subtitle">
          Métricas agregadas en tiempo real desde <span class="code-chip">orders.events</span> en <span class="code-chip">pedidos_report</span>.
        </p>
      </div>
      <div class="page-actions">
        <div class="tabs range-tabs" role="tablist" aria-label="Rango temporal">
          @for (opt of rangeOptions; track opt.value) {
            <button
              type="button"
              class="tab-btn"
              [class.active]="selectedRange() === opt.value"
              (click)="selectRange(opt.value)"
            >
              {{ opt.label }}
            </button>
          }
        </div>
      </div>
    </div>

    @if (error()) {
      <div class="alert alert-error" role="alert">
        <span>{{ error() }}</span>
      </div>
    }

    <section class="kpi-grid">
      <app-kpi-card
        label="Ventas Totales"
        [value]="(kpis()?.totalSales ?? 0) | currency : 'CLP' : 'symbol-narrow' : '1.0-0'"
        [badge]="selectedRange()"
        [accent]="true"
        hint="Suma de pedidos no cancelados"
      />
      <app-kpi-card
        label="Total de Pedidos"
        [value]="kpis()?.totalOrders ?? 0"
        [hint]="'Entregados: ' + (kpis()?.deliveredOrdersCount ?? 0)"
      />
      <app-kpi-card
        label="Lead Time Promedio"
        [value]="(kpis()?.averageLeadTimeMinutes ?? 0) + ' min'"
        hint="CREADO → ENTREGADO"
      />
      <app-kpi-card
        label="Pedidos Activos"
        [value]="totalActiveOrders()"
        hint="En flujo operativo vigente"
      />
    </section>

    <div class="split-grid">
      <section class="surface-card">
        <div class="surface-card-header">
          <h2 class="surface-card-title">Ventas por Hora</h2>
          <span class="code-chip">{{ selectedRange() }}</span>
        </div>
        <div class="surface-card-body">
          @if ((kpis()?.salesByHour?.length ?? 0) === 0) {
            <p class="empty-note">Sin ventas registradas en este rango horario.</p>
          } @else {
            <div class="hourly-chart">
              @for (item of kpis()!.salesByHour; track item.hour) {
                <div class="hour-row">
                  <span class="hour-label font-mono tabular-nums">{{ item.hour.slice(11, 16) }}</span>
                  <div class="bar-track">
                    <div class="bar-fill" [style.width.%]="barPercent(item.totalSales)"></div>
                  </div>
                  <span class="hour-val tabular-nums">
                    {{ item.totalSales | currency : 'CLP' : 'symbol-narrow' : '1.0-0' }}
                    <small>({{ item.ordersCount }})</small>
                  </span>
                </div>
              }
            </div>
          }
        </div>
      </section>

      <section class="surface-card">
        <div class="surface-card-header">
          <h2 class="surface-card-title">Pedidos por Estado Activo</h2>
        </div>
        <div class="surface-card-body">
          <div class="status-list">
            @for (entry of statusEntries(); track entry.status) {
              <div class="status-row">
                <app-status-badge [status]="entry.status" />
                <strong class="status-count tabular-nums">{{ entry.count }}</strong>
              </div>
            }
          </div>
        </div>
      </section>
    </div>

    <section class="top-block">
      <div class="section-head">
        <h2>Ranking de Productos Más Vendidos ({{ topRangeLabel() }})</h2>
      </div>

      <app-data-table
        [loading]="loading()"
        [empty]="topProducts().length === 0"
        emptyTitle="Sin ranking de productos todavía"
        emptyDescription="A medida que se procesen pedidos en Kafka, los productos más vendidos aparecerán aquí."
        [totalCount]="topProducts().length"
        countLabel="productos"
      >
        <table class="ops-table">
          <thead>
            <tr>
              <th>#</th>
              <th>Producto</th>
              <th class="col-num">Unidades Vendidas</th>
              <th class="col-num">Pedidos</th>
              <th class="col-num">Ingresos Totales</th>
            </tr>
          </thead>
          <tbody>
            @for (prod of topProducts(); track prod.productId; let idx = $index) {
              <tr>
                <td class="font-mono tabular-nums">{{ idx + 1 }}</td>
                <td><strong>{{ prod.productName }}</strong></td>
                <td class="col-num"><strong>{{ prod.totalQuantitySold }}</strong></td>
                <td class="col-num">{{ prod.ordersCount }}</td>
                <td class="col-num">
                  <strong>{{ prod.totalRevenue | currency : 'CLP' : 'symbol-narrow' : '1.0-0' }}</strong>
                </td>
              </tr>
            }
          </tbody>
        </table>
      </app-data-table>
    </section>
  `,
  styles: [
    `
      .range-tabs {
        margin-bottom: 0;
      }

      .empty-note {
        margin: 0;
        color: var(--ink-muted);
        font-size: 13px;
      }

      .hourly-chart {
        display: flex;
        flex-direction: column;
        gap: 10px;
      }

      .hour-row {
        display: grid;
        grid-template-columns: 48px 1fr 125px;
        align-items: center;
        gap: 10px;
        font-size: 12.5px;
      }

      .hour-label {
        color: var(--ink-muted);
      }

      .bar-track {
        height: 10px;
        border-radius: var(--radius-pill);
        background-color: var(--bg-surface-muted);
        overflow: hidden;
      }

      .bar-fill {
        height: 100%;
        border-radius: var(--radius-pill);
        background-color: var(--accent-primary);
        min-width: 4px;
        transition: width 260ms var(--ease-standard);
      }

      .hour-val {
        text-align: right;
        font-weight: 600;
        color: var(--ink-primary);

        small {
          color: var(--ink-muted);
          font-weight: 500;
        }
      }

      .status-list {
        display: flex;
        flex-direction: column;
        gap: 12px;
      }

      .status-row {
        display: flex;
        align-items: center;
        justify-content: space-between;
        padding-bottom: 10px;
        border-bottom: 1px solid var(--border-subtle);

        &:last-child {
          padding-bottom: 0;
          border-bottom: none;
        }
      }

      .status-count {
        font-size: 18px;
        font-family: var(--font-display);
      }

      .top-block {
        margin-top: var(--space-6);
      }

      .section-head {
        margin-bottom: var(--space-3);

        h2 {
          font-size: 16px;
          font-weight: 700;
        }
      }
    `,
  ],
})
export class ReportComponent implements OnInit {
  private readonly api = inject(Pedidos360ApiService);

  readonly rangeOptions = [
    { label: '24 horas', value: 'last24h' },
    { label: '7 días', value: 'last7d' },
    { label: '30 días', value: 'last30d' },
    { label: 'Histórico', value: 'all' },
  ];

  readonly selectedRange = signal('last24h');
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly kpis = signal<KpiReport | null>(null);
  readonly topProducts = signal<TopProduct[]>([]);

  readonly topRangeLabel = computed(() =>
    this.selectedRange() === 'last24h' ? 'last7d' : this.selectedRange()
  );

  readonly totalActiveOrders = computed(() => {
    const active = this.kpis()?.activeOrdersByStatus;
    if (!active) return 0;
    return Object.values(active).reduce((acc, v) => acc + v, 0);
  });

  readonly statusEntries = computed(() => {
    const map = this.kpis()?.ordersByStatus ?? {};
    return Object.entries(map).map(([status, count]) => ({ status, count }));
  });

  readonly maxHourlySales = computed(() => {
    const list = this.kpis()?.salesByHour ?? [];
    return list.reduce((max, item) => Math.max(max, item.totalSales), 1);
  });

  ngOnInit(): void {
    this.loadReport();
  }

  selectRange(range: string): void {
    this.selectedRange.set(range);
    this.loadReport();
  }

  barPercent(value: number): number {
    return Math.round((value / this.maxHourlySales()) * 100);
  }

  private loadReport(): void {
    this.loading.set(true);
    this.error.set(null);

    this.api.getKpis(this.selectedRange()).subscribe({
      next: (res) => {
        this.kpis.set(res.data);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err?.error?.message || 'Error al cargar KPIs desde /api/report/kpis.');
        this.loading.set(false);
      },
    });

    this.api.getTopProducts(this.topRangeLabel(), 10).subscribe({
      next: (res) => this.topProducts.set(res.data ?? []),
      error: () => {},
    });
  }
}
