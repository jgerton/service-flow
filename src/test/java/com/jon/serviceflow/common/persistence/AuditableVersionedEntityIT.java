package com.jon.serviceflow.common.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Id;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.Table;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.support.TransactionTemplate;

class AuditableVersionedEntityIT extends PostgreSQLIntegrationTest {

    @Autowired private EntityManager entityManager;

    @Autowired private TransactionTemplate transactions;

    @Test
    void hibernateValidatesMappingAndRejectsAStaleUpdate() {
        UUID customerId = transactions.execute(status -> createCustomer());

        OptimisticLockCustomer firstWriter =
                transactions.execute(status -> entityManager.find(OptimisticLockCustomer.class, customerId));
        OptimisticLockCustomer staleWriter =
                transactions.execute(status -> entityManager.find(OptimisticLockCustomer.class, customerId));

        assertThat(firstWriter).isNotNull();
        assertThat(staleWriter).isNotNull();
        assertThat(firstWriter.getVersion()).isZero();
        assertThat(firstWriter.getCreatedAt()).isNotNull();
        assertThat(firstWriter.getUpdatedAt()).isNotNull();

        firstWriter.setPhone("907-555-0101");
        transactions.executeWithoutResult(
                status -> {
                    entityManager.merge(firstWriter);
                    entityManager.flush();
                });

        staleWriter.setPhone("907-555-0102");
        assertThatThrownBy(
                        () ->
                                transactions.executeWithoutResult(
                                        status -> {
                                            entityManager.merge(staleWriter);
                                            entityManager.flush();
                                        }))
                .isInstanceOfAny(
                        OptimisticLockException.class,
                        ObjectOptimisticLockingFailureException.class);

        OptimisticLockCustomer persisted =
                transactions.execute(status -> entityManager.find(OptimisticLockCustomer.class, customerId));
        assertThat(persisted.getPhone()).isEqualTo("907-555-0101");
        assertThat(persisted.getVersion()).isEqualTo(1);
        assertThat(persisted.getUpdatedAt()).isAfterOrEqualTo(persisted.getCreatedAt());
    }

    private UUID createCustomer() {
        OptimisticLockCustomer customer =
                new OptimisticLockCustomer(
                        UUID.randomUUID(),
                        "Test",
                        "Customer",
                        "optimistic-lock-" + UUID.randomUUID() + "@example.com",
                        "907-555-0100");
        entityManager.persist(customer);
        entityManager.flush();
        return customer.getId();
    }

    @Entity(name = "OptimisticLockCustomer")
    @Table(name = "customers")
    static class OptimisticLockCustomer extends AuditableVersionedEntity {

        @Id private UUID id;

        @Column(name = "first_name", nullable = false, length = 100)
        private String firstName;

        @Column(name = "last_name", nullable = false, length = 100)
        private String lastName;

        @Column(nullable = false, length = 255)
        private String email;

        @Column(nullable = false, length = 30)
        private String phone;

        @Column(nullable = false)
        private boolean active = true;

        protected OptimisticLockCustomer() {}

        OptimisticLockCustomer(
                UUID id, String firstName, String lastName, String email, String phone) {
            this.id = id;
            this.firstName = firstName;
            this.lastName = lastName;
            this.email = email;
            this.phone = phone;
        }

        UUID getId() {
            return id;
        }

        String getPhone() {
            return phone;
        }

        void setPhone(String phone) {
            this.phone = phone;
        }
    }
}
