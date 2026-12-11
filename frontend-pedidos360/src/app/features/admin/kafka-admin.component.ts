import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { KafkaConsumerGroup, KafkaTopicDetail } from '../../core/models/api.models';
import { Pedidos360ApiService } from '../../core/services/pedidos360-api.service';
import { DataTableComponent } from '../../shared/components/data-table.component';
import { ModalDrawerComponent } from '../../shared/components/modal-drawer.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';

@Component({
  selector: 'app-kafka-admin',
  standalone: true,
  imports: [FormsModule, DataTableComponent, StatusBadgeComponent, ModalDrawerComponent],
  template: `
    <div class="page-header">
      <div>
        <div class="page-eyebrow">Administración de Streaming · AdminClient</div>
        <h1 class="page-title">Clúster Apache Kafka (3 Brokers)</h1>
        <p class="page-subtitle">
          Inspección y gestión de tópicos, particiones, réplicas, retención y Consumer Groups vía <span class="code-chip">/api/admin/kafka</span>.
        </p>
      </div>
      <div class="page-actions">
        <button type="button" class="btn btn-secondary" (click)="refreshAll()">Actualizar</button>
        <button type="button" class="btn btn-primary" (click)="openCreateTopic()">+ Nuevo Tópico</button>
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
      <button type="button" class="tab-btn" [class.active]="activeTab() === 'topics'" (click)="activeTab.set('topics')">
        Tópicos ({{ topics().length }})
      </button>
      <button type="button" class="tab-btn" [class.active]="activeTab() === 'groups'" (click)="activeTab.set('groups')">
        Consumer Groups ({{ consumerGroups().length }})
      </button>
    </div>

    @if (activeTab() === 'topics') {
      <app-data-table
        [loading]="loading()"
        [empty]="topics().length === 0"
        emptyTitle="Sin tópicos en el clúster Kafka"
        emptyDescription="Crea un tópico o verifica que los 3 brokers Kafka estén activos."
        [totalCount]="topics().length"
        countLabel="tópicos"
      >
        <table class="ops-table">
          <thead>
            <tr>
              <th>Tópico</th>
              <th class="col-num">Particiones</th>
              <th class="col-num">Réplicas</th>
              <th>cleanup.policy</th>
              <th class="col-num">retention.ms</th>
              <th class="col-actions">Acciones</th>
            </tr>
          </thead>
          <tbody>
            @for (t of topics(); track t.name) {
              <tr>
                <td><span class="code-chip">{{ t.name }}</span></td>
                <td class="col-num"><strong>{{ t.partitionsCount }}</strong></td>
                <td class="col-num"><strong>{{ t.replicationFactor }}</strong></td>
                <td><span class="code-chip">{{ t.configs['cleanup.policy'] || 'delete' }}</span></td>
                <td class="col-num font-mono">{{ t.configs['retention.ms'] || 'default' }}</td>
                <td class="col-actions">
                  <div class="action-row">
                    <button type="button" class="btn btn-secondary btn-sm" (click)="openEditTopic(t)">
                      Configurar
                    </button>
                    <button type="button" class="btn btn-danger btn-sm" (click)="deleteTopic(t.name)">
                      Eliminar
                    </button>
                  </div>
                </td>
              </tr>
            }
          </tbody>
        </table>
      </app-data-table>
    }

    @if (activeTab() === 'groups') {
      <app-data-table
        [loading]="loading()"
        [empty]="consumerGroups().length === 0"
        emptyTitle="Sin Consumer Groups activos"
        emptyDescription="Los grupos de ms-pedidos360-report y ms-pedidos360-audit aparecerán cuando estén conectados."
        [totalCount]="consumerGroups().length"
        countLabel="grupos"
      >
        <table class="ops-table">
          <thead>
            <tr>
              <th>Group ID</th>
              <th>Estado</th>
              <th>Coordinador</th>
              <th class="col-num">Miembros</th>
              <th class="col-num">Lag Total</th>
            </tr>
          </thead>
          <tbody>
            @for (g of consumerGroups(); track g.groupId) {
              <tr>
                <td><span class="code-chip">{{ g.groupId }}</span></td>
                <td><app-status-badge [status]="g.state" /></td>
                <td class="font-mono">{{ g.coordinator }}</td>
                <td class="col-num">{{ g.membersCount }}</td>
                <td class="col-num"><strong>{{ totalLag(g) }}</strong></td>
              </tr>
            }
          </tbody>
        </table>
      </app-data-table>
    }

    <!-- Drawer Crear Tópico -->
    <app-modal-drawer
      [open]="drawerMode() === 'create'"
      eyebrow="Kafka AdminClient"
      title="Crear Tópico Kafka"
      (close)="drawerMode.set(null)"
    >
      <div class="field">
        <label class="field-label" for="k-name">Nombre del Tópico *</label>
        <input id="k-name" class="input font-mono" [(ngModel)]="topicName" placeholder="orders.analytics.v2" />
      </div>
      <div class="form-row">
        <div class="field">
          <label class="field-label" for="k-part">Particiones *</label>
          <input id="k-part" type="number" min="1" class="input tabular-nums" [(ngModel)]="topicPartitions" />
        </div>
        <div class="field">
          <label class="field-label" for="k-rf">Factor Réplica *</label>
          <input id="k-rf" type="number" min="1" max="3" class="input tabular-nums" [(ngModel)]="topicReplication" />
        </div>
      </div>
      <div class="field">
        <label class="field-label" for="k-policy">cleanup.policy</label>
        <select id="k-policy" class="select" [(ngModel)]="topicCleanupPolicy">
          <option value="delete">delete</option>
          <option value="compact">compact</option>
          <option value="compact,delete">compact,delete</option>
        </select>
      </div>
      <div class="field">
        <label class="field-label" for="k-ret">retention.ms</label>
        <input id="k-ret" type="number" min="60000" class="input font-mono tabular-nums" [(ngModel)]="topicRetentionMs" />
      </div>
      <ng-container drawer-footer>
        <button type="button" class="btn btn-secondary" (click)="drawerMode.set(null)">Cancelar</button>
        <button type="button" class="btn btn-primary" [disabled]="!topicName.trim()" (click)="submitCreateTopic()">
          Crear Tópico
        </button>
      </ng-container>
    </app-modal-drawer>

    <!-- Drawer Configurar Tópico -->
    <app-modal-drawer
      [open]="drawerMode() === 'edit'"
      eyebrow="IncrementalAlterConfigs"
      [title]="'Configurar ' + editingTopicName()"
      (close)="drawerMode.set(null)"
    >
      <div class="field">
        <label class="field-label" for="ke-part">Particiones (solo aumentar)</label>
        <input id="ke-part" type="number" min="1" class="input tabular-nums" [(ngModel)]="topicPartitions" />
      </div>
      <div class="field">
        <label class="field-label" for="ke-policy">cleanup.policy</label>
        <select id="ke-policy" class="select" [(ngModel)]="topicCleanupPolicy">
          <option value="delete">delete</option>
          <option value="compact">compact</option>
          <option value="compact,delete">compact,delete</option>
        </select>
      </div>
      <div class="field">
        <label class="field-label" for="ke-ret">retention.ms</label>
        <input id="ke-ret" type="number" min="60000" class="input font-mono tabular-nums" [(ngModel)]="topicRetentionMs" />
      </div>
      <ng-container drawer-footer>
        <button type="button" class="btn btn-secondary" (click)="drawerMode.set(null)">Cancelar</button>
        <button type="button" class="btn btn-primary" (click)="submitUpdateTopic()">
          Aplicar Cambios
        </button>
      </ng-container>
    </app-modal-drawer>
  `,
  styles: [
    `
      .action-row {
        display: inline-flex;
        gap: 6px;
      }

      .form-row {
        display: grid;
        grid-template-columns: 1fr 1fr;
        gap: var(--space-3);
      }
    `,
  ],
})
export class KafkaAdminComponent implements OnInit {
  private readonly api = inject(Pedidos360ApiService);

