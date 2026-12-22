# Backend authentication

The backend runs without a database by default, including the default, `dev`, and `test` profiles. SQL Server access is opt-in: set `LAMS_DATABASE_ENABLED=true` and provide `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`. The existing annuitant stored procedures remain the application data interface; authentication uses parameterized SQL through `JdbcTemplate`.

Authentication is stateless. Set `LAMS_AUTH_JWT_SECRET` to a random secret of at least 32 characters. Access tokens use HS256 and default to 15 minutes. Opaque refresh tokens are rotated at every refresh and stored only as SHA-256 hashes. Configure `LAMS_AUTH_REFRESH_TOKEN_DAYS` to adjust the 30-day default.

The SMTP host, credentials, sender, and TLS settings use `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_FROM`, `SMTP_AUTH`, and `SMTP_STARTTLS`. `LAMS_AUTH_PUBLIC_BASE_URL` configures invitation, verification, and password-reset links. No account is created through public registration: an administrator creates a user linked to a positive employee code and assigns roles, then the user sets a password through the emailed invitation. The first administrator must be provisioned by the trusted deployment/database operator after applying the schema; there is deliberately no built-in bootstrap password.

## Endpoints

- `POST /api/v1/auth/login` — `{ "username": "...", "password": "..." }`
- `POST /api/v1/auth/refresh` — `{ "refreshToken": "..." }`; rotates the refresh token
- `POST /api/v1/auth/logout` — revokes the supplied refresh token
- `GET /api/v1/auth/me` — current account (Bearer access token required)
- `POST /api/v1/auth/accept-invitation` — `{ "token": "...", "password": "..." }`
- `POST /api/v1/auth/verification-requests` — `{ "email": "..." }`
- `POST /api/v1/auth/verify-email` — `{ "token": "..." }`
- `POST /api/v1/auth/password-reset-requests` — `{ "email": "..." }`
- `POST /api/v1/auth/password-resets` — `{ "token": "...", "password": "..." }`
- `POST /api/v1/admin/users` — admin-only account/link creation with username, email, employeeCode, and role names

All action and refresh tokens are random, single-use where applicable, time-limited, and stored hashed. Passwords are PBKDF2-HMAC-SHA256 hashes with per-password salts. The numeric employee code used by legacy annuitant stored procedures is loaded from the signed token, never accepted from an annuitant request.

OpenAPI 3.1 documentation is served at `/openapi.yaml`.

## Explicit migration opt-in

The additive, namespaced migration in `db/migration/lams_auth` is disabled by default. Apply it only in a deployment explicitly configured with both `LAMS_DATABASE_ENABLED=true` and `LAMS_MIGRATIONS_ENABLED=true`, activating Spring's `migrations` profile, and supplying a configured SQL Server. Normal startup and tests never run Flyway.
