package com.jon.serviceflow.customer.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.OptimisticLockException;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.support.TransactionTemplate;

class CustomerRepositoryIT extends PostgreSQLIntegrationTest {

    @Autowired private CustomerRepository repository;

    @Autowired private EntityManager entityManager;

    @Autowired private TransactionTemplate transactions;

    @BeforeEach
    void cleanCustomers() {
        repository.deleteAll();
    }

    @Test
    void mapsSchemaAuditFieldsAndNormalizedUniqueEmail() {
        Customer customer = repository.saveAndFlush(customer("schema@example.com", "Schema", "Test"));

        assertThat(customer.getId()).isNotNull();
        assertThat(customer.getCreatedAt()).isNotNull();
        assertThat(customer.getUpdatedAt()).isNotNull();
        assertThat(customer.getVersion()).isZero();
        assertThat(customer.isActive()).isTrue();

        assertThatThrownBy(() -> repository.saveAndFlush(customer("schema@example.com", "Other", "Person")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void composedSearchMatchesAllContactFieldsAndActiveState() {
        Customer inactive = customer("inactive@example.com", "Grace", "Hopper");
        inactive.deactivate();
        repository.save(inactive);
        repository.save(customer("ada@example.com", "Ada", "Lovelace"));
        repository.save(customer("phone@example.com", "Phone", "Match"));
        repository.flush();

        var byName = repository.findAll(
                CustomerSpecifications.matches("LOVE")
                        .and(CustomerSpecifications.hasActiveState(true)),
                PageRequest.of(0, 10, Sort.by("id")));
        var byEmail = repository.findAll(CustomerSpecifications.matches("inactive@"));
        var byPhone = repository.findAll(CustomerSpecifications.matches("0100"));
        var literalWildcard = repository.findAll(CustomerSpecifications.matches("%"));

        assertThat(byName).extracting(Customer::getEmail).containsExactly("ada@example.com");
        assertThat(byEmail).extracting(Customer::getEmail).containsExactly("inactive@example.com");
        assertThat(byPhone).hasSize(3);
        assertThat(literalWildcard).isEmpty();
    }

    @Test
    void optimisticLockRejectsStaleUpdate() {
        UUID id = repository.saveAndFlush(customer("locking@example.com", "Lock", "Test"))
                .getId();

        Customer firstWriter = transactions.execute(status -> entityManager.find(Customer.class, id));
        Customer staleWriter = transactions.execute(status -> entityManager.find(Customer.class, id));

        firstWriter.changeContactDetails(
                "First", "Writer", "locking@example.com", "907-555-0200");
        transactions.executeWithoutResult(status -> {
            entityManager.merge(firstWriter);
            entityManager.flush();
        });

        staleWriter.changeContactDetails(
                "Stale", "Writer", "locking@example.com", "907-555-0300");
        assertThatThrownBy(() -> transactions.executeWithoutResult(status -> {
                    entityManager.merge(staleWriter);
                    entityManager.flush();
                }))
                .isInstanceOfAny(
                        OptimisticLockException.class,
                        ObjectOptimisticLockingFailureException.class);

        Customer persisted = repository.findById(id).orElseThrow();
        assertThat(persisted.getFirstName()).isEqualTo("First");
        assertThat(persisted.getVersion()).isEqualTo(1);
    }

    private static Customer customer(String email, String firstName, String lastName) {
        return new Customer(
                UUID.randomUUID(), firstName, lastName, email, "907-555-0100");
    }
}
