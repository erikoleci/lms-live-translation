-- Staff accounts: SUPERADMIN creates ADMINs, every ADMIN creates the TEACHERs of its institution.
-- Students never have an account (they join with a code). The first SUPERADMIN is created at startup
-- from ZANA_SUPERADMIN_EMAIL / ZANA_SUPERADMIN_PASSWORD (see SuperadminBootstrap).
CREATE TABLE app_user (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email                 VARCHAR(255) NOT NULL UNIQUE,          -- always stored lowercase
    password_hash         VARCHAR(255) NOT NULL,
    full_name             VARCHAR(255) NOT NULL,
    role                  VARCHAR(16)  NOT NULL CHECK (role IN ('SUPERADMIN', 'ADMIN', 'TEACHER')),
    institution           VARCHAR(255),
    admin_id              UUID REFERENCES app_user(id),          -- the admin a teacher belongs to
    active                BOOLEAN      NOT NULL DEFAULT TRUE,
    must_change_password  BOOLEAN      NOT NULL DEFAULT TRUE,
    token_version         INTEGER      NOT NULL DEFAULT 0,       -- bumped to sign out every device
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_login_at         TIMESTAMPTZ,
    CONSTRAINT teacher_has_admin CHECK ((role = 'TEACHER') = (admin_id IS NOT NULL))
);
CREATE INDEX idx_app_user_admin ON app_user(admin_id);
