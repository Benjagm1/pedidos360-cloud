import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { environment } from '../../../environments/environment';
import { AuthService } from '../../core/auth/auth.service';

@Component({
  selector: 'app-login',
  standalone: true,
  template: `
    <div class="login-shell">
      <section class="editorial-panel" aria-label="Presentación de Pedidos360">
        <div class="brand-row">
          <div class="brand-badge" aria-hidden="true">P3</div>
          <span class="brand-wordmark">Pedidos360</span>
        </div>

        <div class="editorial-copy">
          <div class="eyebrow">Plataforma Operativa B2B · Panaderías & Cafés</div>
          <h1>Control de pedidos, horno y despacho en tiempo real.</h1>
          <p>
            Orquesta comandas diarias, descuento automático de inventario y trazabilidad de entregas
            sobre una arquitectura cloud-native 100% AWS.
          </p>
        </div>

        <div class="metric-strip">
          <div class="strip-item">
            <span class="strip-label">Identidad</span>
            <span class="strip-val">Amazon Cognito PKCE</span>
          </div>
          <div class="strip-item">
            <span class="strip-label">Mensajería</span>
            <span class="strip-val">RabbitMQ HA + Kafka</span>
          </div>
          <div class="strip-item">
            <span class="strip-label">Perfiles</span>
            <span class="strip-val">Admin · Operator · Customer · Auditor</span>
          </div>
        </div>
      </section>

      <main class="auth-panel">
        <div class="auth-card">
          <div class="card-kicker">Acceso Federado OAuth 2.0 / OIDC</div>
          <h2>Iniciar sesión</h2>
          <p class="card-desc">
            Autentícate con tu cuenta corporativa de Amazon Cognito para acceder a tu espacio
            operativo según tus grupos asignados.
          </p>

          @if (auth.authError() || localError()) {
            <div class="alert alert-error" role="alert">
              <span>{{ localError() || auth.authError() }}</span>
            </div>
          }

          <button
            type="button"
            class="btn btn-primary btn-lg full-btn"
            [disabled]="submitting()"
            (click)="onLogin()"
          >
            @if (submitting()) {
              <span>Redirigiendo a Amazon Cognito…</span>
            } @else {
              <span>Iniciar sesión con Amazon Cognito</span>
            }
          </button>

          <dl class="endpoint-meta">
            <div>
              <dt>API BFF / Gateway</dt>
              <dd class="font-mono">{{ apiBaseUrl }}</dd>
            </div>
            <div>
              <dt>Flujo OIDC</dt>
              <dd class="font-mono">Authorization Code + PKCE</dd>
            </div>
          </dl>
        </div>
      </main>
    </div>
  `,
  styles: [
    `
      .login-shell {
        min-height: 100vh;
        display: grid;
        grid-template-columns: 1.15fr 1fr;
        background-color: var(--bg-canvas);
      }

      .editorial-panel {
        background-color: var(--bg-sidebar);
        color: var(--ink-inverse);
        padding: clamp(2rem, 5vw, 4.5rem);
        display: flex;
        flex-direction: column;
        justify-content: space-between;
        gap: var(--space-8);
        border-right: 1px solid var(--border-sidebar);
      }

      .brand-row {
        display: flex;
        align-items: center;
        gap: 12px;
      }

      .brand-badge {
        width: 40px;
        height: 40px;
        border-radius: 10px;
        background-color: var(--accent-primary);
        color: #ffffff;
        font-family: var(--font-display);
        font-size: 18px;
        font-weight: 700;
        display: grid;
        place-items: center;
      }

      .brand-wordmark {
        font-family: var(--font-display);
        font-size: 20px;
        font-weight: 700;
        color: var(--ink-inverse);
      }

      .editorial-copy {
        max-width: 520px;
      }

      .eyebrow {
        font-size: 11px;
        font-weight: 700;
        letter-spacing: 0.1em;
        text-transform: uppercase;
        color: #f59e0b;
        margin-bottom: 14px;
      }

      .editorial-copy h1 {
        font-family: var(--font-display);
        font-size: clamp(2rem, 3.3vw, 2.85rem);
        font-weight: 700;
        line-height: 1.1;
        color: #ffffff;
        margin-bottom: 16px;
      }

      .editorial-copy p {
        margin: 0;
        font-size: 15px;
        line-height: 1.6;
        color: var(--ink-inverse-muted);
      }

      .metric-strip {
        display: grid;
        grid-template-columns: repeat(3, minmax(0, 1fr));
        gap: var(--space-4);
        padding-top: var(--space-6);
        border-top: 1px solid var(--border-sidebar);
      }

      .strip-item {
        display: flex;
        flex-direction: column;
        gap: 4px;
      }

      .strip-label {
        font-size: 10.5px;
        font-weight: 700;
        letter-spacing: 0.08em;
        text-transform: uppercase;
        color: #8f8479;
      }

      .strip-val {
        font-size: 12.5px;
        font-weight: 600;
        color: var(--ink-inverse);
      }

      .auth-panel {
        display: grid;
        place-items: center;
        padding: var(--space-6);
      }

      .auth-card {
        width: min(440px, 100%);
        background-color: var(--bg-surface);
        border: 1px solid var(--border-subtle);
        border-radius: var(--radius-lg);
        padding: var(--space-8);
        box-shadow: var(--shadow-sm);
      }

      .card-kicker {
        font-size: 11px;
        font-weight: 700;
        letter-spacing: 0.08em;
        text-transform: uppercase;
        color: var(--accent-primary);
        margin-bottom: 8px;
      }

      .auth-card h2 {
        font-family: var(--font-display);
        font-size: 26px;
        font-weight: 700;
        margin-bottom: 8px;
      }

      .card-desc {
        margin: 0 0 var(--space-6);
        font-size: 13.5px;
        color: var(--ink-secondary);
        line-height: 1.55;
      }

      .full-btn {
        width: 100%;
      }

      .endpoint-meta {
        margin: var(--space-6) 0 0;
        padding-top: var(--space-5);
        border-top: 1px solid var(--border-subtle);
        display: grid;
        gap: 10px;

        dt {
          font-size: 11px;
          font-weight: 700;
          text-transform: uppercase;
          letter-spacing: 0.05em;
          color: var(--ink-muted);
        }

        dd {
          margin: 2px 0 0;
          font-size: 12px;
          color: var(--ink-primary);
          word-break: break-all;
        }
      }

      @media (max-width: 900px) {
        .login-shell {
          grid-template-columns: 1fr;
        }

        .metric-strip {
          grid-template-columns: 1fr;
        }
      }
    `,
  ],
})
export class LoginComponent {
  readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly submitting = signal(false);
  readonly localError = signal<string | null>(null);
  readonly apiBaseUrl = environment.apiBaseUrl;

  constructor() {
    if (this.auth.isAuthenticated()) {
      void this.router.navigateByUrl('/dashboard');
    }
  }

  async onLogin(): Promise<void> {
    this.localError.set(null);
    this.submitting.set(true);
    try {
      await this.auth.login();
    } catch {
      this.localError.set(
        'No fue posible iniciar el flujo PKCE con Amazon Cognito. Revisa cognitoIssuer y clientId en src/environments/environment.ts.'
      );
      this.submitting.set(false);
    }
  }
}
