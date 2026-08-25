package com.jon.serviceflow.customer.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.jon.serviceflow.common.api.SortExpressionNormalizer;
import com.jon.serviceflow.customer.domain.Customer;
import java.util.UUID;
import java.util.List;
import org.junit.jupiter.api.Test;

class CustomerServiceTest {

    @Test
    void emailNormalizationIsLocaleIndependentAndTrimsWhitespace() {
        assertThat(CustomerService.normalizeEmail("  ADA.LOVELACE@Example.COM  "))
                .isEqualTo("ada.lovelace@example.com");
    }

    @Test
    void newCustomerStartsActiveAndLifecycleCommandsAreIdempotent() {
        Customer customer = customer();

        assertThat(customer.isActive()).isTrue();
        customer.deactivate();
        customer.deactivate();
        assertThat(customer.isActive()).isFalse();
        customer.activate();
        customer.activate();
        assertThat(customer.isActive()).isTrue();
    }

    @Test
    void contactDetailsCanChangeWithoutChangingIdentityOrActiveState() {
        Customer customer = customer();
        UUID id = customer.getId();

        customer.changeContactDetails(
                "Augusta", "Lovelace", "augusta@example.com", "907-555-0200");

        assertThat(customer.getId()).isEqualTo(id);
        assertThat(customer.getFirstName()).isEqualTo("Augusta");
        assertThat(customer.getLastName()).isEqualTo("Lovelace");
        assertThat(customer.getEmail()).isEqualTo("augusta@example.com");
        assertThat(customer.getPhone()).isEqualTo("907-555-0200");
        assertThat(customer.isActive()).isTrue();
    }

    @Test
    void reconstructsCommaSeparatedSortExpressionsSplitByWebBinding() {
        assertThat(SortExpressionNormalizer.normalize(
                        List.of("lastName", "desc", "email", "asc")))
                .containsExactly("lastName,desc", "email,asc");
        assertThat(SortExpressionNormalizer.normalize(
                        List.of("lastName,desc", "firstName")))
                .containsExactly("lastName,desc", "firstName");
    }

    private static Customer customer() {
        return new Customer(
                UUID.randomUUID(), "Ada", "Lovelace", "ada@example.com", "907-555-0100");
    }
}
