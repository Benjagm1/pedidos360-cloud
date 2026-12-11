import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { environment } from '../../../environments/environment';
import { AuthService } from '../../core/auth/auth.service';
import { AppRole } from '../../core/models/api.models';

interface NavItem {
  label: string;
  route: string;
  section: 'Operación' | 'Gobierno & Cloud';
  glyph: string;
  roles: AppRole[];
}

const NAV_ITEMS: NavItem[] = [
  {
    label: 'Panel Operativo',
    route: '/dashboard',
    section: 'Operación',
    glyph: '◫',
    roles: ['Admin', 'Operator', 'Customer', 'Auditor'],
  },
  {
    label: 'Pedidos y Despacho',
    route: '/orders',
    section: 'Operación',
    glyph: '▤',
    roles: ['Admin', 'Operator', 'Customer'],
  },
  {
    label: 'Catálogo e Inventario',
    route: '/catalog',
    section: 'Operación',
    glyph: '◧',
    roles: ['Admin', 'Operator', 'Customer'],
  },
  {
    label: 'Reportes y KPIs',
    route: '/report',
    section: 'Gobierno & Cloud',
    glyph: '◔',
    roles: ['Admin'],
  },
  {
    label: 'Auditoría Inmutable',
    route: '/audit',
    section: 'Gobierno & Cloud',
    glyph: '⛨',
    roles: ['Admin', 'Auditor'],
  },
  {
    label: 'Admin RabbitMQ',
    route: '/admin/mq',
    section: 'Gobierno & Cloud',
    glyph: '⇄',
    roles: ['Admin'],
  },
  {
    label: 'Admin Apache Kafka',
    route: '/admin/kafka',
    section: 'Gobierno & Cloud',
    glyph: '≋',
    roles: ['Admin'],
  },
];

