import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { take } from 'rxjs';
import { AuthService } from './auth.service';

@Component({
  selector: 'lams-password-reset',
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <main class="reset-page">
      <section class="reset-card">
        <h1>{{ isReset ? 'Choose a new password' : 'Reset your password' }}</h1>
        @if (message()) {
          <div class="notice" role="status">{{ message() }}</div>
        }
        @if (error()) {
          <div class="error" role="alert">{{ error() }}</div>
        }
        @if (!complete()) {
          <form (ngSubmit)="submit()">
            @if (!isReset) {
              <label for="email">Email</label>
              <input id="email" name="email" [(ngModel)]="email" type="email" autocomplete="email" required />
            } @else {
              <label for="password">New password</label>
              <input id="password" name="password" [(ngModel)]="password" type="password"
                autocomplete="new-password" minlength="12" maxlength="128" required />
              <small>Use at least 12 characters with uppercase, lowercase, a number, and a symbol.</small>
            }
            <button type="submit" [disabled]="submitting() || (isReset ? (!password || !token) : !email)">
              {{ submitting() ? 'Please wait…' : (isReset ? 'Set new password' : 'Send reset link') }}
            </button>
          </form>
        }
        <p><a routerLink="/login">Return to sign in</a></p>
      </section>
    </main>
  `,
  styles: [`
    .reset-page { min-height: 100vh; display: grid; place-items: center; padding: 24px; background: #edf3ee; }
    .reset-card { width: min(440px, 100%); box-sizing: border-box; padding: 36px; border-radius: 14px; background: #fff; box-shadow: 0 16px 48px #0e2a221c; }
    h1 { color: #21382d; font-family: Georgia, serif; font-weight: 500; }
    form { display: grid; }
    label { margin: 14px 0 7px; color: #46594e; font-size: 12px; font-weight: 650; }
    input { box-sizing: border-box; width: 100%; height: 44px; border: 1px solid #dbe4dc; border-radius: 8px; padding: 0 12px; }
    small { margin-top: 6px; color: #87918a; font-size: 11px; }
    button { height: 44px; margin-top: 20px; border: 0; border-radius: 8px; color: #fff; background: #245342; font-weight: 700; }
    .notice, .error { margin: 12px 0; border-radius: 8px; padding: 10px 12px; font-size: 12px; }
    .notice { color: #315c42; background: #edf5ee; }
    .error { color: #8a3d28; background: #f9eee8; }
    p { margin-top: 18px; font-size: 12px; }
    a { color: #245342; }
  `]
})
export class PasswordResetComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly auth = inject(AuthService);
  readonly isReset = this.route.snapshot.data['mode'] === 'reset';
  readonly submitting = signal(false);
  readonly complete = signal(false);
  readonly message = signal('');
  readonly error = signal('');
  email = '';
  password = '';
  private token = '';

  ngOnInit(): void {
    if (!this.isReset) {
      return;
    }
    this.route.fragment.pipe(take(1)).subscribe((fragment) => {
      this.token = new URLSearchParams(fragment ?? '').get('token') ?? '';
      if (!this.token) {
        this.error.set('This password reset link is invalid or missing its token.');
      }
    });
  }

  submit(): void {
    this.submitting.set(true);
    this.error.set('');
    const request = this.isReset
      ? this.auth.resetPassword(this.token, this.password)
      : this.auth.requestPasswordReset(this.email.trim());
    request.subscribe({
      next: () => {
        this.complete.set(true);
        this.message.set(this.isReset
          ? 'Your password has been updated. Sign in with your new password.'
          : 'If an active account matches that email, a reset link will be sent.');
      },
      error: () => {
        this.error.set(this.isReset
          ? 'This reset link is invalid or expired, or the password did not meet the requirements.'
          : 'Unable to request a reset right now. Please try again later.');
        this.submitting.set(false);
      },
      complete: () => this.submitting.set(false)
    });
  }
}
