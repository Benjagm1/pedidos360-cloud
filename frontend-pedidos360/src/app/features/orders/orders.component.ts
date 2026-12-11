import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../core/auth/auth.service';
import { Order, OrderStatus, Product } from '../../core/models/api.models';
import { Pedidos360ApiService } from '../../core/services/pedidos360-api.service';
import { DataTableComponent } from '../../shared/components/data-table.component';
import { FilterBarComponent } from '../../shared/components/filter-bar.component';
import { ModalDrawerComponent } from '../../shared/components/modal-drawer.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';

interface DraftOrderLine {
  productId: number;
  productName: string;
  unitPrice: number;
  maxStock: number;
  quantity: number;
}

@Component({
  selector: 'app-orders',
  standalone: true,
  imports: [
    FormsModule,
    CurrencyPipe,
    DatePipe,
    FilterBarComponent,
    DataTableComponent,
    StatusBadgeComponent,
    ModalDrawerComponent,
  ],
  template: `
    <div class="page-header">
      <div>
        <div class="page-eyebrow">Gestión de Comandas</div>
        <h1 class="page-title">Pedidos y Despacho</h1>
        <p class="page-subtitle">
          Flujo operativo estricto: CREADO → ACEPTADO (descuenta stock) → EN_PREPARACIÓN → DESPACHADO → ENTREGADO.
        </p>
      </div>
      <div class="page-actions">
        <button type="button" class="btn btn-secondary" (click)="loadOrders()">Actualizar</button>
        <button type="button" class="btn btn-primary" (click)="openCreateDrawer()">
          + Nuevo Pedido
        </button>
      </div>
    </div>

    @if (feedback()) {
      <div class="alert alert-success" role="status">
        <span>{{ feedback() }}</span>
        <button type="button" class="btn btn-ghost btn-sm" (click)="feedback.set(null)">✕</button>
      </div>
    }

    @if (error()) {
      <div class="alert alert-error" role="alert">
        <span>{{ error() }}</span>
        <button type="button" class="btn btn-ghost btn-sm" (click)="error.set(null)">✕</button>
      </div>
    }

    <app-filter-bar>
      <ng-container filters>
        <div class="field filter-field">
          <label class="field-label" for="order-status-filter">Estado</label>
          <select id="order-status-filter" class="select" [(ngModel)]="filterStatus">
            <option value="">Todos los estados</option>
            <option value="CREADO">CREADO</option>
            <option value="ACEPTADO">ACEPTADO</option>
            <option value="EN_PREPARACION">EN_PREPARACIÓN</option>
            <option value="DESPACHADO">DESPACHADO</option>
            <option value="ENTREGADO">ENTREGADO</option>
            <option value="CANCELADO">CANCELADO</option>
          </select>
        </div>

        <div class="field filter-field">
          <label class="field-label" for="order-from-filter">Desde</label>
          <input id="order-from-filter" type="date" class="input" [(ngModel)]="filterFrom" />
        </div>

        <div class="field filter-field">
          <label class="field-label" for="order-to-filter">Hasta</label>
          <input id="order-to-filter" type="date" class="input" [(ngModel)]="filterTo" />
        </div>
      </ng-container>

      <ng-container actions>
        <button type="button" class="btn btn-secondary" (click)="clearFilters()">Limpiar</button>
        <button type="button" class="btn btn-primary" (click)="loadOrders()">Filtrar</button>
      </ng-container>
    </app-filter-bar>

    <app-data-table
      [loading]="loading()"
      [empty]="orders().length === 0"
      emptyTitle="No se encontraron pedidos"
      emptyDescription="Crea un nuevo pedido o amplía el rango de búsqueda."
      [totalCount]="orders().length"
      countLabel="pedidos"
    >
      <table class="ops-table">
        <thead>
          <tr>
            <th>ID</th>
            <th>Cliente</th>
            <th>Detalle de Ítems</th>
            <th>Estado</th>
            <th class="col-num">Total</th>
            <th>Creado</th>
            @if (canManageStatus()) {
              <th class="col-actions">Avanzar Estado</th>
            }
          </tr>
        </thead>
        <tbody>
          @for (order of orders(); track order.id) {
            <tr>
              <td class="font-mono tabular-nums">#{{ order.id }}</td>
              <td>
                <div class="cell-primary">{{ order.customerEmail }}</div>
                @if (order.notes) {
                  <div class="cell-secondary">{{ order.notes }}</div>
                }
              </td>
              <td>
                <div class="items-summary">
                  @for (item of order.items; track item.id ?? item.productId) {
                    <span class="item-pill tabular-nums">
                      {{ item.quantity }}× {{ item.productName }}
                    </span>
                  }
                </div>
              </td>
              <td>
                <app-status-badge [status]="order.status" />
                @if (order.acceptedAt) {
                  <div class="cell-secondary tabular-nums">
                    Aceptado: {{ order.acceptedAt | date : 'HH:mm' }}
                  </div>
                }
              </td>
              <td class="col-num">
                <strong>{{ order.totalAmount | currency : 'CLP' : 'symbol-narrow' : '1.0-0' }}</strong>
              </td>
              <td class="tabular-nums">{{ order.createdAt | date : 'dd/MM/yy HH:mm' }}</td>

              @if (canManageStatus()) {
                <td class="col-actions">
                  <div class="action-row">
                    @if (nextStatusFor(order); as nextSt) {
                      <button
                        type="button"
                        class="btn btn-primary btn-sm"
                        [disabled]="updatingOrderId() === order.id || !canDispatchSafely(order, nextSt)"
                        [title]="transitionTooltip(order, nextSt)"
                        (click)="advanceStatus(order, nextSt)"
                      >
                        {{ actionLabel(nextSt) }}
                      </button>
                    }
                    @if (canCancel(order)) {
                      <button
                        type="button"
                        class="btn btn-danger btn-sm"
                        [disabled]="updatingOrderId() === order.id"
                        (click)="advanceStatus(order, 'CANCELADO')"
                      >
                        Cancelar
                      </button>
                    }
                    @if (!nextStatusFor(order) && !canCancel(order)) {
                      <span class="terminal-label">Cerrado</span>
                    }
                  </div>
                </td>
              }
            </tr>
          }
        </tbody>
      </table>
    </app-data-table>

    <!-- Drawer de Creación de Pedido -->
    <app-modal-drawer
      [open]="drawerOpen()"
      eyebrow="Nueva Comanda"
      title="Crear Pedido"
      (close)="drawerOpen.set(false)"
    >
      <div class="field">
        <label class="field-label" for="new-order-email">Correo del Cliente *</label>
        <input
          id="new-order-email"
          type="email"
          class="input"
          placeholder="cliente@panaderia.cl"
          [(ngModel)]="newCustomerEmail"
        />
      </div>

      <div class="field">
        <label class="field-label" for="new-order-notes">Notas de Obrador / Despacho</label>
        <textarea
          id="new-order-notes"
          class="textarea"
          placeholder="Ej. Entregar antes de las 08:30 AM (o incluir 'FALLA' para probar DLQ en RabbitMQ)"
          [(ngModel)]="newNotes"
        ></textarea>
      </div>

      <div class="catalog-picker">
        <div class="picker-head">
          <span class="field-label">Seleccionar Productos del Catálogo</span>
          <span class="picker-count tabular-nums">{{ activeProducts().length }} disponibles</span>
        </div>

        @if (loadingCatalog()) {
          <p class="cell-secondary">Cargando catálogo de productos…</p>
        } @else if (activeProducts().length === 0) {
          <p class="cell-secondary">No hay productos activos con stock en el catálogo.</p>
        } @else {
          <div class="picker-list">
            @for (prod of activeProducts(); track prod.id) {
              <div class="picker-item">
                <div>
                  <div class="cell-primary">{{ prod.name }}</div>
                  <div class="cell-secondary tabular-nums">
                    {{ prod.price | currency : 'CLP' : 'symbol-narrow' : '1.0-0' }} · Stock: {{ prod.stock }}
                  </div>
                </div>
                <button
                  type="button"
                  class="btn btn-secondary btn-sm"
                  [disabled]="prod.stock <= 0"
                  (click)="addProductLine(prod)"
                >
                  + Agregar
                </button>
              </div>
            }
          </div>
        }
      </div>

      @if (draftLines().length > 0) {
        <div class="draft-summary">
          <div class="field-label">Ítems del Pedido</div>
          @for (line of draftLines(); track line.productId) {
            <div class="draft-line">
              <div class="draft-info">
                <span class="cell-primary">{{ line.productName }}</span>
                <span class="cell-secondary tabular-nums">
                  {{ line.unitPrice | currency : 'CLP' : 'symbol-narrow' : '1.0-0' }} c/u
                </span>
              </div>
              <div class="draft-qty">
                <input
                  type="number"
                  class="input qty-input tabular-nums"
                  min="1"
                  [max]="line.maxStock"
                  [ngModel]="line.quantity"
                  (ngModelChange)="updateLineQty(line.productId, $event)"
                />
                <button
                  type="button"
                  class="btn btn-ghost btn-sm"
                  aria-label="Quitar ítem"
                  (click)="removeLine(line.productId)"
                >
                  ✕
                </button>
              </div>
            </div>
          }
          <div class="draft-total tabular-nums">
            <span>Total Estimado</span>
            <strong>{{ draftTotal() | currency : 'CLP' : 'symbol-narrow' : '1.0-0' }}</strong>
          </div>
        </div>
      }

      <ng-container drawer-footer>
        <button type="button" class="btn btn-secondary" (click)="drawerOpen.set(false)">
          Cancelar
        </button>
        <button
          type="button"
          class="btn btn-primary"
          [disabled]="submitting() || !canSubmitOrder()"
          (click)="submitOrder()"
        >
          {{ submitting() ? 'Creando…' : 'Confirmar Pedido (CREADO)' }}
        </button>
      </ng-container>
    </app-modal-drawer>
  `,
  styles: [
    `
      .filter-field {
        min-width: 165px;
      }

      .cell-primary {
        font-weight: 600;
        color: var(--ink-primary);
      }

      .cell-secondary {
        font-size: 12px;
        color: var(--ink-muted);
        margin-top: 2px;
      }

      .items-summary {
        display: flex;
        flex-wrap: wrap;
        gap: 5px;
      }

      .item-pill {
        display: inline-block;
        padding: 2px 7px;
        border-radius: 5px;
        background-color: var(--bg-surface-muted);
        border: 1px solid var(--border-subtle);
        font-size: 11.5px;
        color: var(--ink-primary);
      }

      .action-row {
        display: inline-flex;
        align-items: center;
        gap: 6px;
      }

      .terminal-label {
        font-size: 12px;
        color: var(--ink-muted);
      }

      .catalog-picker {
        border: 1px solid var(--border-subtle);
        border-radius: var(--radius-md);
        padding: var(--space-3);
        background-color: var(--bg-surface-subtle);
      }

      .picker-head {
        display: flex;
        align-items: center;
        justify-content: space-between;
        margin-bottom: 8px;
      }

      .picker-count {
        font-size: 11.5px;
        color: var(--ink-muted);
      }

      .picker-list {
        display: flex;
        flex-direction: column;
        gap: 8px;
        max-height: 210px;
        overflow-y: auto;
      }

      .picker-item {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 10px;
        padding: 8px 10px;
        background-color: var(--bg-surface);
        border: 1px solid var(--border-subtle);
        border-radius: var(--radius-sm);
      }

      .draft-summary {
        display: flex;
        flex-direction: column;
        gap: 8px;
        padding-top: var(--space-3);
        border-top: 1px solid var(--border-subtle);
      }

      .draft-line {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 10px;
      }

      .draft-info {
        display: flex;
        flex-direction: column;
      }

      .draft-qty {
        display: flex;
        align-items: center;
        gap: 6px;
      }

      .qty-input {
        width: 72px;
        text-align: right;
      }

      .draft-total {
        display: flex;
        align-items: center;
        justify-content: space-between;
        padding-top: 10px;
        margin-top: 4px;
        border-top: 1px dashed var(--border-strong);
        font-size: 15px;
      }
    `,
  ],
})
export class OrdersComponent implements OnInit {
  readonly auth = inject(AuthService);
  private readonly api = inject(Pedidos360ApiService);

