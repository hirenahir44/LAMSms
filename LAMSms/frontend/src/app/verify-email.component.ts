import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink, ActivatedRoute } from '@angular/router';
import { take } from 'rxjs';
import { AuthService } from './auth.service';

@Component({
  selector: 'lams-verify-email',
  standalone: true,
  imports: [RouterLink],
  template: `
    <main class="verify-page">
      <section class="verify-card">
        <h1>Email verification</h1>
        <p role="status">{{ message() }}</p>
        <a routerLink="/login">Continue to sign in</a>
      </section>
    </main>
  `,
  styles: [`
    .verify-page { min-height: 100vh; display: grid; place-items: center; padding: 24px; background: #edf3ee; }
    .verify-card { width: min(440px, 100%); box-sizing: border-box; padding: 36px; border-radius: 14px; background: #fff; box-shadow: 0 16px 48px #0e2a221c; }
    h1 { color: #21382d; font-family: Georgia, serif; font-weight: 500; }
    p { color: #66776c; line-height: 1.6; }
    a { color: #245342; }
  `]
})
export class VerifyEmailComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly auth = inject(AuthService);
  readonly message = signal('Checking your verification link…');

  ngOnInit(): void {
    this.route.fragment.pipe(take(1)).subscribe((fragment) => {
      const token = new URLSearchParams(fragment ?? '').get('token');
      if (!token) {
        this.message.set('This verification link is missing its token.');
        return;
      }
      this.auth.verifyEmail(token).subscribe({
        next: () => this.message.set('Your email is verified. You can now sign in.'),
        error: () => this.message.set('This verification link is invalid or has expired.')
      });
    });
  }
}
