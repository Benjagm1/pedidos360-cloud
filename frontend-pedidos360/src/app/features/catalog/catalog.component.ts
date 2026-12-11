import { CurrencyPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../core/auth/auth.service';
import { Product } from '../../core/models/api.models';
import { Pedidos360ApiService } from '../../core/services/pedidos360-api.service';
import { DataTableComponent } from '../../shared/components/data-table.component';
import { FilterBarComponent } from '../../shared/components/filter-bar.component';
import { ModalDrawerComponent } from '../../shared/components/modal-drawer.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';

@Component({
  selector: 'app-catalog',
  standalone: true,
  imports: [
    FormsModule,
    CurrencyPipe,
    FilterBarComponent,
    DataTableComponent,
    StatusBadgeComponent,
    ModalDrawerComponent,
  ],
  template: `
    <div class="page-header">
      <div>
        <div class="page-eyebrow">Inventario de Obrador</div>
        <h1 class="page-title">Catálogo de Productos</h1>
        <p class="page-subtitle">
          Precios y disponibilidad sincronizados con AWS RDS PostgreSQL (<span class="code-chip">pedidos_catalog</span>).
        </p>
      </div>
      <div class="page-actions">
        <button type="button" class="btn btn-secondary" (click)="loadProducts()">Actualizar</button>
        @if (canEdit()) {
          <button type="button" class="btn btn-primary" (click)="openCreate()">
            + Nuevo Producto
          </button>
        }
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
        <div class="field search-field">
          <label class="field-label" for="catalog-search">Buscar producto</label>
          <input
            id="catalog-search"
            type="search"
            class="input"
            placeholder="Croissant, Masa madre, Espresso…"
            [(ngModel)]="searchTerm"
          />
        </div>
        <div class="field">
          <label class="field-label" for="catalog-active">Visibilidad</label>
          <select id="catalog-active" class="select" [(ngModel)]="onlyActive" (ngModelChange)="loadProducts()">
            <option [ngValue]="false">Todos los productos</option>
            <option [ngValue]="true">Solo activos</option>
          </select>
        </div>
      </ng-container>
    </app-filter-bar>

    <app-data-table
      [loading]="loading()"
      [empty]="filteredProducts().length === 0"
      emptyTitle="Sin productos en el catálogo"
      emptyDescription="Agrega productos de panadería o cafetería para habilitar nuevos pedidos."
      [totalCount]="filteredProducts().length"
      countLabel="productos"
    >
      <table class="ops-table">
        <thead>
          <tr>
            <th>ID</th>
            <th>Producto</th>
            <th class="col-num">Precio</th>
            <th class="col-num">Stock</th>
            <th>Estado</th>
            @if (canEdit()) {
              <th class="col-actions">Acciones</th>
            }
          </tr>
        </thead>
        <tbody>
          @for (prod of filteredProducts(); track prod.id) {
            <tr>
              <td class="font-mono tabular-nums">#{{ prod.id }}</td>
              <td>
                <div class="prod-name">{{ prod.name }}</div>
                @if (prod.description) {
                  <div class="prod-desc">{{ prod.description }}</div>
                }
              </td>
              <td class="col-num">
                <strong>{{ prod.price | currency : 'CLP' : 'symbol-narrow' : '1.0-0' }}</strong>
              </td>
              <td class="col-num">
                <span class="stock-num tabular-nums" [class.low]="prod.stock <= 10">
                  {{ prod.stock }} u.
                </span>
              </td>
              <td>
                <app-status-badge
                  [status]="prod.active ? 'ACTIVO' : 'INACTIVO'"
                  [label]="prod.active ? 'Activo' : 'Inactivo'"
                />
              </td>
              @if (canEdit()) {
                <td class="col-actions">
                  <button type="button" class="btn btn-secondary btn-sm" (click)="openEdit(prod)">
                    Editar precio / stock
                  </button>
                </td>
              }
            </tr>
          }
        </tbody>
      </table>
    </app-data-table>

    <app-modal-drawer
      [open]="drawerOpen()"
      [eyebrow]="editingId() ? 'Actualizar Inventario' : 'Nuevo Ítem'"
      [title]="editingId() ? 'Editar Producto #' + editingId() : 'Crear Producto'"
      (close)="drawerOpen.set(false)"
    >
      <div class="field">
        <label class="field-label" for="prod-name">Nombre *</label>
        <input id="prod-name" class="input" [(ngModel)]="formName" placeholder="Pan de Masa Madre 750g" />
      </div>

      <div class="field">
        <label class="field-label" for="prod-desc">Descripción</label>
        <textarea id="prod-desc" class="textarea" [(ngModel)]="formDescription" placeholder="Fermentación 24h en frío"></textarea>
      </div>

      <div class="form-row">
        <div class="field">
          <label class="field-label" for="prod-price">Precio Unitario *</label>
          <input id="prod-price" type="number" min="1" step="1" class="input tabular-nums" [(ngModel)]="formPrice" />
        </div>
        <div class="field">
          <label class="field-label" for="prod-stock">Stock Disponible *</label>
          <input id="prod-stock" type="number" min="0" step="1" class="input tabular-nums" [(ngModel)]="formStock" />
        </div>
      </div>

      <label class="checkbox-row">
        <input type="checkbox" [(ngModel)]="formActive" />
        <span>Producto activo y disponible para pedidos</span>
      </label>

      <ng-container drawer-footer>
        <button type="button" class="btn btn-secondary" (click)="drawerOpen.set(false)">
          Cancelar
        </button>
        <button
          type="button"
          class="btn btn-primary"
          [disabled]="saving() || !formName.trim() || formPrice <= 0 || formStock < 0"
          (click)="saveProduct()"
        >
          {{ saving() ? 'Guardando…' : 'Guardar Producto' }}
        </button>
      </ng-container>
    </app-modal-drawer>
  `,
  styles: [
    `
      .search-field {
        min-width: 240px;
        flex: 1 1 240px;
      }

      .prod-name {
        font-weight: 600;
        color: var(--ink-primary);
      }

      .prod-desc {
        font-size: 12px;
        color: var(--ink-muted);
      }

      .stock-num {
        font-weight: 700;
        color: var(--ink-primary);

        &.low {
          color: var(--status-cancelled-text);
        }
      }

      .form-row {
        display: grid;
        grid-template-columns: 1fr 1fr;
        gap: var(--space-3);
      }

      .checkbox-row {
        display: flex;
        align-items: center;
        gap: 8px;
        font-size: 13px;
        color: var(--ink-secondary);
        cursor: pointer;
      }
    `,
  ],
})
export class CatalogComponent implements OnInit {
  readonly auth = inject(AuthService);
  private readonly api = inject(Pedidos360ApiService);

  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly drawerOpen = signal(false);
  readonly editingId = signal<number | null>(null);
  readonly products = signal<Product[]>([]);
  readonly error = signal<string | null>(null);
  readonly feedback = signal<string | null>(null);

  searchTerm = '';
  onlyActive = false;

  formName = '';
  formDescription = '';
  formPrice = 0;
  formStock = 0;
  formActive = true;

  readonly canEdit = computed(() => this.auth.hasAnyRole(['Admin', 'Operator']));

  readonly filteredProducts = computed(() => {
    const q = this.searchTerm.trim().toLowerCase();
    if (!q) return this.products();
    return this.products().filter(
      (p) =>
        p.name.toLowerCase().includes(q) || (p.description ?? '').toLowerCase().includes(q)
    );
  });

  ngOnInit(): void {
    this.loadProducts();
  }

  loadProducts(): void {
    this.loading.set(true);
    this.error.set(null);

    this.api.getProducts(this.onlyActive).subscribe({
      next: (res) => {
        this.products.set(res.data ?? []);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err?.error?.message || 'Error al consultar /api/catalog/products.');
        this.loading.set(false);
      },
    });
  }

  openCreate(): void {
    this.editingId.set(null);
    this.formName = '';
    this.formDescription = '';
    this.formPrice = 1000;
    this.formStock = 20;
    this.formActive = true;
    this.drawerOpen.set(true);
  }

  openEdit(product: Product): void {
    this.editingId.set(product.id);
    this.formName = product.name;
    this.formDescription = product.description ?? '';
    this.formPrice = product.price;
    this.formStock = product.stock;
    this.formActive = product.active;
    this.drawerOpen.set(true);
  }

  saveProduct(): void {
    this.saving.set(true);
    this.error.set(null);
    this.feedback.set(null);

    const id = this.editingId();
    const payload = {
      name: this.formName.trim(),
      description: this.formDescription.trim(),
      price: Number(this.formPrice),
      stock: Number(this.formStock),
      active: this.formActive,
    };

    const obs = id ? this.api.updateProduct(id, payload) : this.api.createProduct(payload);
    obs.subscribe({
      next: (res) => {
        this.saving.set(false);
        this.drawerOpen.set(false);
        this.feedback.set(
          id ? `Producto #${res.data.id} actualizado.` : `Producto #${res.data.id} creado.`
        );
        this.loadProducts();
      },
      error: (err) => {
        this.saving.set(false);
        this.error.set(err?.error?.message || 'No se pudo guardar el producto.');
      },
    });
  }
}