  readonly loading = signal(false);
  readonly loadingCatalog = signal(false);
  readonly submitting = signal(false);
  readonly updatingOrderId = signal<number | null>(null);
  readonly drawerOpen = signal(false);
  readonly error = signal<string | null>(null);
  readonly feedback = signal<string | null>(null);

  readonly orders = signal<Order[]>([]);
  readonly activeProducts = signal<Product[]>([]);
  readonly draftLines = signal<DraftOrderLine[]>([]);

  filterStatus = '';
  filterFrom = '';
  filterTo = '';

  newCustomerEmail = '';
  newNotes = '';

  readonly canManageStatus = computed(() => this.auth.hasAnyRole(['Admin', 'Operator']));

  readonly draftTotal = computed(() =>
    this.draftLines().reduce((acc, l) => acc + l.unitPrice * l.quantity, 0)
  );

  ngOnInit(): void {
    this.loadOrders();
  }

  loadOrders(): void {
    this.loading.set(true);
    this.error.set(null);

    this.api
      .getOrders({
        status: this.filterStatus || undefined,
        from: this.filterFrom || undefined,
        to: this.filterTo || undefined,
      })
      .subscribe({
        next: (res) => {
          this.orders.set(res.data ?? []);
          this.loading.set(false);
        },
        error: (err) => {
          this.error.set(err?.error?.message || 'Error al cargar pedidos desde /api/orders.');
          this.loading.set(false);
        },
      });
  }

