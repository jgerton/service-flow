package com.jon.serviceflow.technician.application;

import com.jon.serviceflow.common.api.ApiException;
import com.jon.serviceflow.common.api.ErrorCode;
import com.jon.serviceflow.common.api.PageRequestFactory;
import com.jon.serviceflow.common.api.PageResponse;
import com.jon.serviceflow.common.api.ResourceNotFoundException;
import com.jon.serviceflow.common.api.SortExpressionNormalizer;
import com.jon.serviceflow.common.persistence.DatabaseConstraint;
import com.jon.serviceflow.technician.api.TechnicianCreateRequest;
import com.jon.serviceflow.technician.api.TechnicianMapper;
import com.jon.serviceflow.technician.api.TechnicianResponse;
import com.jon.serviceflow.technician.api.TechnicianUpdateRequest;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TechnicianService {

    private static final String EMAIL_UNIQUE_CONSTRAINT = "technicians_email_key";

    private static final Set<String> SORT_PROPERTIES = Set.of("firstName", "lastName", "email", "createdAt");
    private static final Sort DEFAULT_SORT = Sort.by("lastName", "firstName", "id");

    private final TechnicianRepository repository;
    private final TechnicianMapper mapper;

    public TechnicianService(TechnicianRepository repository, TechnicianMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    public TechnicianResponse create(TechnicianCreateRequest request) {
        String email = normalizeEmail(request.email());
        ensureEmailAvailable(email, null);
        Technician technician = new Technician(
                UUID.randomUUID(),
                normalizeText(request.firstName()),
                normalizeText(request.lastName()),
                email,
                normalizeText(request.phone()),
                request.skills());
        return mapper.toDto(saveAndFlush(technician));
    }

    @Transactional(readOnly = true)
    public TechnicianResponse get(UUID id) {
        return mapper.toDto(requireTechnician(id));
    }

    public TechnicianResponse update(UUID id, TechnicianUpdateRequest request) {
        Technician technician = requireTechnician(id);
        ensureCurrentVersion(technician, request.version());
        String email = normalizeEmail(request.email());
        ensureEmailAvailable(email, id);
        technician.update(
                normalizeText(request.firstName()),
                normalizeText(request.lastName()),
                email,
                normalizeText(request.phone()),
                request.skills());
        return mapper.toDto(saveAndFlush(technician));
    }

    @Transactional(readOnly = true)
    public PageResponse<TechnicianResponse> search(
            String query,
            Boolean active,
            TechnicianSkill skill,
            Integer page,
            Integer size,
            List<String> sort) {
        Pageable pageable = PageRequestFactory.create(
                page, size, SortExpressionNormalizer.normalize(sort), SORT_PROPERTIES, DEFAULT_SORT);
        return PageResponse.from(repository.search(likeQuery(query), active, skill, pageable), mapper::toDto);
    }

    public TechnicianResponse activate(UUID id) {
        Technician technician = requireTechnician(id);
        if (!technician.isActive()) {
            technician.activate();
            repository.flush();
        }
        return mapper.toDto(technician);
    }

    public TechnicianResponse deactivate(UUID id) {
        Technician technician = requireTechnician(id);
        if (technician.isActive()) {
            technician.deactivate();
            repository.flush();
        }
        return mapper.toDto(technician);
    }

    private Technician requireTechnician(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Technician", id));
    }

    private void ensureEmailAvailable(String email, UUID currentId) {
        boolean exists = currentId == null
                ? repository.existsByEmail(email)
                : repository.existsByEmailAndIdNot(email, currentId);
        if (exists) {
            throw duplicateEmail();
        }
    }

    private Technician saveAndFlush(Technician technician) {
        try {
            return repository.saveAndFlush(technician);
        } catch (ObjectOptimisticLockingFailureException exception) {
            throw new ApiException(
                    ErrorCode.CONCURRENT_MODIFICATION,
                    "The technician was changed by another request. Refresh it and retry.");
        } catch (DataIntegrityViolationException exception) {
            if (DatabaseConstraint.isNamed(exception, EMAIL_UNIQUE_CONSTRAINT)) {
                throw duplicateEmail();
            }
            throw exception;
        }
    }

    private static void ensureCurrentVersion(Technician technician, long expectedVersion) {
        if (technician.getVersion() != expectedVersion) {
            throw new ApiException(
                    ErrorCode.CONCURRENT_MODIFICATION,
                    "The technician was changed by another request. Refresh it and retry.");
        }
    }

    private static ApiException duplicateEmail() {
        return new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS, "A technician with that email already exists.");
    }

    private static String normalizeEmail(String email) {
        return normalizeText(email).toLowerCase(Locale.ROOT);
    }

    private static String normalizeText(String value) {
        return value.trim();
    }

    private static String likeQuery(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        String escaped = query.trim().toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escaped + "%";
    }
}