@Component({
  selector: 'app-shell',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <div class="shell-layout">
      @if (mobileMenuOpen()) {
        <div class="mobile-backdrop" (click)="mobileMenuOpen.set(false)" aria-hidden="true"></div>
      }

      <aside class="sidebar" [class.open]="mobileMenuOpen()" aria-label="Navegación principal">
        <div class="brand-block">
          <div class="brand-mark" aria-hidden="true">P3</div>
          <div>
            <div class="brand-name">Pedidos360</div>
            <div class="brand-sub">Obrador & Despacho PyME</div>
          </div>
        </div>

        <nav class="nav-scroll">
          @if (operationNav().length > 0) {
            <div class="nav-group">
              <div class="nav-group-label">Operación</div>
              @for (item of operationNav(); track item.route) {
                <a
                  class="nav-link"
                  [routerLink]="item.route"
                  routerLinkActive="active"
                  (click)="mobileMenuOpen.set(false)"
                >
                  <span class="nav-glyph" aria-hidden="true">{{ item.glyph }}</span>
                  <span>{{ item.label }}</span>
                </a>
              }
            </div>
          }

          @if (governanceNav().length > 0) {
            <div class="nav-group">
              <div class="nav-group-label">Gobierno & Cloud</div>
              @for (item of governanceNav(); track item.route) {
                <a
                  class="nav-link"
                  [routerLink]="item.route"
                  routerLinkActive="active"
                  (click)="mobileMenuOpen.set(false)"
                >
                  <span class="nav-glyph" aria-hidden="true">{{ item.glyph }}</span>
                  <span>{{ item.label }}</span>
                </a>
              }
            </div>
          }
        </nav>

        <div class="sidebar-footer">
          <div class="env-pill">
            <span class="env-dot" aria-hidden="true"></span>
            <span class="font-mono">{{ envLabel }}</span>
          </div>
          <div class="api-target font-mono" [title]="apiBaseUrl">{{ apiBaseUrl }}</div>
        </div>
      </aside>

      <div class="shell-main">
        <header class="topbar">
          <div class="topbar-left">
            <button
              type="button"
              class="btn btn-ghost btn-sm mobile-toggle"
              (click)="mobileMenuOpen.set(!mobileMenuOpen())"
              aria-label="Abrir menú de navegación"
            >
              ☰
            </button>
            <div class="topbar-context">
              <span class="context-dot" aria-hidden="true"></span>
              <span>AWS Cognito + API Gateway</span>
            </div>
          </div>

          <div class="topbar-user">
            <div class="user-meta">
              <div class="user-name">{{ auth.user()?.username || 'Usuario' }}</div>
              <div class="user-roles">
                @for (role of auth.roles(); track role) {
                  <span class="role-chip">{{ role }}</span>
                }
                @if (auth.roles().length === 0) {
                  <span class="role-chip muted">Sin grupo</span>
                }
              </div>
            </div>
            <button type="button" class="btn btn-secondary btn-sm" (click)="auth.logout()">
              Salir
            </button>
          </div>
        </header>

        <main class="content-area">
          <router-outlet></router-outlet>
        </main>
      </div>
    </div>
  `,
  styles: [
    `
      .shell-layout {
        display: flex;
        min-height: 100vh;
        background-color: var(--bg-canvas);
      }

      .sidebar {
        width: 256px;
        flex-shrink: 0;
        background-color: var(--bg-sidebar);
        color: var(--ink-inverse);
        border-right: 1px solid var(--border-sidebar);
        display: flex;
        flex-direction: column;
        position: sticky;
        top: 0;
        height: 100vh;
      }

      .brand-block {
        display: flex;
        align-items: center;
        gap: 12px;
        padding: 20px 18px;
        border-bottom: 1px solid var(--border-sidebar);
      }

      .brand-mark {
        width: 36px;
        height: 36px;
        border-radius: 9px;
        background-color: var(--accent-primary);
        color: #ffffff;
        font-family: var(--font-display);
        font-size: 16px;
        font-weight: 700;
        display: grid;
        place-items: center;
        flex-shrink: 0;
      }

      .brand-name {
        font-family: var(--font-display);
        font-size: 17px;
        font-weight: 700;
        line-height: 1.1;
        color: var(--ink-inverse);
      }

      .brand-sub {
        font-size: 11px;
        color: var(--ink-inverse-muted);
        margin-top: 2px;
      }

      .nav-scroll {
        flex: 1 1 auto;
        overflow-y: auto;
        padding: 16px 12px;
        display: flex;
        flex-direction: column;
        gap: 20px;
      }

      .nav-group {
        display: flex;
        flex-direction: column;
        gap: 4px;
      }

      .nav-group-label {
        padding: 0 10px 4px;
        font-size: 10.5px;
        font-weight: 700;
        letter-spacing: 0.08em;
        text-transform: uppercase;
        color: #8f8479;
      }

      .nav-link {
        display: flex;
        align-items: center;
        gap: 10px;
        padding: 9px 12px;
        border-radius: var(--radius-md);
        color: var(--ink-inverse-muted);
        text-decoration: none;
        font-size: 13px;
        font-weight: 500;
        transition: all var(--duration-fast) var(--ease-standard);

        &:hover {
          background-color: var(--bg-sidebar-hover);
          color: var(--ink-inverse);
        }

        &.active {
          background-color: var(--bg-sidebar-active);
          color: #ffffff;
          font-weight: 600;
          box-shadow: inset 3px 0 0 var(--accent-primary);
        }
      }

      .nav-glyph {
        width: 18px;
        text-align: center;
        font-size: 14px;
        opacity: 0.88;
      }

      .sidebar-footer {
        padding: 14px 16px;
        border-top: 1px solid var(--border-sidebar);
        display: flex;
        flex-direction: column;
        gap: 4px;
      }

      .env-pill {
        display: inline-flex;
        align-items: center;
        gap: 7px;
        font-size: 11px;
        color: var(--ink-inverse);
      }

      .env-dot {
        width: 7px;
        height: 7px;
        border-radius: 50%;
        background-color: #22c55e;
      }

      .api-target {
        font-size: 10.5px;
        color: #8f8479;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
      }

      .shell-main {
        flex: 1 1 auto;
        min-width: 0;
        display: flex;
        flex-direction: column;
      }

      .topbar {
        height: 60px;
        padding: 0 var(--space-6);
        background-color: var(--bg-surface);
        border-bottom: 1px solid var(--border-subtle);
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: var(--space-4);
        position: sticky;
        top: 0;
        z-index: 20;
      }

      .topbar-left {
        display: flex;
        align-items: center;
        gap: 10px;
      }

      .mobile-toggle {
        display: none;
      }

      .topbar-context {
        display: inline-flex;
        align-items: center;
        gap: 8px;
        font-size: 12px;
        font-weight: 600;
        color: var(--ink-secondary);
        padding: 4px 10px;
        border-radius: var(--radius-pill);
        background-color: var(--bg-surface-subtle);
        border: 1px solid var(--border-subtle);
      }

      .context-dot {
        width: 7px;
        height: 7px;
        border-radius: 50%;
        background-color: var(--accent-primary);
      }

      .topbar-user {
        display: flex;
        align-items: center;
        gap: 14px;
      }

      .user-meta {
        display: flex;
        flex-direction: column;
        align-items: flex-end;
        gap: 2px;
      }

      .user-name {
        font-size: 13px;
        font-weight: 700;
        color: var(--ink-primary);
        line-height: 1.1;
      }

      .user-roles {
        display: flex;
        gap: 4px;
      }

      .role-chip {
        font-size: 10.5px;
        font-weight: 700;
        padding: 1px 7px;
        border-radius: var(--radius-pill);
        background-color: var(--accent-primary-soft);
        color: var(--accent-primary-hover);
        border: 1px solid var(--accent-primary-border);

        &.muted {
          background-color: var(--bg-surface-muted);
          color: var(--ink-muted);
          border-color: var(--border-subtle);
        }
      }

      .content-area {
        flex: 1 1 auto;
        padding: var(--space-6) var(--space-8);
        max-width: 1440px;
        width: 100%;
        margin: 0 auto;
      }

      .mobile-backdrop {
        display: none;
      }

      @media (max-width: 900px) {
        .sidebar {
          position: fixed;
          left: 0;
          top: 0;
          bottom: 0;
          z-index: 45;
          transform: translateX(-100%);
          transition: transform var(--duration-normal) var(--ease-standard);

          &.open {
            transform: translateX(0);
          }
        }

        .mobile-backdrop {
          display: block;
          position: fixed;
          inset: 0;
          background: rgba(27, 23, 20, 0.5);
          z-index: 40;
        }

        .mobile-toggle {
          display: inline-flex;
        }

        .topbar {
          padding: 0 var(--space-4);
        }

        .content-area {
          padding: var(--space-4);
        }
      }
    `,
  ],
})
export class AppShellComponent {
  readonly auth = inject(AuthService);
  readonly mobileMenuOpen = signal(false);
  readonly apiBaseUrl = environment.apiBaseUrl;
  readonly envLabel = environment.production ? 'AWS PROD' : 'DEV BFF';

  readonly visibleNav = computed(() =>
    NAV_ITEMS.filter((item) => this.auth.hasAnyRole(item.roles))
  );

  readonly operationNav = computed(() =>
    this.visibleNav().filter((item) => item.section === 'Operación')
  );

  readonly governanceNav = computed(() =>
    this.visibleNav().filter((item) => item.section === 'Gobierno & Cloud')
  );
}
