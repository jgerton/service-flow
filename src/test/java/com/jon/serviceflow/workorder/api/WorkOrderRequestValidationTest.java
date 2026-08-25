package com.jon.serviceflow.workorder.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.jon.serviceflow.technician.domain.TechnicianSkill;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class WorkOrderRequestValidationTest {

    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    void acceptsMinimalAndFullyScheduledCreateRequests() {
        assertThat(validator.validate(create(null, null, null))).isEmpty();

        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T09:00:00-08:00");
        assertThat(validator.validate(create(
                        UUID.randomUUID(), start, start.plusHours(2))))
                .isEmpty();
    }

    @Test
    void rejectsMissingIdentifiersTextAndSkills() {
        WorkOrderCreateRequest request = new WorkOrderCreateRequest(
                null, " ", "x".repeat(4001), " ", Set.of(), null, null, null);

        assertThat(paths(validator.validate(request)))
                .contains("customerId", "title", "description", "serviceAddress", "requiredSkills");

        WorkOrderAssignRequest assignment = new WorkOrderAssignRequest(null, null, null);
        assertThat(paths(validator.validate(assignment))).contains("technicianId");
    }

    @Test
    void rejectsPartialScheduleAndScheduleWithoutTechnician() {
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T09:00:00-08:00");

        assertThat(paths(validator.validate(create(null, start, null))))
                .contains("scheduleComplete", "scheduledTechnicianPresent");
        assertThat(paths(validator.validate(new WorkOrderAssignRequest(
                        UUID.randomUUID(), start, null))))
                .contains("scheduleComplete");
    }

    @Test
    void rejectsNonIncreasingScheduleRanges() {
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T09:00:00-08:00");

        assertThat(paths(validator.validate(create(
                        UUID.randomUUID(), start, start))))
                .contains("scheduleRangeValid");
        assertThat(paths(validator.validate(new WorkOrderScheduleRequest(
                        start, start.minusMinutes(1)))))
                .contains("scheduleRangeValid");
    }

    @Test
    void scheduleCommandRequiresBothTimestamps() {
        assertThat(paths(validator.validate(new WorkOrderScheduleRequest(null, null))))
                .contains("scheduledStart", "scheduledEnd");
    }

    @Test
    void updateRequiresCurrentNonnegativeVersion() {
        WorkOrderUpdateRequest missingVersion = update(null);
        WorkOrderUpdateRequest negativeVersion = update(-1L);

        assertThat(paths(validator.validate(missingVersion))).contains("version");
        assertThat(paths(validator.validate(negativeVersion))).contains("version");
        assertThat(validator.validate(update(0L))).isEmpty();
    }

    private static WorkOrderCreateRequest create(
            UUID technicianId, OffsetDateTime start, OffsetDateTime end) {
        return new WorkOrderCreateRequest(
                UUID.randomUUID(),
                "Replace failed water heater",
                "Customer reports no hot water.",
                "123 Example Ave, Anchorage, AK 99501",
                Set.of(TechnicianSkill.PLUMBING),
                technicianId,
                start,
                end);
    }

    private static WorkOrderUpdateRequest update(Long version) {
        return new WorkOrderUpdateRequest(
                UUID.randomUUID(),
                "Replace failed water heater",
                null,
                "123 Example Ave, Anchorage, AK 99501",
                Set.of(TechnicianSkill.PLUMBING),
                version);
    }

    private static Set<String> paths(Set<? extends ConstraintViolation<?>> violations) {
        return violations.stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(java.util.stream.Collectors.toSet());
    }
}
