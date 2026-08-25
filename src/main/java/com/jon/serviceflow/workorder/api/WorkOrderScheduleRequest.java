package com.jon.serviceflow.workorder.api;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;

public record WorkOrderScheduleRequest(
        @NotNull @Schema(description = "Inclusive schedule start", example = "2026-09-02T09:00:00-08:00") OffsetDateTime scheduledStart,
        @NotNull @Schema(description = "Exclusive schedule end", example = "2026-09-02T11:00:00-08:00") OffsetDateTime scheduledEnd) {

    @JsonIgnore
    @AssertTrue(message = "scheduledEnd must be after scheduledStart")
    public boolean isScheduleRangeValid() {
        return scheduledStart == null || scheduledEnd == null || scheduledEnd.isAfter(scheduledStart);
    }
}
