CREATE TABLE users (
    id uuid PRIMARY KEY,
    username varchar(64) NOT NULL,
    password_hash varchar(60) NOT NULL,
    role varchar(20) NOT NULL,
    active boolean NOT NULL DEFAULT true,
    worker_id uuid REFERENCES workers (id),
    created_at timestamp with time zone NOT NULL,
    CONSTRAINT uq_users_username UNIQUE (username),
    CONSTRAINT uq_users_worker UNIQUE (worker_id),
    CONSTRAINT ck_users_username CHECK (username ~ '^[a-z0-9][a-z0-9._-]{2,63}$'),
    CONSTRAINT ck_users_password_hash CHECK (password_hash ~ '^\$2[aby]\$(0[4-9]|[12][0-9]|3[01])\$[./A-Za-z0-9]{53}$'),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMINISTRATOR', 'WORKER', 'HUMAN_RESOURCES')),
    CONSTRAINT ck_users_worker_role CHECK (role <> 'WORKER' OR worker_id IS NOT NULL)
);

CREATE INDEX ix_users_role_active ON users (role, active);

ALTER TABLE attendance_corrections
    ADD COLUMN corrected_by_user_id uuid REFERENCES users (id);

CREATE INDEX ix_corrections_actor ON attendance_corrections (corrected_by_user_id)
    WHERE corrected_by_user_id IS NOT NULL;
