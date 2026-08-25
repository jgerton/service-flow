ALTER TABLE work_orders
    ADD COLUMN completed_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN required_skills_revision BIGINT NOT NULL DEFAULT 0,
    DROP CONSTRAINT work_orders_schedule_range;

-- V1 deliberately allowed partial schedules and did not tie lifecycle status to
-- assignment. Normalize those legacy states before validating the stronger M2
-- invariants. A complete historical assignment is retained wherever possible.
UPDATE work_orders
SET scheduled_start = NULL,
    scheduled_end = NULL
WHERE (scheduled_start IS NULL) <> (scheduled_end IS NULL)
   OR (scheduled_start IS NOT NULL AND technician_id IS NULL)
   OR status = 'NEW';

UPDATE work_orders
SET status = 'NEW',
    scheduled_start = NULL,
    scheduled_end = NULL
WHERE status IN ('SCHEDULED', 'IN_PROGRESS', 'COMPLETED')
  AND (technician_id IS NULL OR scheduled_start IS NULL OR scheduled_end IS NULL);

UPDATE work_orders
SET completed_at = updated_at
WHERE status = 'COMPLETED';

ALTER TABLE work_orders
    ADD CONSTRAINT work_orders_schedule_range CHECK (
        (scheduled_start IS NULL AND scheduled_end IS NULL)
        OR (scheduled_start IS NOT NULL AND scheduled_end IS NOT NULL AND scheduled_end > scheduled_start)
    ),
    ADD CONSTRAINT work_orders_schedule_requires_technician CHECK (
        scheduled_start IS NULL OR technician_id IS NOT NULL
    ),
    ADD CONSTRAINT work_orders_new_is_unscheduled CHECK (
        status <> 'NEW' OR scheduled_start IS NULL
    ),
    ADD CONSTRAINT work_orders_completed_at_consistent CHECK (
        (status = 'COMPLETED' AND completed_at IS NOT NULL)
        OR (status <> 'COMPLETED' AND completed_at IS NULL)
    ),
    ADD CONSTRAINT work_orders_active_lifecycle_assignment CHECK (
        status NOT IN ('SCHEDULED', 'IN_PROGRESS', 'COMPLETED')
        OR (technician_id IS NOT NULL AND scheduled_start IS NOT NULL AND scheduled_end IS NOT NULL)
    ),
    ADD CONSTRAINT work_orders_required_skills_revision_non_negative CHECK (
        required_skills_revision >= 0
    );

CREATE TABLE work_order_required_skills (
    work_order_id UUID NOT NULL REFERENCES work_orders(id) ON DELETE CASCADE,
    skill VARCHAR(50) NOT NULL,
    PRIMARY KEY (work_order_id, skill),
    CONSTRAINT work_order_required_skills_skill_valid CHECK (
        skill IN ('APPLIANCE_REPAIR', 'CARPENTRY', 'ELECTRICAL', 'HVAC', 'PLUMBING')
    )
);

CREATE INDEX idx_work_order_required_skills_skill_work_order
    ON work_order_required_skills (skill, work_order_id);
