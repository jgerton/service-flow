package com.jon.serviceflow.workorder.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.jon.serviceflow.workorder.domain.WorkOrder;
import com.jon.serviceflow.workorder.persistence.WorkOrderRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RepositoryWorkOrderScheduleConflictCheckerTest {

    @Test
    void returnsTheFirstConflictFromTheRepositoriesDeterministicOrder() {
        WorkOrderRepository repository = mock(WorkOrderRepository.class);
        WorkOrder first = mock(WorkOrder.class);
        WorkOrder second = mock(WorkOrder.class);
        UUID technicianId = UUID.randomUUID();
        UUID excludedId = UUID.randomUUID();
        UUID firstId = UUID.randomUUID();
        OffsetDateTime start = OffsetDateTime.parse("2026-09-02T09:00:00Z");
        OffsetDateTime end = start.plusHours(2);
        when(first.getId()).thenReturn(firstId);
        when(repository.findSchedulingConflicts(technicianId, start, end, excludedId))
                .thenReturn(List.of(first, second));

        var checker = new RepositoryWorkOrderScheduleConflictChecker(repository);

        assertThat(checker.findConflict(technicianId, start, end, excludedId))
                .contains(firstId);
    }
}
