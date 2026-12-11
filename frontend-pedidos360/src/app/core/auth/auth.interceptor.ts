import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { environment } from '../../../environments/environment';
import { AuthService } from './auth.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const apiBase = environment.apiBaseUrl.replace(/\/+$/, '');
  const targetsApi = req.url.startsWith(apiBase) || req.url.startsWith('/api/');

  if (!targetsApi) {
    return next(req);
  }

  const authService = inject(AuthService);
  const token = authService.getAccessToken();

  const headers: Record<string, string> = {};
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }
  if (!req.headers.has('X-Trace-Id')) {
    headers['X-Trace-Id'] =
      typeof crypto !== 'undefined' && 'randomUUID' in crypto
        ? crypto.randomUUID()
        : `p360-${Date.now()}`;
  }

  return next(req.clone({ setHeaders: headers }));
};
