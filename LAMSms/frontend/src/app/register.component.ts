import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from './auth.service';

@Component({
  selector: 'lams-register',
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <main class="register-page">
      <section class="register-card" aria-labelledby="register-title">
        <p class="eyebrow">LAND &amp; ANNUITY MANAGEMENT SYSTEM</p>
        <h1 id="register-title">Create your account</h1>
        @if (message()) {
          <div class="notice" role="status">{{ message() }}</div>
        }
        @if (error()) {
          <div class="error" role="alert">{{ error() }}</div>
        }
        @if (!submitted()) {
          <form (ngSubmit)="submit()">
            <label for="firstName">First name</label>
            <input id="firstName" name="firstName" [(ngModel)]="firstName" autocomplete="given-name" required maxlength="80" />
            <label for="lastName">Last name</label>
            <input id="lastName" name="lastName" [(ngModel)]="lastName" autocomplete="family-name" required maxlength="80" />
            <label for="email">Email</label>
            <input id="email" name="email" [(ngModel)]="email" type="email" autocomplete="email" required maxlength="254" />
            <label for="mobileNumber">Mobile number <span>(optional)</span></label>
            <input id="mobileNumber" name="mobileNumber" [(ngModel)]="mobileNumber" type="tel" autocomplete="tel" maxlength="32" />
            <label for="password">Password</label>
            <input id="password" name="password" [(ngModel)]="password" type="password"
              autocomplete="new-password" required minlength="12" maxlength="128" />
            <small>Use at least 12 characters with uppercase, lowercase, a number, and a symbol.</small>
            <button type="submit" [disabled]="submitting() || !firstName || !lastName || !email || !password">
              {{ submitting() ? 'Creating account…' : 'Create account' }}
            </button>
          </form>
        }
        <p class="login-link">Already registered? <a routerLink="/login">Sign in</a></p>
      </section>
    </main>
  `,
  styles: [`
    :host { display: block; min-height: 100vh; }
    .register-page { min-height: 100vh; display: grid; place-items: center; padding: 24px; background: linear-gradient(135deg, #15382f, #edf3ee); }
    .register-card { width: min(460px, 100%); box-sizing: border-box; padding: 36px; border-radius: 16px; background: #fff; box-shadow: 0 24px 70px #0e2a2259; }
    .eyebrow { color: #718575; font-size: 10px; font-weight: 700; letter-spacing: .12em; }
    h1 { margin: 10px 0 22px; color: #21382d; font-family: Georgia, serif; font-size: 30px; font-weight: 500; }
    form { display: grid; }
    label { margin: 11px 0 6px; color: #46594e; font-size: 12px; font-weight: 650; }
    label span, small { color: #87918a; font-size: 11px; font-weight: 400; }
    input { box-sizing: border-box; width: 100%; height: 42px; border: 1px solid #dbe4dc; border-radius: 8px; padding: 0 12px; color: #26382e; background: #fbfcfb; }
    input:focus { outline: 2px solid #b9d6c4; border-color: #78a58a; }
    small { margin-top: 6px; line-height: 1.5; }
    button { height: 44px; margin-top: 20px; border: 0; border-radius: 8px; color: #fff; background: #245342; font-weight: 700; cursor: pointer; }
    button:disabled { cursor: not-allowed; opacity: .55; }
    .notice, .error { margin: 12px 0; border-radius: 8px; padding: 10px 12px; font-size: 12px; }
    .notice { color: #315c42; background: #edf5ee; }
    .error { color: #8a3d28; background: #f9eee8; }
    .login-link { margin: 18px 0 0; color: #7b887f; font-size: 12px; }
    a { color: #245342; }
  `]
})
export class RegisterComponent {
  private readonly auth = inject(AuthService);
  firstName = '';
  lastName = '';
  email = '';
  mobileNumber = '';
  password = '';
  readonly submitting = signal(false);
  readonly submitted = signal(false);
  readonly message = signal('');
  readonly error = signal('');

  submit(): void {
    this.submitting.set(true);
    this.error.set('');
    this.auth.register({
      firstName: this.firstName.trim(),
      lastName: this.lastName.trim(),
      email: this.email.trim(),
      mobileNumber: this.mobileNumber.trim() || undefined,
      password: this.password
    }).subscribe({
      next: () => {
        this.submitted.set(true);
        this.message.set('Account created successfully. You can now sign in.');
        // EMAIL VERIFICATION DISABLED: future UI message:
        // 'If the address can be registered, check your inbox for an email verification link.';
      },
      error: () => {
        this.error.set('Unable to create the account. Please try again later.');
        this.submitting.set(false);
      },
      complete: () => this.submitting.set(false)
    });
  }
}
