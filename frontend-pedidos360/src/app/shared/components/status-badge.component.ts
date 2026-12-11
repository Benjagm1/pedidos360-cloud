import { Component, computed, input } from '@angular/core';

export type BadgeVariant =
  | 'CREADO'
  | 'ACEPTADO'
  | 'EN_PREPARACION'
  | 'EN_PREPARACIÓN'
  | 'DESPACHADO'
  | 'ENTREGADO'
  | 'CANCELADO'
  | 'success'
  | 'warning'
  | 'danger'
  | 'info'
  | 'neutral';

@Component({
  selector: 'app-status-badge',
  standalone: true,
  template: `
    <span class="status-badge" [class]="toneClass()">
      <span class="dot" aria-hidden="true"></span>
      <span>{{ displayLabel() }}</span>
    </span>
  `,
  styles: [
    `
      .status-badge {
        display: inline-flex;
        align-items: center;
        gap: 6px;
        padding: 3px 9px;
        border-radius: var(--radius-pill);
        border: 1px solid transparent;
        font-size: 11.5px;
        font-weight: 650;
        letter-spacing: 0.02em;
        line-height: 1.3;
        white-space: nowrap;
      }

      .dot {
        width: 6px;
        height: 6px;
        border-radius: 50%;
        background-color: currentColor;
        flex-shrink: 0;
      }

      .tone-created {
        background: var(--status-created-bg);
        color: var(--status-created-text);
        border-color: var(--status-created-border);
      }

      .tone-accepted {
        background: var(--status-accepted-bg);
        color: var(--status-accepted-text);
        border-color: var(--status-accepted-border);
      }

      .tone-preparing {
        background: var(--status-preparing-bg);
        color: var(--status-preparing-text);
        border-color: var(--status-preparing-border);
      }

      .tone-dispatched {
        background: var(--status-dispatched-bg);
        color: var(--status-dispatched-text);
        border-color: var(--status-dispatched-border);
      }

      .tone-delivered {
        background: var(--status-delivered-bg);
        color: var(--status-delivered-text);
        border-color: var(--status-delivered-border);
      }

      .tone-cancelled {
        background: var(--status-cancelled-bg);
        color: var(--status-cancelled-text);
        border-color: var(--status-cancelled-border);
      }

      .tone-neutral {
        background: var(--status-neutral-bg);
        color: var(--status-neutral-text);
        border-color: var(--status-neutral-border);
      }
    `,
  ],
})
export class StatusBadgeComponent {
  readonly status = input.required<string>();
  readonly label = input<string | null>(null);

  readonly displayLabel = computed(() => {
    const custom = this.label();
    if (custom) return custom;
    const raw = this.status();
    if (raw === 'EN_PREPARACION') return 'EN_PREPARACIÓN';
    return raw;
  });

  readonly toneClass = computed(() => {
    const s = this.status().toUpperCase();
    switch (s) {
      case 'CREADO':
      case 'INFO':
        return 'tone-created';
      case 'ACEPTADO':
      case 'WARNING':
        return 'tone-accepted';
      case 'EN_PREPARACION':
      case 'EN_PREPARACIÓN':
        return 'tone-preparing';
      case 'DESPACHADO':
        return 'tone-dispatched';
      case 'ENTREGADO':
      case 'SUCCESS':
      case 'ACTIVO':
      case 'STABLE':
        return 'tone-delivered';
      case 'CANCELADO':
      case 'DANGER':
      case 'INACTIVO':
        return 'tone-cancelled';
      default:
        return 'tone-neutral';
    }
  });
}
