import { Component, OnInit, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';

@Component({
  selector: 'app-auth-callback',
  standalone: true,
  imports: [RouterLink],
  template: `
    <div class="callback-shell">
      <div class="callback-card" role="status" aria-live="polite">
        <div class="brand-badge" aria-hidden="true">P3</div>

        @if (status() === 'processing') {
          <div class="spinner" aria-hidden="true"></div>
          <h1>Validando sesión con Amazon Cognito</h1>
          <p>
            Intercambiando código PKCE, decodificando grupos <span class="code-chip">cognito:groups</span>
            y sincronizando perfil con <span class="code-chip">GET /api/bff/me</span>…
          </p>
        } @else {
          <h1>No se pudo completar el inicio de sesión</h1>
          <p class="error-copy">{{ errorMessage() }}</p>
          <a routerLink="/login" class="btn btn-primary">Volver a Iniciar Sesión</a>
        }
      </div>
    </div>
  `,
  styles: [
    `
      .callback-shell {
        min-height: 100vh;
        display: grid;
        place-items: center;
        padding: var(--space-6);
        background-color: var(--bg-canvas);
      }

      .callback-card {
        width: min(440px, 100%);
        background-color: var(--bg-surface);
        border: 1px solid var(--border-subtle);
        border-radius: var(--radius-lg);
        padding: var(--space-8);
        text-align: center;
        box-shadow: var(--shadow-sm);
        display: flex;
        flex-direction: column;
        align-items: center;
        gap: var(--space-4);
      }

      .brand-badge {
        width: 42px;
        height: 42px;
        border-radius: 10px;
        background-color: var(--accent-primary);
        color: #ffffff;
        font-family: var(--font-display);
        font-size: 18px;
        font-weight: 700;
        display: grid;
        place-items: center;
      }

      .spinner {
        width: 28px;
        height: 28px;
        border-radius: 50%;
        border: 3px solid var(--border-subtle);
        border-top-color: var(--accent-primary);
        animation: spin 0.8s linear infinite;
      }

      @keyframes spin {
        to {
          transform: rotate(360deg);
        }
      }

      h1 {
        font-family: var(--font-display);
        font-size: 21px;
        font-weight: 700;
      }

      p {
        margin: 0;
        font-size: 13.5px;
        color: var(--ink-secondary);
        line-height: 1.55;
      }

      .error-copy {
        color: var(--status-cancelled-text);
      }
    `,
  ],
})
export class AuthCallbackComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly status = signal<'processing' | 'error'>('processing');
  readonly errorMessage = signal<string>('');

  async ngOnInit(): Promise<void> {
    const ok = await this.auth.handleAuthCallback();
    if (ok) {
      await this.router.navigateByUrl('/dashboard', { replaceUrl: true });
    } else {
      this.errorMessage.set(
        this.auth.authError() ?? 'El token de autenticación no es válido o expiró.'
      );
      this.status.set('error');
    }
  }
}
