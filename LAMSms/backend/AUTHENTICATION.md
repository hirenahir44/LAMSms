# Authentication deployment

The authentication API uses SQL Server and Spring Security OAuth2 Resource Server. Passwords are stored as PBKDF2-HMAC-SHA256 hashes with unique random salts. Access JWTs are short-lived (15 minutes by default); rotating refresh tokens are random, stored only as SHA-256 hashes, and sent in an HttpOnly, SameSite=Strict cookie.

## Required configuration

Set these values through deployment environment variables or a secret manager; do not commit them:

| Variable | Purpose |
| --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | SQL Server connection |
| `LAMS_FLYWAY_ENABLED=true` | Explicitly enable the additive authentication migration |
| `LAMS_AUTH_JWT_SECRET` | Random signing key with at least 32 UTF-8 bytes |
| `LAMS_AUTH_REFRESH_COOKIE_SECURE=true` | Required for HTTPS deployments; keep `false` only for local HTTP |
| `ANGULAR_ORIGIN` | Exact browser origin allowed by CORS |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_FROM` | Email verification and password-reset delivery |
| `LAMS_AUTH_PUBLIC_BASE_URL` | Frontend origin used in email links |

For local development, expose the frontend and API on the same origin through the Angular `/api` proxy. In production, use HTTPS and a same-origin reverse proxy where possible. If the UI and API use different origins, configure the exact UI origin and ensure the browser requests include credentials.

Generate a signing key outside the repository, for example with `openssl rand -base64 48`, and set the resulting value as `LAMS_AUTH_JWT_SECRET`. Rotating it invalidates all existing access tokens.

## Schema and first administrator

The migration `src/main/resources/db/migration/lams_auth/V1__lams_auth_identity_and_tokens.sql` only creates the new `lams_auth` schema and tables. It does not alter legacy tables. Flyway is opt-in and is not run during tests. Review and apply the migration through the deployment process with a least-privilege database account.

Public registration creates an unlinked `ROLE_USER`. Email verification activates the account. An administrator must link an employee code through `POST /api/v1/admin/accounts/employee-link`; codes are unique and cannot be self-assigned.

To establish the first administrator, have a DBA promote a known, verified account after registration. Use a transaction and confirm exactly one email matches:

```sql
BEGIN TRY
    BEGIN TRANSACTION;

    DECLARE @user_id UNIQUEIDENTIFIER;
    SELECT @user_id = user_id
    FROM lams_auth.accounts
    WHERE email = LOWER(N'<verified-admin-email>')
      AND email_verified = 1
      AND account_status = 'ACTIVE';

    IF @user_id IS NULL
        THROW 50001, 'No active verified account matched the administrator email.', 1;

    IF NOT EXISTS (
        SELECT 1 FROM lams_auth.user_roles
        WHERE user_id = @user_id AND role_code = 'ROLE_ADMIN'
    )
        INSERT INTO lams_auth.user_roles (user_id, role_code)
        VALUES (@user_id, 'ROLE_ADMIN');

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0
        ROLLBACK TRANSACTION;
    THROW;
END CATCH;
```

The new role is included in tokens issued on the account's next sign-in.

## Endpoints

All endpoints are under `/api/v1/auth`:

| Method and path | Access | Purpose |
| --- | --- | --- |
| `POST /register` | Public | Create an email/password account; verification is required |
| `POST /login` | Public | Authenticate by email/password; returns an access JWT and sets refresh cookie |
| `POST /refresh` | Refresh cookie + allowed Origin | Rotate the refresh token and issue a new JWT |
| `POST /logout` | Refresh cookie or bearer token | Revoke refresh token(s) and clear cookie |
| `GET /me` | Bearer JWT | Return the current account profile |
| `POST /verify-email` | Public | Consume a one-time email verification token |
| `POST /verification-requests` | Public | Request another verification email (non-enumerating) |
| `POST /password-reset-requests` | Public | Request password reset (non-enumerating) |
| `POST /password-resets` | Public | Consume a one-time password reset token |
| `POST /password-changes` | Bearer JWT | Change the signed-in user's password |

Employee linking is admin-only at `POST /api/v1/admin/accounts/employee-link`. Admins can activate/deactivate or lock verified accounts with `PATCH /api/v1/admin/accounts/{userId}/status`. OpenAPI documentation is available at `/swagger-ui/index.html` and `/v3/api-docs`.

Registration and login bodies:

```json
{
  "firstName": "Ada",
  "lastName": "Lovelace",
  "email": "ada@example.com",
  "mobileNumber": "+15555550100",
  "password": "Use-A-Unique-Password1!"
}
```

Login takes `{ "email": "ada@example.com", "password": "..." }`. Keep the returned access token in application memory and send it as `Authorization: Bearer <token>`; the refresh token is never exposed in JSON or JavaScript.
