package com.jon.serviceflow.customer.application;

import com.jon.serviceflow.common.api.ApiException;
import com.jon.serviceflow.common.api.ErrorCode;
import com.jon.serviceflow.common.api.PageRequestFactory;
import com.jon.serviceflow.common.api.PageResponse;
import com.jon.serviceflow.common.api.ResourceNotFoundException;
import com.jon.serviceflow.common.api.SortExpressionNormalizer;
import com.jon.serviceflow.common.persistence.DatabaseConstraint;
import com.jon.serviceflow.customer.api.CustomerMapper;
import com.jon.serviceflow.customer.api.CustomerRequest;
import com.jon.serviceflow.customer.api.CustomerResponse;
import com.jon.serviceflow.customer.api.CustomerUpdateRequest;
import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.customer.persistence.CustomerRepository;
import com.jon.serviceflow.customer.persistence.CustomerSpecifications;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CustomerService {

    private static final String EMAIL_UNIQUE_CONSTRAINT = "customers_email_key";

    private static final Set<String> SORT_PROPERTIES =
            Set.of("id", "firstName", "lastName", "email", "createdAt", "updatedAt");
    private static final Sort DEFAULT_SORT = Sort.by(
            Sort.Order.asc("lastName"), Sort.Order.asc("firstName"), Sort.Order.asc("id"));

    private final CustomerRepository repository;
    private final CustomerMapper mapper;

    public CustomerService(CustomerRepository repository, CustomerMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Transactional
    public CustomerResponse create(CustomerRequest request) {
        String email = normalizeEmail(request.email());
        if (repository.existsByEmail(email)) {
            throw new CustomerEmailAlreadyExistsException();
        }
        Customer customer = new Customer(
                UUID.randomUUID(),
                request.firstName().trim(),
                request.lastName().trim(),
                email,
                request.phone().trim());
        try {
            return mapper.toDto(repository.saveAndFlush(customer));
        } catch (DataIntegrityViolationException exception) {
            throw translateIntegrityFailure(exception);
        }
    }

    public CustomerResponse get(UUID id) {
        return mapper.toDto(find(id));
    }

    @Transactional
    public CustomerResponse update(UUID id, CustomerUpdateRequest request) {
        Customer customer = find(id);
        if (customer.getVersion() != request.version()) {
            throw concurrentModification();
        }
        String email = normalizeEmail(request.email());
        if (repository.existsByEmailAndIdNot(email, id)) {
            throw new CustomerEmailAlreadyExistsException();
        }
        customer.changeContactDetails(
                request.firstName().trim(),
                request.lastName().trim(),
                email,
                request.phone().trim());
        return mapper.toDto(saveUpdated(customer));
    }

    public PageResponse<CustomerResponse> search(
            String query,
            Boolean active,
            Integer page,
            Integer size,
            List<String> sort) {
        Pageable pageable = PageRequestFactory.create(
                page, size, SortExpressionNormalizer.normalize(sort), SORT_PROPERTIES, DEFAULT_SORT);
        Specification<Customer> specification = Specification.<Customer>unrestricted()
                .and(CustomerSpecifications.matches(query))
                .and(CustomerSpecifications.hasActiveState(active));
        return PageResponse.from(repository.findAll(specification, pageable), mapper::toDto);
    }

    @Transactional
    public CustomerResponse activate(UUID id) {
        Customer customer = find(id);
        customer.activate();
        return mapper.toDto(repository.saveAndFlush(customer));
    }

    @Transactional
    public CustomerResponse deactivate(UUID id) {
        Customer customer = find(id);
        customer.deactivate();
        return mapper.toDto(repository.saveAndFlush(customer));
    }

    private Customer find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Customer", id));
    }

    static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private Customer saveUpdated(Customer customer) {
        try {
            return repository.saveAndFlush(customer);
        } catch (ObjectOptimisticLockingFailureException exception) {
            throw concurrentModification();
        } catch (DataIntegrityViolationException exception) {
            throw translateIntegrityFailure(exception);
        }
    }

    private static RuntimeException translateIntegrityFailure(DataIntegrityViolationException exception) {
        if (DatabaseConstraint.isNamed(exception, EMAIL_UNIQUE_CONSTRAINT)) {
            return new CustomerEmailAlreadyExistsException();
        }
        return exception;
    }

    private static ApiException concurrentModification() {
        return new ApiException(
                ErrorCode.CONCURRENT_MODIFICATION,
                "The customer was changed by another request. Refresh it and retry.");
    }
}
