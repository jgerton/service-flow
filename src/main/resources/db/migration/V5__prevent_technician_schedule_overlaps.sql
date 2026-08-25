CREATE EXTENSION IF NOT EXISTS btree_gist;

ALTER TABLE work_orders
    ADD CONSTRAINT work_orders_technician_schedule_excl
    EXCLUDE USING gist (
        technician_id WITH =,
        tstzrange(scheduled_start, scheduled_end, '[)') WITH &&
    )
    WHERE (
        status <> 'CANCELLED'
        AND scheduled_start IS NOT NULL
        AND scheduled_end IS NOT NULL
    );
