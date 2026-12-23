import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, switchMap, throwError } from 'rxjs';
import { environment } from '../environments/environment';
import { AuthService } from './auth.service';

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const isApiRequest = request.url.startsWith(environment.apiBaseUrl);
  const isPublicAuthRequest = /\/auth\/(login|register|refresh|verify-email|verification-requests|password-reset-requests|password-resets)$/
    .test(request.url);
  const isLogoutRequest = request.url.endsWith('/auth/logout');
  if (!isApiRequest || isPublicAuthRequest) {
    return next(request);
  }

  const token = auth.accessToken();
  const authenticatedRequest = token
    ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : request;

  return next(authenticatedRequest).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse) || error.status !== 401 || !token || isLogoutRequest) {
        return throwError(() => error);
      }

      return auth.refreshAccessToken().pipe(
        switchMap((response) => next(request.clone({
          setHeaders: { Authorization: `Bearer ${response.accessToken}` }
        }))),
        catchError((refreshError: unknown) => throwError(() => refreshError))
      );
    })
  );
};
