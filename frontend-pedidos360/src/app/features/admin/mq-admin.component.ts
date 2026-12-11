import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  RabbitBindingInfo,
  RabbitExchangeInfo,
  RabbitQueueInfo,
} from '../../core/models/api.models';
import { Pedidos360ApiService } from '../../core/services/pedidos360-api.service';
import { DataTableComponent } from '../../shared/components/data-table.component';
import { ModalDrawerComponent } from '../../shared/components/modal-drawer.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';

@Component({
  selector: 'app-mq-admin',
  standalone: true,
  imports: [FormsModule, DataTableComponent, StatusBadgeComponent, ModalDrawerComponent],
  template: `
    <div class="page-header">
      <div>
        <div class="page-eyebrow">Administración de Mensajería · AmqpAdmin</div>
        <h1 class="page-title">Clúster RabbitMQ (2 Nodos HA)</h1>
        <p class="page-subtitle">
          Gestión programática de colas, DLQs, exchanges y bindings vía <span class="code-chip">/api/admin/mq</span>.
        </p>
      </div>
      <div class="page-actions">
        <button type="button" class="btn btn-secondary" (click)="refreshAll()">Actualizar</button>
        @if (activeTab() === 'queues') {
          <button type="button" class="btn btn-primary" (click)="drawerMode.set('queue')">+ Nueva Cola</button>
        } @else if (activeTab() === 'exchanges') {
          <button type="button" class="btn btn-primary" (click)="drawerMode.set('exchange')">+ Nuevo Exchange</button>
        } @else {
          <button type="button" class="btn btn-primary" (click)="drawerMode.set('binding')">+ Nuevo Binding</button>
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

    <div class="tabs" role="tablist">
      <button type="button" class="tab-btn" [class.active]="activeTab() === 'queues'" (click)="activeTab.set('queues')">
        Colas ({{ queues().length }})
      </button>
      <button type="button" class="tab-btn" [class.active]="activeTab() === 'exchanges'" (click)="activeTab.set('exchanges')">
        Exchanges ({{ exchanges().length }})
      </button>
      <button type="button" class="tab-btn" [class.active]="activeTab() === 'bindings'" (click)="activeTab.set('bindings')">
        Bindings ({{ bindings().length }})
      </button>
    </div>

    @if (activeTab() === 'queues') {
      <app-data-table
        [loading]="loading()"
        [empty]="queues().length === 0"
        emptyTitle="Sin colas reportadas"
        emptyDescription="Verifica la conectividad del clúster RabbitMQ o crea una nueva cola."
        [totalCount]="queues().length"
        countLabel="colas"
      >
        <table class="ops-table">
          <thead>
            <tr>
              <th>Cola</th>
              <th>DLQ Vinculada</th>
              <th class="col-num">Mensajes</th>
              <th class="col-num">Consumidores</th>
              <th>Durable</th>
              <th class="col-actions">Acciones</th>
            </tr>
          </thead>
          <tbody>
            @for (q of queues(); track q.name) {
              <tr>
                <td><span class="code-chip">{{ q.name }}</span></td>
                <td>
                  @if (q.dlqName) {
                    <span class="code-chip">{{ q.dlqName }}</span>
                  } @else {
                    <span>—</span>
                  }
                </td>
                <td class="col-num"><strong>{{ q.messages }}</strong></td>
                <td class="col-num">{{ q.consumers }}</td>
                <td><app-status-badge [status]="q.durable ? 'SUCCESS' : 'WARNING'" [label]="q.durable ? 'Durable' : 'Temporal'" /></td>
                <td class="col-actions">
                  <button type="button" class="btn btn-danger btn-sm" (click)="deleteQueue(q.name)">
                    Eliminar
                  </button>
                </td>
              </tr>
            }
          </tbody>
        </table>
      </app-data-table>
    }

    @if (activeTab() === 'exchanges') {
      <app-data-table
        [loading]="loading()"
        [empty]="exchanges().length === 0"
        emptyTitle="Sin exchanges personalizados"
        emptyDescription="Declara exchanges direct o topic para enrutar comandos."
        [totalCount]="exchanges().length"
        countLabel="exchanges"
      >
        <table class="ops-table">
          <thead>
            <tr>
              <th>Nombre</th>
              <th>Tipo</th>
              <th>Durable</th>
              <th class="col-actions">Acciones</th>
            </tr>
          </thead>
          <tbody>
            @for (ex of exchanges(); track ex.name) {
              <tr>
                <td><span class="code-chip">{{ ex.name }}</span></td>
                <td><app-status-badge status="INFO" [label]="ex.type" /></td>
                <td><app-status-badge [status]="ex.durable ? 'SUCCESS' : 'WARNING'" [label]="ex.durable ? 'Sí' : 'No'" /></td>
                <td class="col-actions">
                  <button type="button" class="btn btn-danger btn-sm" (click)="deleteExchange(ex.name)">
                    Eliminar
                  </button>
                </td>
              </tr>
            }
          </tbody>
        </table>
      </app-data-table>
    }

    @if (activeTab() === 'bindings') {
      <app-data-table
        [loading]="loading()"
        [empty]="bindings().length === 0"
        emptyTitle="Sin bindings declarados"
        emptyDescription="Enlaza un exchange con una cola mediante una routing key."
        [totalCount]="bindings().length"
        countLabel="bindings"
      >
        <table class="ops-table">
          <thead>
            <tr>
              <th>Exchange Origen</th>
              <th>Cola Destino</th>
              <th>Routing Key</th>
              <th class="col-actions">Acciones</th>
            </tr>
          </thead>
          <tbody>
            @for (b of bindings(); track b.sourceExchange + b.destinationQueue + b.routingKey) {
              <tr>
                <td><span class="code-chip">{{ b.sourceExchange }}</span></td>
                <td><span class="code-chip">{{ b.destinationQueue }}</span></td>
                <td><span class="code-chip">{{ b.routingKey }}</span></td>
                <td class="col-actions">
                  <button type="button" class="btn btn-danger btn-sm" (click)="deleteBinding(b)">
                    Remover
                  </button>
                </td>
              </tr>
            }
          </tbody>
        </table>
      </app-data-table>
    }

    <!-- Drawer Crear Cola -->
    <app-modal-drawer
      [open]="drawerMode() === 'queue'"
      eyebrow="AmqpAdmin"
      title="Crear Cola RabbitMQ"
      (close)="drawerMode.set(null)"
    >
      <div class="field">
        <label class="field-label" for="mq-qname">Nombre de la Cola *</label>
        <input id="mq-qname" class="input font-mono" [(ngModel)]="qName" placeholder="q.cmd.sms" />
      </div>
      <div class="field">
        <label class="field-label" for="mq-qex">Exchange Principal</label>
        <input id="mq-qex" class="input font-mono" [(ngModel)]="qExchange" placeholder="cmd.direct" />
      </div>
      <div class="field">
        <label class="field-label" for="mq-qrk">Routing Key</label>
        <input id="mq-qrk" class="input font-mono" [(ngModel)]="qRoutingKey" placeholder="sms.send" />
      </div>
      <label class="checkbox-row">
        <input type="checkbox" [(ngModel)]="qCreateDlq" />
        <span>Asociar Dead Letter Queue (.dlq) automáticamente en cmd.dead.dlx</span>
      </label>
      <ng-container drawer-footer>
        <button type="button" class="btn btn-secondary" (click)="drawerMode.set(null)">Cancelar</button>
        <button type="button" class="btn btn-primary" [disabled]="!qName.trim()" (click)="submitQueue()">
          Crear Cola
        </button>
      </ng-container>
    </app-modal-drawer>

    <!-- Drawer Crear Exchange -->
    <app-modal-drawer
      [open]="drawerMode() === 'exchange'"
      eyebrow="AmqpAdmin"
      title="Crear Exchange RabbitMQ"
      (close)="drawerMode.set(null)"
    >
      <div class="field">
        <label class="field-label" for="mq-exname">Nombre *</label>
        <input id="mq-exname" class="input font-mono" [(ngModel)]="exName" placeholder="cmd.custom.topic" />
      </div>
      <div class="field">
        <label class="field-label" for="mq-extype">Tipo *</label>
        <select id="mq-extype" class="select" [(ngModel)]="exType">
          <option value="direct">direct</option>
          <option value="topic">topic</option>
        </select>
      </div>
      <ng-container drawer-footer>
        <button type="button" class="btn btn-secondary" (click)="drawerMode.set(null)">Cancelar</button>
        <button type="button" class="btn btn-primary" [disabled]="!exName.trim()" (click)="submitExchange()">
          Crear Exchange
        </button>
      </ng-container>
    </app-modal-drawer>

    <!-- Drawer Crear Binding -->
    <app-modal-drawer
      [open]="drawerMode() === 'binding'"
      eyebrow="AmqpAdmin"
      title="Crear Binding RabbitMQ"
      (close)="drawerMode.set(null)"
    >
      <div class="field">
        <label class="field-label" for="mq-bex">Exchange *</label>
        <input id="mq-bex" class="input font-mono" [(ngModel)]="bExchange" placeholder="cmd.topic" />
      </div>
      <div class="field">
        <label class="field-label" for="mq-bq">Cola *</label>
        <input id="mq-bq" class="input font-mono" [(ngModel)]="bQueue" placeholder="q.cmd.email" />
      </div>
      <div class="field">
        <label class="field-label" for="mq-brk">Routing Key *</label>
        <input id="mq-brk" class="input font-mono" [(ngModel)]="bRoutingKey" placeholder="email.vip.*" />
      </div>
      <ng-container drawer-footer>
        <button type="button" class="btn btn-secondary" (click)="drawerMode.set(null)">Cancelar</button>
        <button
          type="button"
          class="btn btn-primary"
          [disabled]="!bExchange.trim() || !bQueue.trim() || !bRoutingKey.trim()"
          (click)="submitBinding()"
        >
          Crear Binding
        </button>
      </ng-container>
    </app-modal-drawer>
  `,
  styles: [
    `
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
export class MqAdminComponent implements OnInit {
  private readonly api = inject(Pedidos360ApiService);

  readonly activeTab = signal<'queues' | 'exchanges' | 'bindings'>('queues');
  readonly drawerMode = signal<'queue' | 'exchange' | 'binding' | null>(null);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly feedback = signal<string | null>(null);

  readonly queues = signal<RabbitQueueInfo[]>([]);
  readonly exchanges = signal<RabbitExchangeInfo[]>([]);
  readonly bindings = signal<RabbitBindingInfo[]>([]);

  qName = '';
  qExchange = 'cmd.direct';
  qRoutingKey = '';
  qCreateDlq = true;

  exName = '';
  exType = 'direct';

  bExchange = 'cmd.direct';
  bQueue = '';
  bRoutingKey = '';

  ngOnInit(): void {
    this.refreshAll();
  }

  refreshAll(): void {
    this.loading.set(true);
    this.error.set(null);

    this.api.getMqQueues().subscribe({
      next: (res) => {
        this.queues.set(res.data ?? []);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err?.error?.message || 'Error al consultar colas RabbitMQ.');
        this.loading.set(false);
      },
    });

    this.api.getMqExchanges().subscribe({
      next: (res) => this.exchanges.set(res.data ?? []),
      error: () => {},
    });

    this.api.getMqBindings().subscribe({
      next: (res) => this.bindings.set(res.data ?? []),
      error: () => {},
    });
  }

  submitQueue(): void {
    this.api
      .createMqQueue({
        queueName: this.qName.trim(),
        createDlq: this.qCreateDlq,
        exchangeName: this.qExchange.trim() || undefined,
        routingKey: this.qRoutingKey.trim() || undefined,
      })
      .subscribe({
        next: (res) => {
          this.drawerMode.set(null);
          this.qName = '';
          this.qRoutingKey = '';
          this.feedback.set(res.message);
          this.refreshAll();
        },
        error: (err) => this.error.set(err?.error?.message || 'Error al crear cola.'),
      });
  }

  deleteQueue(name: string): void {
    this.api.deleteMqQueue(name, false).subscribe({
      next: (res) => {
        this.feedback.set(res.message);
        this.refreshAll();
      },
      error: (err) => this.error.set(err?.error?.message || 'Error al eliminar cola.'),
    });
  }

  submitExchange(): void {
    this.api
      .createMqExchange({ name: this.exName.trim(), type: this.exType, durable: true })
      .subscribe({
        next: (res) => {
          this.drawerMode.set(null);
          this.exName = '';
          this.feedback.set(res.message);
          this.refreshAll();
        },
        error: (err) => this.error.set(err?.error?.message || 'Error al crear exchange.'),
      });
  }

  deleteExchange(name: string): void {
    this.api.deleteMqExchange(name).subscribe({
      next: (res) => {
        this.feedback.set(res.message);
        this.refreshAll();
      },
      error: (err) => this.error.set(err?.error?.message || 'Error al eliminar exchange.'),
    });
  }

  submitBinding(): void {
    this.api
      .createMqBinding({
        exchangeName: this.bExchange.trim(),
        queueName: this.bQueue.trim(),
        routingKey: this.bRoutingKey.trim(),
      })
      .subscribe({
        next: (res) => {
          this.drawerMode.set(null);
          this.bQueue = '';
          this.bRoutingKey = '';
          this.feedback.set(res.message);
          this.refreshAll();
        },
        error: (err) => this.error.set(err?.error?.message || 'Error al crear binding.'),
      });
  }

  deleteBinding(binding: RabbitBindingInfo): void {
    this.api
      .deleteMqBinding({
        exchangeName: binding.sourceExchange,
        queueName: binding.destinationQueue,
        routingKey: binding.routingKey,
      })
      .subscribe({
        next: (res) => {
          this.feedback.set(res.message);
          this.refreshAll();
        },
        error: (err) => this.error.set(err?.error?.message || 'Error al eliminar binding.'),
      });
  }
}
