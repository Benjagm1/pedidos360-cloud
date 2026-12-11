import { Component, input } from '@angular/core';

@Component({
  selector: 'app-kpi-card',
  standalone: true,
  template: `
    <article class="kpi-card" [class.accent]="accent()">
      <div class="kpi-top">
        <span class="kpi-label">{{ label() }}</span>
        @if (badge()) {
          <span class="kpi-badge">{{ badge() }}</span>
        }
      </div>
      <div class="kpi-value tabular-nums">{{ value() ?? '—' }}</div>
      @if (hint()) {
        <p class="kpi-hint">{{ hint() }}</p>
      }
    </article>
  `,
  styles: [
    `
      .kpi-card {
        background-color: var(--bg-surface);
        border: 1px solid var(--border-subtle);
        border-radius: var(--radius-lg);
        padding: var(--space-5);
        box-shadow: var(--shadow-xs);
        display: flex;
        flex-direction: column;
        gap: 6px;
        position: relative;
        transition: border-color var(--duration-fast) var(--ease-standard);

        &:hover {
          border-color: var(--border-strong);
        }

        &.accent {
          border-top: 3px solid var(--accent-primary);
        }
      }

      .kpi-top {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 8px;
      }

      .kpi-label {
        font-size: 11px;
        font-weight: 700;
        text-transform: uppercase;
        letter-spacing: 0.06em;
        color: var(--ink-muted);
      }

      .kpi-badge {
        font-size: 11px;
        font-weight: 600;
        color: var(--accent-primary-hover);
        background-color: var(--accent-primary-soft);
        border: 1px solid var(--accent-primary-border);
        border-radius: var(--radius-pill);
        padding: 1px 7px;
      }

      .kpi-value {
        font-family: var(--font-display);
        font-size: 28px;
        font-weight: 700;
        line-height: 1.1;
        color: var(--ink-primary);
        letter-spacing: -0.02em;
      }

      .kpi-hint {
        margin: 2px 0 0;
        font-size: 12px;
        color: var(--ink-secondary);
      }
    `,
  ],
})
export class KpiCardComponent {
  readonly label = input.required<string>();
  readonly value = input.required<string | number | null>();
  readonly hint = input<string | null>(null);
  readonly badge = input<string | null>(null);
  readonly accent = input<boolean>(false);
}
