import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, catchError, finalize, map, of, shareReplay, tap } from 'rxjs';
import { environment } from '../environments/environment';

export interface AuthenticatedUser {
  id: string;
  firstName: string;
  lastName: string;
  email: string;
  mobileNumber: string | null;
  employeeCode: number | null;
  roles: string[];
}

export interface AuthTokenResponse {
  accessToken: string;
  tokenType: 'Bearer';
  expiresIn: number;
  user: AuthenticatedUser;
}

export interface RegistrationRequest {
  firstName: string;
  lastName: string;
  email: string;
  mobileNumber?: string;
  password: string;
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  readonly user = signal<AuthenticatedUser | null>(null);
  readonly accessToken = signal<string | null>(null);
  private refreshRequest: Observable<AuthTokenResponse> | null = null;

  login(email: string, password: string): Observable<AuthenticatedUser> {
    return this.http.post<AuthTokenResponse>(
      `${environment.apiBaseUrl}/auth/login`, { email, password }, { withCredentials: true }
    ).pipe(
      tap((response) => this.acceptTokens(response)),
      map((response) => response.user)
    );
  }

  register(request: RegistrationRequest): Observable<void> {
    return this.http.post<void>(`${environment.apiBaseUrl}/auth/register`, request);
  }

  verifyEmail(token: string): Observable<void> {
    return this.http.post<void>(`${environment.apiBaseUrl}/auth/verify-email`, { token });
  }

  requestPasswordReset(email: string): Observable<void> {
    return this.http.post<void>(
      `${environment.apiBaseUrl}/auth/password-reset-requests`, { email }
    );
  }

  resetPassword(token: string, password: string): Observable<void> {
    return this.http.post<void>(
      `${environment.apiBaseUrl}/auth/password-resets`, { token, password }
    );
  }

  refreshAccessToken(): Observable<AuthTokenResponse> {
    if (!this.refreshRequest) {
      this.refreshRequest = this.http.post<AuthTokenResponse>(
        `${environment.apiBaseUrl}/auth/refresh`, {}, { withCredentials: true }
      ).pipe(
        tap((response) => this.acceptTokens(response)),
        catchError((error: unknown) => {
          this.clearSession();
          throw error;
        }),
        finalize(() => {
          this.refreshRequest = null;
        }),
        shareReplay({ bufferSize: 1, refCount: false })
      );
    }
    return this.refreshRequest;
  }

  checkSession(): Observable<AuthenticatedUser | null> {
    return this.refreshAccessToken().pipe(
      map((response) => response.user),
      catchError(() => of(null))
    );
  }

  logout(): void {
    this.http.post<void>(
      `${environment.apiBaseUrl}/auth/logout`, {}, { withCredentials: true }
    ).pipe(
      catchError(() => of(undefined))
    ).subscribe(() => {
      this.clearSession();
      this.router.navigate(['/login']);
    });
  }

  isAuthenticated(): Observable<boolean> {
    if (this.user() && this.accessToken()) {
      return of(true);
    }
    return this.checkSession().pipe(map((user) => user !== null));
  }

  clearSession(): void {
    this.user.set(null);
    this.accessToken.set(null);
  }

  private acceptTokens(response: AuthTokenResponse): void {
    this.accessToken.set(response.accessToken);
    this.user.set(response.user);
  }
}
