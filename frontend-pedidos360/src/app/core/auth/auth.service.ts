import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { AuthConfig, OAuthService } from 'angular-oauth2-oidc';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ApiResponse, AppRole, UserProfile } from '../models/api.models';

interface BffMePayload {
  sub?: string | null;
  username?: string | null;
  email?: string | null;
  roles?: string[] | null;
}

const KNOWN_ROLES: readonly AppRole[] = ['Admin', 'Operator', 'Customer', 'Auditor'];

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly oauthService = inject(OAuthService);
  private readonly http = inject(HttpClient);

  private readonly _user = signal<UserProfile | null>(null);
  private readonly _initialized = signal<boolean>(false);
  private readonly _authError = signal<string | null>(null);

  readonly user = this._user.asReadonly();
  readonly initialized = this._initialized.asReadonly();
  readonly authError = this._authError.asReadonly();

  readonly isAuthenticated = computed(() => this._user() !== null && this.hasValidToken());
  readonly roles = computed<AppRole[]>(() => this._user()?.roles ?? []);

  readonly isAdmin = computed(() => this.hasRole('Admin'));
  readonly isOperator = computed(() => this.hasRole('Operator'));
  readonly isCustomer = computed(() => this.hasRole('Customer'));
  readonly isAuditor = computed(() => this.hasRole('Auditor'));

  private configured = false;

  constructor() {
    this.configureOAuth();
    this.restoreSessionFromStorage();
  }

  private configureOAuth(): void {
    if (this.configured) {
      return;
    }

    const authConfig: AuthConfig = {
      issuer: environment.cognitoIssuer,
      redirectUri: environment.redirectUri,
      postLogoutRedirectUri: environment.postLogoutRedirectUri,
      clientId: environment.clientId,
      responseType: 'code',
      scope: 'openid email profile',
      strictDiscoveryDocumentValidation: false,
      showDebugInformation: !environment.production,
      clearHashAfterLogin: true,
    };

    this.oauthService.configure(authConfig);
    this.configured = true;
  }

  private restoreSessionFromStorage(): void {
    if (this.hasValidToken()) {
      const decoded = this.extractUserFromJwt();
      if (decoded) {
        this._user.set(decoded);
      }
    }
    this._initialized.set(true);
  }

  async login(): Promise<void> {
    this._authError.set(null);
    this.configureOAuth();
    try {
      await this.oauthService.loadDiscoveryDocument();
      this.oauthService.initCodeFlow();
    } catch (err) {
      // Fallback directo al Hosted UI de Cognito si el discovery document no responde
      const domain = environment.cognitoDomain.replace(/\/+$/, '');
      if (domain) {
        this._authError.set(
          'No se pudo cargar el documento OIDC de Cognito. Verifica cognitoIssuer y clientId en environment.ts.'
        );
      }
      throw err;
    }
  }

  async handleAuthCallback(): Promise<boolean> {
    this._authError.set(null);
    this.configureOAuth();

    try {
      await this.oauthService.loadDiscoveryDocumentAndTryLogin();
      if (!this.hasValidToken()) {
        this._authError.set('No se recibió un token válido de Amazon Cognito.');
        return false;
      }

      const jwtUser = this.extractUserFromJwt();
      if (jwtUser) {
        this._user.set(jwtUser);
      }

      // Sincronizar perfil y roles verificados con GET /api/bff/me
      await this.syncProfileWithBff();
      return true;
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Error procesando el retorno OAuth2 de Cognito.';
      this._authError.set(msg);
      return false;
    }
  }

  async syncProfileWithBff(): Promise<UserProfile | null> {
    if (!this.hasValidToken()) {
      return null;
    }

    try {
      const response = await firstValueFrom(
        this.http.get<ApiResponse<BffMePayload>>(`${environment.apiBaseUrl}/api/bff/me`)
      );
      const data = response?.data;
      if (data) {
        const current = this._user();
        const bffRoles = this.normalizeRoles(data.roles ?? []);
        const mergedRoles = bffRoles.length > 0 ? bffRoles : (current?.roles ?? []);
        const profile: UserProfile = {
          sub: data.sub ?? current?.sub ?? '',
          username: data.username ?? current?.username ?? data.email ?? 'usuario',
          email: data.email ?? current?.email ?? '',
          roles: mergedRoles,
        };
        this._user.set(profile);
        return profile;
      }
    } catch {
      // Si el BFF está temporalmente inaccesible, conservamos los claims decodificados del JWT
    }

    return this._user();
  }

  logout(): void {
    this._user.set(null);
    this._authError.set(null);
    this.oauthService.logOut(true);

    const domain = environment.cognitoDomain?.replace(/\/+$/, '');
    if (domain && environment.clientId) {
      const logoutUrl =
        `${domain}/logout?client_id=${encodeURIComponent(environment.clientId)}` +
        `&logout_uri=${encodeURIComponent(environment.postLogoutRedirectUri)}`;
      window.location.href = logoutUrl;
    }
  }

  getAccessToken(): string | null {
    const accessToken = this.oauthService.getAccessToken();
    if (accessToken) {
      return accessToken;
    }
    const idToken = this.oauthService.getIdToken();
    return idToken || null;
  }

  hasValidToken(): boolean {
    return this.oauthService.hasValidAccessToken() || this.oauthService.hasValidIdToken();
  }

  hasRole(role: AppRole): boolean {
    return this.roles().includes(role);
  }

  hasAnyRole(allowedRoles: readonly AppRole[]): boolean {
    if (!allowedRoles || allowedRoles.length === 0) {
      return this.isAuthenticated();
    }
    return allowedRoles.some((r) => this.hasRole(r));
  }

  private extractUserFromJwt(): UserProfile | null {
    const idClaims = this.decodeJwtPayload(this.oauthService.getIdToken());
    const accessClaims = this.decodeJwtPayload(this.oauthService.getAccessToken());
    const merged = { ...accessClaims, ...idClaims };

    if (!merged['sub']) {
      return null;
    }

    const rawGroups: unknown[] = [];
    if (Array.isArray(accessClaims['cognito:groups'])) {
      rawGroups.push(...accessClaims['cognito:groups']);
    }
    if (Array.isArray(idClaims['cognito:groups'])) {
      rawGroups.push(...idClaims['cognito:groups']);
    }

    const roles = this.normalizeRoles(rawGroups.map(String));

    return {
      sub: String(merged['sub']),
      username: String(
        merged['cognito:username'] ?? merged['username'] ?? merged['email'] ?? merged['sub']
      ),
      email: String(merged['email'] ?? ''),
      roles,
    };
  }

  private normalizeRoles(rawRoles: string[]): AppRole[] {
    const set = new Set<AppRole>();
    for (const raw of rawRoles) {
      const cleaned = raw.replace(/^ROLE_/i, '').trim();
      const match = KNOWN_ROLES.find((k) => k.toLowerCase() === cleaned.toLowerCase());
      if (match) {
        set.add(match);
      }
    }
    return Array.from(set);
  }

  private decodeJwtPayload(token: string | null | undefined): Record<string, unknown> {
    if (!token) {
      return {};
    }
    const parts = token.split('.');
    if (parts.length < 2) {
      return {};
    }
    try {
      const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
      const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
      const decoded = atob(padded);
      return JSON.parse(decoded) as Record<string, unknown>;
    } catch {
      return {};
    }
  }
}