  readonly activeTab = signal<'topics' | 'groups'>('topics');
  readonly drawerMode = signal<'create' | 'edit' | null>(null);
  readonly editingTopicName = signal<string>('');
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly feedback = signal<string | null>(null);

  readonly topics = signal<KafkaTopicDetail[]>([]);
  readonly consumerGroups = signal<KafkaConsumerGroup[]>([]);

  topicName = '';
  topicPartitions = 3;
  topicReplication = 3;
  topicCleanupPolicy = 'delete';
  topicRetentionMs = 604800000;

  ngOnInit(): void {
    this.refreshAll();
  }

  refreshAll(): void {
    this.loading.set(true);
    this.error.set(null);

    this.api.getKafkaTopics().subscribe({
      next: (res) => {
        this.topics.set(res.data ?? []);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err?.error?.message || 'Error al consultar tópicos Kafka.');
        this.loading.set(false);
      },
    });

    this.api.getKafkaConsumerGroups().subscribe({
      next: (res) => this.consumerGroups.set(res.data ?? []),
      error: () => {},
    });
  }

  totalLag(group: KafkaConsumerGroup): number {
    return (group.offsets ?? []).reduce((acc, o) => acc + (o.lag ?? 0), 0);
  }

  openCreateTopic(): void {
    this.topicName = '';
    this.topicPartitions = 3;
    this.topicReplication = 3;
    this.topicCleanupPolicy = 'delete';
    this.topicRetentionMs = 604800000;
    this.drawerMode.set('create');
  }

  openEditTopic(topic: KafkaTopicDetail): void {
    this.editingTopicName.set(topic.name);
    this.topicPartitions = topic.partitionsCount;
    this.topicCleanupPolicy = topic.configs['cleanup.policy'] || 'delete';
    this.topicRetentionMs = Number(topic.configs['retention.ms'] || 604800000);
    this.drawerMode.set('edit');
  }

  submitCreateTopic(): void {
    this.api
      .createKafkaTopic({
        name: this.topicName.trim(),
        partitions: Number(this.topicPartitions),
        replicationFactor: Number(this.topicReplication),
        cleanupPolicy: this.topicCleanupPolicy,
        retentionMs: Number(this.topicRetentionMs),
      })
      .subscribe({
        next: (res) => {
          this.drawerMode.set(null);
          this.feedback.set(res.message);
          this.refreshAll();
        },
        error: (err) => this.error.set(err?.error?.message || 'Error al crear tópico.'),
      });
  }

  submitUpdateTopic(): void {
    this.api
      .updateKafkaTopicConfig(this.editingTopicName(), {
        partitions: Number(this.topicPartitions),
        cleanupPolicy: this.topicCleanupPolicy,
        retentionMs: Number(this.topicRetentionMs),
      })
      .subscribe({
        next: (res) => {
          this.drawerMode.set(null);
          this.feedback.set(res.message);
          this.refreshAll();
        },
        error: (err) => this.error.set(err?.error?.message || 'Error al actualizar tópico.'),
      });
  }

  deleteTopic(name: string): void {
    this.api.deleteKafkaTopic(name).subscribe({
      next: (res) => {
        this.feedback.set(res.message);
        this.refreshAll();
      },
      error: (err) => this.error.set(err?.error?.message || 'Error al eliminar tópico.'),
    });
  }
}
