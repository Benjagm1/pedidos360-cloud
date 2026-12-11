import { Component, HostListener, input, output } from '@angular/core';

@Component({
  selector: 'app-modal-drawer',
  standalone: true,
  template: `
    @if (open()) {
      <div class="drawer-backdrop" (click)="close.emit()" aria-hidden="true"></div>
      <aside
        class="drawer-panel"
        role="dialog"
        aria-modal="true"
        [attr.aria-label]="title()"
      >
        <header class="drawer-header">
          <div>
            @if (eyebrow()) {
              <div class="drawer-eyebrow">{{ eyebrow() }}</div>
            }
            <h2 class="drawer-title">{{ title() }}</h2>
          </div>
          <button
            type="button"
            class="btn btn-ghost btn-sm"
            (click)="close.emit()"
            aria-label="Cerrar panel"
          >
            ✕
          </button>
        </header>

        <div class="drawer-body">
          <ng-content></ng-content>
        </div>

        <footer class="drawer-footer">
          <ng-content select="[drawer-footer]"></ng-content>
        </footer>
      </aside>
    }
  `,
  styles: [
    `
      .drawer-backdrop {
        position: fixed;
        inset: 0;
        background-color: rgba(27, 23, 20, 0.48);
        z-index: 40;
      }

      .drawer-panel {
        position: fixed;
        top: 0;
        right: 0;
        bottom: 0;
        width: min(520px, 100vw);
        background-color: var(--bg-surface);
        border-left: 1px solid var(--border-subtle);
        box-shadow: var(--shadow-drawer);
        z-index: 50;
        display: flex;
        flex-direction: column;
        animation: slideIn var(--duration-normal) var(--ease-standard);
      }

      @keyframes slideIn {
        from {
          transform: translateX(28px);
          opacity: 0.6;
        }
        to {
          transform: translateX(0);
          opacity: 1;
        }
      }

      .drawer-header {
        display: flex;
        align-items: flex-start;
        justify-content: space-between;
        gap: var(--space-3);
        padding: var(--space-5) var(--space-6);
        border-bottom: 1px solid var(--border-subtle);
        background-color: var(--bg-surface-subtle);
      }

      .drawer-eyebrow {
        font-size: 11px;
        font-weight: 700;
        letter-spacing: 0.07em;
        text-transform: uppercase;
        color: var(--accent-primary);
        margin-bottom: 3px;
      }

      .drawer-title {
        font-family: var(--font-display);
        font-size: 20px;
        font-weight: 700;
        color: var(--ink-primary);
      }

      .drawer-body {
        flex: 1 1 auto;
        overflow-y: auto;
        padding: var(--space-6);
        display: flex;
        flex-direction: column;
        gap: var(--space-4);
      }

      .drawer-footer {
        display: flex;
        align-items: center;
        justify-content: flex-end;
        gap: var(--space-2);
        padding: var(--space-4) var(--space-6);
        border-top: 1px solid var(--border-subtle);
        background-color: var(--bg-surface-subtle);

        &:empty {
          display: none;
        }
      }
    `,
  ],
})
export class ModalDrawerComponent {
  readonly open = input<boolean>(false);
  readonly title = input.required<string>();
  readonly eyebrow = input<string | null>(null);
  readonly close = output<void>();

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.open()) {
      this.close.emit();
    }
  }
}
