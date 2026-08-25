package com.jon.serviceflow.workorder.api;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.UUID;

public record WorkOrderAssignRequest(
        @NotNull @Schema(description = "Active technician UUID; technician skills must cover every required skill") UUID technicianId,
        @Schema(description = "Optional schedule start; must be paired with scheduledEnd", example = "2026-09-02T09:00:00-08:00") OffsetDateTime scheduledStart,
        @Schema(description = "Optional exclusive schedule end; must be after scheduledStart", example = "2026-09-02T11:00:00-08:00") OffsetDateTime scheduledEnd) {

    @JsonIgnore
    @AssertTrue(message = "scheduledStart and scheduledEnd must either both be provided or both be omitted")
    public boolean isScheduleComplete() {
        return (scheduledStart == null) == (scheduledEnd == null);
    }

    @JsonIgnore
    @AssertTrue(message = "scheduledEnd must be after scheduledStart")
    public boolean isScheduleRangeValid() {
        return scheduledStart == null || scheduledEnd == null || scheduledEnd.isAfter(scheduledStart);
    }
}
