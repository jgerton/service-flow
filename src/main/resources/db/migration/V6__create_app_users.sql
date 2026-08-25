CREATE TABLE app_users (
    id UUID PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(30) NOT NULL,
    technician_id UUID UNIQUE REFERENCES technicians(id),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT app_users_email_normalized CHECK (
        email <> '' AND email = lower(btrim(email))
    ),
    CONSTRAINT app_users_password_hash_bcrypt CHECK (
        password_hash ~ '^\$2[aby]\$(0[4-9]|[12][0-9]|3[01])\$[./A-Za-z0-9]{53}$'
    ),
    CONSTRAINT app_users_role_valid CHECK (
        role IN ('ADMIN', 'DISPATCHER', 'TECHNICIAN')
    ),
    CONSTRAINT app_users_role_technician_consistent CHECK (
        (role = 'TECHNICIAN' AND technician_id IS NOT NULL)
        OR (role IN ('ADMIN', 'DISPATCHER') AND technician_id IS NULL)
    ),
    CONSTRAINT app_users_version_non_negative CHECK (version >= 0)
);