  clearFilters(): void {
    this.filterStatus = '';
    this.filterFrom = '';
    this.filterTo = '';
    this.loadOrders();
  }

  openCreateDrawer(): void {
    this.newCustomerEmail = this.auth.user()?.email || '';
    this.newNotes = '';
    this.draftLines.set([]);
    this.drawerOpen.set(true);
    this.loadingCatalog.set(true);

    this.api.getProducts(true).subscribe({
      next: (res) => {
        this.activeProducts.set(res.data ?? []);
        this.loadingCatalog.set(false);
      },
      error: () => {
        this.loadingCatalog.set(false);
      },
    });
  }

  addProductLine(product: Product): void {
    const lines = [...this.draftLines()];
    const existing = lines.find((l) => l.productId === product.id);
    if (existing) {
      existing.quantity = Math.min(existing.quantity + 1, product.stock);
    } else {
      lines.push({
        productId: product.id,
        productName: product.name,
        unitPrice: product.price,
        maxStock: product.stock,
        quantity: 1,
      });
    }
    this.draftLines.set(lines);
  }

  updateLineQty(productId: number, qty: number): void {
    const safeQty = Math.max(1, Number(qty) || 1);
    this.draftLines.set(
      this.draftLines().map((l) => (l.productId === productId ? { ...l, quantity: safeQty } : l))
    );
  }

