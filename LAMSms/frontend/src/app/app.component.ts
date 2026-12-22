import { Component, OnInit, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { ApiService } from './api.service';
import { AuthService } from './auth.service';

@Component({
  selector: 'lams-root',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css'
})
export class AppComponent implements OnInit {
  readonly apiAvailable = signal<boolean | null>(null);
  readonly isLoginPage = signal(false);
  readonly auth = inject(AuthService);

  constructor(
    private readonly api: ApiService,
    private readonly router: Router) {
    this.isLoginPage.set(this.router.url === '/login');
    this.router.events.pipe(filter((event): event is NavigationEnd => event instanceof NavigationEnd)).subscribe((event) => {
      this.isLoginPage.set(event.urlAfterRedirects.startsWith('/login'));
    });
  }

  logout(): void {
    this.auth.logout();
  }

  ngOnInit(): void {
    this.api.health().subscribe({
      next: (response) => this.apiAvailable.set(response.status === 'UP'),
      error: () => this.apiAvailable.set(false)
    });
  }
}
