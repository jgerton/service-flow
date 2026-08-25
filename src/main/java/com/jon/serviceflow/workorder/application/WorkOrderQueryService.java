package com.jon.serviceflow.workorder.application;

import com.jon.serviceflow.common.api.InvalidPageRequestException;
import com.jon.serviceflow.common.api.PageRequestFactory;
import com.jon.serviceflow.common.api.PageResponse;
import com.jon.serviceflow.common.api.SortExpressionNormalizer;
import com.jon.serviceflow.workorder.WorkOrderStatus;
import com.jon.serviceflow.workorder.api.WorkOrderMapper;
import com.jon.serviceflow.workorder.api.WorkOrderResponse;
import com.jon.serviceflow.workorder.domain.WorkOrder;
import com.jon.serviceflow.workorder.persistence.WorkOrderRepository;
import com.jon.serviceflow.workorder.persistence.WorkOrderSpecifications;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class WorkOrderQueryService {

    private static final Set<String> SORT_PROPERTIES = Set.of(
            "id", "title", "status", "scheduledStart", "scheduledEnd", "createdAt", "updatedAt");
    private static final Sort DEFAULT_SORT = Sort.by(
            Sort.Order.desc("createdAt"), Sort.Order.asc("id"));

    private final WorkOrderRepository repository;
    private final WorkOrderMapper mapper;

    public WorkOrderQueryService(WorkOrderRepository repository, WorkOrderMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    public PageResponse<WorkOrderResponse> search(
            WorkOrderStatus status,
            UUID customerId,
            UUID technicianId,
            String from,
            String to,
            Boolean unassigned,
            Integer page,
            Integer size,
            List<String> sort) {
        OffsetDateTime parsedFrom = parseDateTime("from", from);
        OffsetDateTime parsedTo = parseDateTime("to", to);
        validateWindow(parsedFrom, parsedTo);
        Pageable pageable = PageRequestFactory.create(
                page, size, SortExpressionNormalizer.normalize(sort), SORT_PROPERTIES, DEFAULT_SORT);
        Specification<WorkOrder> specification = Specification.<WorkOrder>unrestricted()
                .and(WorkOrderSpecifications.hasStatus(status))
                .and(WorkOrderSpecifications.hasCustomer(customerId))
                .and(WorkOrderSpecifications.hasTechnician(technicianId))
                .and(WorkOrderSpecifications.hasAssignmentState(unassigned))
                .and(WorkOrderSpecifications.intersects(parsedFrom, parsedTo));
        return PageResponse.from(repository.findAll(specification, pageable), mapper::toDto);
    }

    static OffsetDateTime parseDateTime(String field, String value) {
        if (value == null) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value);
        } catch (DateTimeParseException exception) {
            throw new InvalidPageRequestException(field, "must be an ISO-8601 date-time with an offset");
        }
    }

    static void validateWindow(OffsetDateTime from, OffsetDateTime to) {
        if (from != null && to != null && !to.isAfter(from)) {
            throw new InvalidPageRequestException("to", "must be after from");
        }
    }
}
