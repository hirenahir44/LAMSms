import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { RouterLink } from '@angular/router';
import { AuthService } from './auth.service';

@Component({
  selector: 'lams-login',
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <main class="login-page">
      <section class="login-card" aria-labelledby="login-title">
        <div class="brand-mark">L</div>
        <p class="eyebrow">LAND &amp; ANNUITY MANAGEMENT SYSTEM</p>
        <h1 id="login-title">Sign in</h1>
        <p class="intro">Enter your LAMS account credentials.</p>

        @if (error()) {
          <div class="error" role="alert">{{ error() }}</div>
        }

        <form (ngSubmit)="submit()">
          <label for="email">Email</label>
          <input id="email" name="email" [(ngModel)]="email" type="email" autocomplete="email" required />

          <label for="password">Password</label>
          <input id="password" name="password" [(ngModel)]="password" type="password" autocomplete="current-password" required />

          <button type="submit" [disabled]="submitting() || !email || !password">
            {{ submitting() ? 'Signing in…' : 'Sign in' }}
          </button>
        </form>
        <p class="register-link"><a routerLink="/forgot-password">Forgot your password?</a></p>
        <p class="register-link">Need an account? <a routerLink="/register">Create one</a></p>
      </section>
    </main>
  `,
  styles: [`
    :host { display: block; min-height: 100vh; }
    .login-page { min-height: 100vh; display: grid; place-items: center; padding: 24px; background: linear-gradient(135deg, #15382f, #edf3ee); }
    .login-card { width: min(420px, 100%); box-sizing: border-box; padding: 38px; border-radius: 16px; background: #fff; box-shadow: 0 24px 70px #0e2a2259; }
    .brand-mark { display: grid; width: 44px; height: 44px; place-items: center; border-radius: 12px; color: #a9dec1; background: #15382f; font-family: Georgia, serif; font-size: 26px; }
    .eyebrow { margin: 24px 0 8px; color: #718575; font-size: 10px; font-weight: 700; letter-spacing: .12em; }
    h1 { margin: 0; color: #21382d; font-family: Georgia, serif; font-size: 34px; font-weight: 500; }
    .intro { margin: 8px 0 24px; color: #7b887f; font-size: 13px; }
    form { display: grid; }
    label { margin: 14px 0 7px; color: #46594e; font-size: 12px; font-weight: 650; }
    input { box-sizing: border-box; width: 100%; height: 44px; border: 1px solid #dbe4dc; border-radius: 8px; padding: 0 12px; color: #26382e; background: #fbfcfb; }
    input:focus { outline: 2px solid #b9d6c4; border-color: #78a58a; }
    button { height: 46px; margin-top: 22px; border: 0; border-radius: 8px; color: #fff; background: #245342; font-size: 13px; font-weight: 700; cursor: pointer; }
    button:disabled { cursor: not-allowed; opacity: .55; }
    .error { margin-bottom: 10px; border-radius: 8px; padding: 10px 12px; color: #8a3d28; background: #f9eee8; font-size: 12px; }
  `]
})
export class LoginComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  email = '';
  password = '';
  readonly submitting = signal(false);
  readonly error = signal('');

  submit(): void {
    this.submitting.set(true);
    this.error.set('');
    this.auth.login(this.email.trim(), this.password).subscribe({
      next: () => this.router.navigate(['/']),
      error: (error) => {
        this.submitting.set(false);
        this.error.set(error.status === 401
          ? 'Invalid email or password.'
          : error.status === 503
            ? 'Login service is unavailable.'
            : 'Unable to sign in.');
      },
      complete: () => this.submitting.set(false)
    });
  }
}