  removeLine(productId: number): void {
    this.draftLines.set(this.draftLines().filter((l) => l.productId !== productId));
  }

  canSubmitOrder(): boolean {
    return this.newCustomerEmail.trim().includes('@') && this.draftLines().length > 0;
  }

  submitOrder(): void {
    if (!this.canSubmitOrder()) return;
    this.submitting.set(true);
    this.error.set(null);

    this.api
      .createOrder({
        customerEmail: this.newCustomerEmail.trim(),
        notes: this.newNotes.trim() || undefined,
        items: this.draftLines().map((l) => ({
          productId: l.productId,
          productName: l.productName,
          quantity: l.quantity,
          unitPrice: l.unitPrice,
        })),
      })
      .subscribe({
        next: (res) => {
          this.submitting.set(false);
          this.drawerOpen.set(false);
          this.feedback.set(`Pedido #${res.data.id} creado en estado CREADO.`);
          this.loadOrders();
        },
        error: (err) => {
          this.submitting.set(false);
          this.error.set(err?.error?.message || 'Error al crear el pedido.');
        },
      });
  }

  /**
   * Máquina de estados estricta del flujo de Pedidos360.
   * Nunca permite saltar a DESPACHADO sin haber pasado previamente por ACEPTADO (acceptedAt != null).
   */
  nextStatusFor(order: Order): OrderStatus | null {
    switch (order.status) {
      case 'CREADO':
        return 'ACEPTADO';
      case 'ACEPTADO':
        return 'EN_PREPARACION';
      case 'EN_PREPARACION':
        return 'DESPACHADO';
      case 'DESPACHADO':
        return 'ENTREGADO';
      default:
        return null;
    }
  }

  canDispatchSafely(order: Order, nextStatus: OrderStatus): boolean {
    if (nextStatus === 'DESPACHADO') {
      return Boolean(order.acceptedAt);
    }
    return true;
  }

  canCancel(order: Order): boolean {
    return (
      order.status === 'CREADO' ||
      order.status === 'ACEPTADO' ||
      order.status === 'EN_PREPARACION'
    );
  }

  actionLabel(nextStatus: OrderStatus): string {
    switch (nextStatus) {
      case 'ACEPTADO':
        return 'Aceptar (Descontar Stock)';
      case 'EN_PREPARACION':
        return 'Pasar a Preparación';
      case 'DESPACHADO':
        return 'Despachar';
      case 'ENTREGADO':
        return 'Marcar Entregado';
      default:
        return nextStatus;
    }
  }

  transitionTooltip(order: Order, nextStatus: OrderStatus): string {
    if (nextStatus === 'DESPACHADO' && !order.acceptedAt) {
      return 'Bloqueado: no se puede despachar un pedido que no haya pasado por ACEPTADO.';
    }
    return `Avanzar pedido #${order.id} a ${nextStatus}`;
  }

  advanceStatus(order: Order, target: OrderStatus): void {
    if (target === 'DESPACHADO' && !order.acceptedAt) {
      this.error.set(
        `Regla de negocio: el pedido #${order.id} no puede pasar a DESPACHADO sin haber pasado previamente por ACEPTADO.`
      );
      return;
    }

    this.updatingOrderId.set(order.id);
    this.error.set(null);
    this.feedback.set(null);

    this.api.updateOrderStatus(order.id, target).subscribe({
      next: () => {
        this.updatingOrderId.set(null);
        this.feedback.set(`Pedido #${order.id} actualizado a ${target}.`);
        this.loadOrders();
      },
      error: (err) => {
        this.updatingOrderId.set(null);
        this.error.set(
          err?.error?.message || `No se pudo actualizar el pedido #${order.id} a ${target}.`
        );
      },
    });
  }
}
