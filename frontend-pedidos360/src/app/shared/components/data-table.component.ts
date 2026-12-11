import { Component, input } from '@angular/core';

@Component({
  selector: 'app-data-table',
  standalone: true,
  template: `
    <div class="table-shell">
      @if (loading()) {
        <div class="table-state" role="status" aria-live="polite">
          <div class="skeleton-row"></div>
          <div class="skeleton-row short"></div>
          <div class="skeleton-row"></div>
          <div class="skeleton-row short"></div>
        </div>
      } @else if (empty()) {
        <div class="table-empty">
          <div class="empty-mark" aria-hidden="true">◎</div>
          <p class="empty-title">{{ emptyTitle() }}</p>
          <p class="empty-desc">{{ emptyDescription() }}</p>
        </div>
      } @else {
        <div class="table-scroll">
          <ng-content></ng-content>
        </div>
      }

      @if (totalCount() !== null && !loading()) {
        <div class="table-footer">
          <span class="tabular-nums">
            Mostrando <strong>{{ totalCount() }}</strong> {{ countLabel() }}
          </span>
        </div>
      }
    </div>
  `,
  styles: [
    `
      .table-shell {
        background-color: var(--bg-surface);
        border: 1px solid var(--border-subtle);
        border-radius: var(--radius-lg);
        box-shadow: var(--shadow-xs);
        overflow: hidden;
      }

      .table-scroll {
        width: 100%;
        overflow-x: auto;
      }

      .table-state {
        padding: var(--space-5);
        display: flex;
        flex-direction: column;
        gap: 12px;
      }

      .skeleton-row {
        height: 18px;
        border-radius: var(--radius-sm);
        background: linear-gradient(90deg, var(--bg-surface-muted) 25%, #e7e0d4 50%, var(--bg-surface-muted) 75%);
        background-size: 200% 100%;
        animation: shimmer 1.4s infinite;

        &.short {
          width: 72%;
        }
      }

      @keyframes shimmer {
        0% {
          background-position: 200% 0;
        }
        100% {
          background-position: -200% 0;
        }
      }

      .table-empty {
        padding: var(--space-10) var(--space-6);
        text-align: center;
      }

      .empty-mark {
        font-size: 24px;
        color: var(--ink-muted);
        margin-bottom: 8px;
      }

      .empty-title {
        margin: 0;
        font-size: 14px;
        font-weight: 700;
        color: var(--ink-primary);
      }

      .empty-desc {
        margin: 4px 0 0;
        font-size: 13px;
        color: var(--ink-muted);
      }

      .table-footer {
        padding: 10px 16px;
        border-top: 1px solid var(--border-subtle);
        background-color: var(--bg-surface-subtle);
        font-size: 12px;
        color: var(--ink-secondary);
        display: flex;
        justify-content: flex-end;
      }
    `,
  ],
})
export class DataTableComponent {
  readonly loading = input<boolean>(false);
  readonly empty = input<boolean>(false);
  readonly emptyTitle = input<string>('Sin registros disponibles');
  readonly emptyDescription = input<string>('Ajusta los filtros o crea un nuevo registro para comenzar.');
  readonly totalCount = input<number | null>(null);
  readonly countLabel = input<string>('registros');
}
