import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuditRecord } from '../../core/models/api.models';
import { Pedidos360ApiService } from '../../core/services/pedidos360-api.service';
import { DataTableComponent } from '../../shared/components/data-table.component';
import { FilterBarComponent } from '../../shared/components/filter-bar.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';

@Component({
  selector: 'app-audit',
  standalone: true,
  imports: [FormsModule, DatePipe, FilterBarComponent, DataTableComponent, StatusBadgeComponent],
  template: `
    <div class="page-header">
      <div>
        <div class="page-eyebrow">Cumplimiento y Trazabilidad</div>
        <h1 class="page-title">Auditoría Inmutable</h1>
        <p class="page-subtitle">
          Bitácora append-only alimentada desde <span class="code-chip">orders.events</span> y <span class="code-chip">audit.timeline</span>.
        </p>
      </div>
      <div class="page-actions">
        <button type="button" class="btn btn-secondary" (click)="loadAudit()">Actualizar</button>
      </div>
    </div>

    @if (error()) {
      <div class="alert alert-error" role="alert">
        <span>{{ error() }}</span>
      </div>
    }

    <app-filter-bar>
      <ng-container filters>
        <div class="field filter-field">
          <label class="field-label" for="audit-actor">Actor (Email)</label>
          <input id="audit-actor" class="input" placeholder="admin@pyme.cl" [(ngModel)]="actorEmail" />
        </div>
        <div class="field filter-sm">
          <label class="field-label" for="audit-order">Order ID</label>
          <input id="audit-order" type="number" class="input tabular-nums" placeholder="104" [(ngModel)]="orderId" />
        </div>
        <div class="field filter-field">
          <label class="field-label" for="audit-action">Acción</label>
          <input id="audit-action" class="input" placeholder="ORDER_STATUS_CHANGED" [(ngModel)]="action" />
        </div>
        <div class="field filter-sm">
          <label class="field-label" for="audit-from">Desde</label>
          <input id="audit-from" type="date" class="input" [(ngModel)]="from" />
        </div>
        <div class="field filter-sm">
          <label class="field-label" for="audit-to">Hasta</label>
          <input id="audit-to" type="date" class="input" [(ngModel)]="to" />
        </div>
      </ng-container>

      <ng-container actions>
        <button type="button" class="btn btn-secondary" (click)="clearFilters()">Limpiar</button>
        <button type="button" class="btn btn-primary" (click)="loadAudit()">Consultar</button>
      </ng-container>
    </app-filter-bar>

    <app-data-table
      [loading]="loading()"
      [empty]="records().length === 0"
      emptyTitle="Sin registros de auditoría para estos criterios"
      emptyDescription="Los eventos inmutables de pedidos y estados aparecerán aquí automáticamente."
      [totalCount]="records().length"
      countLabel="eventos"
    >
      <table class="ops-table">
        <thead>
          <tr>
            <th>Timestamp</th>
            <th>Order ID</th>
            <th>Actor</th>
            <th>Acción</th>
            <th>Transición</th>
            <th>Origen / IP</th>
            <th>Event ID</th>
          </tr>
        </thead>
        <tbody>
          @for (rec of records(); track rec.id) {
            <tr>
              <td class="tabular-nums">{{ rec.timestamp | date : 'dd/MM/yy HH:mm:ss' }}</td>
              <td class="font-mono tabular-nums">{{ rec.orderId ? '#' + rec.orderId : '—' }}</td>
              <td>{{ rec.actorEmail || 'system' }}</td>
              <td><span class="code-chip">{{ rec.action }}</span></td>
              <td>
                <div class="transition-cell">
                  @if (rec.previousStatus) {
                    <app-status-badge [status]="rec.previousStatus" />
                    <span class="arrow">→</span>
                  }
                  @if (rec.newStatus) {
                    <app-status-badge [status]="rec.newStatus" />
                  } @else {
                    <span>—</span>
                  }
                </div>
              </td>
              <td class="font-mono">{{ rec.sourceIp || '—' }}</td>
              <td class="font-mono event-id" [title]="rec.eventId">{{ rec.eventId.slice(0, 14) }}…</td>
            </tr>
          }
        </tbody>
      </table>
    </app-data-table>
  `,
  styles: [
    `
      .filter-field {
        min-width: 175px;
      }

      .filter-sm {
        min-width: 130px;
      }

      .transition-cell {
        display: inline-flex;
        align-items: center;
        gap: 6px;
      }

      .arrow {
        color: var(--ink-muted);
      }

      .event-id {
        font-size: 11.5px;
        color: var(--ink-muted);
      }
    `,
  ],
})
export class AuditComponent implements OnInit {
  private readonly api = inject(Pedidos360ApiService);

  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly records = signal<AuditRecord[]>([]);

  actorEmail = '';
  orderId = '';
  action = '';
  from = '';
  to = '';

  ngOnInit(): void {
    this.loadAudit();
  }

  loadAudit(): void {
    this.loading.set(true);
    this.error.set(null);

    this.api
      .getAuditRecords({
        actorEmail: this.actorEmail.trim() || undefined,
        orderId: this.orderId ? String(this.orderId) : undefined,
        action: this.action.trim() || undefined,
        from: this.from || undefined,
        to: this.to || undefined,
      })
      .subscribe({
        next: (res) => {
          this.records.set(res.data ?? []);
          this.loading.set(false);
        },
        error: (err) => {
          this.error.set(err?.error?.message || 'Error al consultar /api/audit.');
          this.loading.set(false);
        },
      });
  }

  clearFilters(): void {
    this.actorEmail = '';
    this.orderId = '';
    this.action = '';
    this.from = '';
    this.to = '';
    this.loadAudit();
  }
}
