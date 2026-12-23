import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { map } from 'rxjs';
import { AuthService } from './auth.service';
import { HomeComponent } from './home.component';
import { LoginComponent } from './login.component';
import { WorkflowPlaceholderComponent } from './workflow-placeholder.component';
import { RegisterComponent } from './register.component';
// EMAIL VERIFICATION DISABLED - import retained for future use.
// import { VerifyEmailComponent } from './verify-email.component';
import { PasswordResetComponent } from './password-reset.component';

const authGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.isAuthenticated().pipe(
    map((authenticated) => authenticated ? true : router.createUrlTree(['/login']))
  );
};

export const routes: Routes = [
  {
    path: 'login',
    title: 'Sign in | LAMS',
    component: LoginComponent
  },
  {
    path: 'register',
    title: 'Create account | LAMS',
    component: RegisterComponent
  },
  // EMAIL VERIFICATION DISABLED - route retained for future use.
  // {
  //   path: 'verify-email',
  //   title: 'Verify email | LAMS',
  //   component: VerifyEmailComponent
  // },
  {
    path: 'forgot-password',
    title: 'Reset password | LAMS',
    component: PasswordResetComponent,
    data: { mode: 'request' }
  },
  {
    path: 'reset-password',
    title: 'Choose a new password | LAMS',
    component: PasswordResetComponent,
    data: { mode: 'reset' }
  },
  {
    path: '',
    title: 'Overview | LAMS',
    component: HomeComponent,
    canActivate: [authGuard]
  },
  {
    path: 'annuitants',
    title: 'Annuitants | LAMS',
    component: WorkflowPlaceholderComponent,
    canActivate: [authGuard],
    data: {
      title: 'Annuitant records',
      description: 'Manage annuitant profiles, nominees and associated land records.'
    }
  },
  {
    path: 'land',
    title: 'Land management | LAMS',
    component: WorkflowPlaceholderComponent,
    canActivate: [authGuard],
    data: {
      title: 'Land management',
      description: 'Review land entries, awards, village and phase records.'
    }
  },
  {
    path: 'approvals',
    title: 'Approvals | LAMS',
    component: WorkflowPlaceholderComponent,
    canActivate: [authGuard],
    data: {
      title: 'Approvals',
      description: 'A future workspace for annuitant and land approval workflows.'
    }
  },
  {
    path: 'annuity',
    title: 'Annuity | LAMS',
    component: WorkflowPlaceholderComponent,
    canActivate: [authGuard],
    data: {
      title: 'Annuity calculations & payments',
      description: 'A future workspace for annuity calculations, payment details and disbursements.'
    }
  },
  {
    path: 'reports',
    title: 'Reports | LAMS',
    component: WorkflowPlaceholderComponent,
    canActivate: [authGuard],
    data: {
      title: 'Reports',
      description: 'A future workspace for land and annuity reports.'
    }
  },
  {
    path: '**',
    redirectTo: ''
  }
];
