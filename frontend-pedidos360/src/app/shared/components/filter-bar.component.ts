import { Component } from '@angular/core';

@Component({
  selector: 'app-filter-bar',
  standalone: true,
  template: `
    <section class="filter-bar" aria-label="Barra de filtros">
      <div class="filter-controls">
        <ng-content select="[filters]"></ng-content>
      </div>
      <div class="filter-actions">
        <ng-content select="[actions]"></ng-content>
      </div>
    </section>
  `,
  styles: [
    `
      .filter-bar {
        display: flex;
        flex-wrap: wrap;
        align-items: flex-end;
        justify-content: space-between;
        gap: var(--space-3);
        padding: var(--space-4);
        margin-bottom: var(--space-4);
        background-color: var(--bg-surface);
        border: 1px solid var(--border-subtle);
        border-radius: var(--radius-lg);
        box-shadow: var(--shadow-xs);
      }

      .filter-controls {
        display: flex;
        flex-wrap: wrap;
        align-items: flex-end;
        gap: var(--space-3);
        flex: 1 1 auto;
      }

      .filter-actions {
        display: flex;
        flex-wrap: wrap;
        align-items: center;
        gap: var(--space-2);
      }
    `,
  ],
})
export class FilterBarComponent {}
