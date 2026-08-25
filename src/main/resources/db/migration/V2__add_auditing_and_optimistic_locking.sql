ALTER TABLE customers
    ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT customers_version_non_negative CHECK (version >= 0);

ALTER TABLE technicians
    ADD COLUMN updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT technicians_version_non_negative CHECK (version >= 0);

ALTER TABLE work_orders
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT work_orders_version_non_negative CHECK (version >= 0);
