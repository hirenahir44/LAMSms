IF SCHEMA_ID(N'lams_auth') IS NULL
    EXEC(N'CREATE SCHEMA lams_auth');
GO

CREATE TABLE lams_auth.roles (
    role_code VARCHAR(32) NOT NULL,
    description NVARCHAR(120) NOT NULL,
    CONSTRAINT PK_lams_auth_roles PRIMARY KEY (role_code)
);
GO

INSERT INTO lams_auth.roles (role_code, description)
VALUES
    ('ROLE_USER', N'Registered application user'),
    ('ROLE_EMPLOYEE', N'Employee linked by an administrator'),
    ('ROLE_ADMIN', N'Authentication administrator');
GO

CREATE TABLE lams_auth.accounts (
    user_id UNIQUEIDENTIFIER NOT NULL,
    first_name NVARCHAR(80) NOT NULL,
    last_name NVARCHAR(80) NOT NULL,
    email NVARCHAR(254) NOT NULL,
    mobile_number NVARCHAR(32) NULL,
    employee_code INT NULL,
    password_hash VARCHAR(100) NOT NULL,
    account_status VARCHAR(24) NOT NULL,
    email_verified BIT NOT NULL CONSTRAINT DF_lams_auth_accounts_email_verified DEFAULT (0),
    failed_login_attempts INT NOT NULL CONSTRAINT DF_lams_auth_accounts_failed_attempts DEFAULT (0),
    locked_until DATETIME2(3) NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_lams_auth_accounts_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_lams_auth_accounts_updated_at DEFAULT SYSUTCDATETIME(),
    last_login_at DATETIME2(3) NULL,
    CONSTRAINT PK_lams_auth_accounts PRIMARY KEY (user_id),
    CONSTRAINT UQ_lams_auth_accounts_email UNIQUE (email),
    CONSTRAINT CK_lams_auth_accounts_status CHECK
        (account_status IN ('ACTIVE', 'INACTIVE', 'LOCKED', 'PENDING_VERIFICATION')),
    CONSTRAINT CK_lams_auth_accounts_failed_attempts CHECK (failed_login_attempts >= 0),
    CONSTRAINT CK_lams_auth_accounts_employee_code CHECK (employee_code IS NULL OR employee_code > 0)
);
GO

CREATE UNIQUE INDEX UX_lams_auth_accounts_employee_code
    ON lams_auth.accounts (employee_code)
    WHERE employee_code IS NOT NULL;
GO

CREATE TABLE lams_auth.user_roles (
    user_id UNIQUEIDENTIFIER NOT NULL,
    role_code VARCHAR(32) NOT NULL,
    CONSTRAINT PK_lams_auth_user_roles PRIMARY KEY (user_id, role_code),
    CONSTRAINT FK_lams_auth_user_roles_account FOREIGN KEY (user_id)
        REFERENCES lams_auth.accounts (user_id) ON DELETE CASCADE,
    CONSTRAINT FK_lams_auth_user_roles_role FOREIGN KEY (role_code)
        REFERENCES lams_auth.roles (role_code)
);
GO

CREATE TABLE lams_auth.refresh_tokens (
    token_hash CHAR(43) NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    family_id UNIQUEIDENTIFIER NOT NULL,
    expires_at DATETIME2(3) NOT NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_lams_auth_refresh_created DEFAULT SYSUTCDATETIME(),
    revoked_at DATETIME2(3) NULL,
    CONSTRAINT PK_lams_auth_refresh_tokens PRIMARY KEY (token_hash),
    CONSTRAINT FK_lams_auth_refresh_tokens_account FOREIGN KEY (user_id)
        REFERENCES lams_auth.accounts (user_id) ON DELETE CASCADE
);
GO

CREATE INDEX IX_lams_auth_refresh_tokens_family ON lams_auth.refresh_tokens (family_id, revoked_at);
CREATE INDEX IX_lams_auth_refresh_tokens_user ON lams_auth.refresh_tokens (user_id, expires_at);
GO

CREATE TABLE lams_auth.action_tokens (
    token_hash CHAR(43) NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    purpose VARCHAR(24) NOT NULL,
    expires_at DATETIME2(3) NOT NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_lams_auth_action_tokens_created DEFAULT SYSUTCDATETIME(),
    consumed_at DATETIME2(3) NULL,
    CONSTRAINT PK_lams_auth_action_tokens PRIMARY KEY (token_hash),
    CONSTRAINT FK_lams_auth_action_tokens_account FOREIGN KEY (user_id)
        REFERENCES lams_auth.accounts (user_id) ON DELETE CASCADE,
    CONSTRAINT CK_lams_auth_action_tokens_purpose CHECK (purpose IN ('VERIFY_EMAIL', 'PASSWORD_RESET'))
);
GO

CREATE INDEX IX_lams_auth_action_tokens_user ON lams_auth.action_tokens (user_id, purpose, expires_at);
GO

CREATE TABLE lams_auth.login_history (
    login_id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_lams_auth_login_id DEFAULT NEWID(),
    user_id UNIQUEIDENTIFIER NULL,
    email_hash CHAR(43) NOT NULL,
    succeeded BIT NOT NULL,
    failure_reason VARCHAR(32) NULL,
    ip_address VARCHAR(45) NULL,
    user_agent NVARCHAR(256) NULL,
    login_at DATETIME2(3) NOT NULL CONSTRAINT DF_lams_auth_login_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_lams_auth_login_history PRIMARY KEY (login_id),
    CONSTRAINT FK_lams_auth_login_history_account FOREIGN KEY (user_id)
        REFERENCES lams_auth.accounts (user_id)
);
GO

CREATE INDEX IX_lams_auth_login_history_user_time ON lams_auth.login_history (user_id, login_at DESC);
CREATE INDEX IX_lams_auth_login_history_email_time ON lams_auth.login_history (email_hash, login_at DESC);
GO

CREATE TABLE lams_auth.activity_logs (
    activity_id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_lams_auth_activity_id DEFAULT NEWID(),
    user_id UNIQUEIDENTIFIER NULL,
    activity_type VARCHAR(48) NOT NULL,
    description NVARCHAR(240) NOT NULL,
    ip_address VARCHAR(45) NULL,
    user_agent NVARCHAR(256) NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_lams_auth_activity_created DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_lams_auth_activity_logs PRIMARY KEY (activity_id),
    CONSTRAINT FK_lams_auth_activity_logs_account FOREIGN KEY (user_id)
        REFERENCES lams_auth.accounts (user_id)
);
GO

CREATE INDEX IX_lams_auth_activity_user_time ON lams_auth.activity_logs (user_id, created_at DESC);
GO
