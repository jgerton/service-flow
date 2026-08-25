ALTER TABLE technicians
    ADD COLUMN skills_revision BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT technicians_skills_revision_non_negative CHECK (skills_revision >= 0);

CREATE TABLE technician_skills (
    technician_id UUID NOT NULL REFERENCES technicians(id) ON DELETE CASCADE,
    skill VARCHAR(50) NOT NULL,
    PRIMARY KEY (technician_id, skill),
    CONSTRAINT technician_skills_skill_valid CHECK (
        skill IN ('APPLIANCE_REPAIR', 'CARPENTRY', 'ELECTRICAL', 'HVAC', 'PLUMBING')
    )
);

CREATE INDEX idx_technician_skills_skill_technician
    ON technician_skills (skill, technician_id);
