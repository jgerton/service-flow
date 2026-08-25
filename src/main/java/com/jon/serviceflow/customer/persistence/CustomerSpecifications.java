package com.jon.serviceflow.customer.persistence;

import com.jon.serviceflow.customer.domain.Customer;
import jakarta.persistence.criteria.Expression;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

public final class CustomerSpecifications {

    private CustomerSpecifications() {}

    public static Specification<Customer> matches(String query) {
        if (query == null || query.isBlank()) {
            return Specification.unrestricted();
        }
        String pattern = "%" + escape(query.trim().toLowerCase(Locale.ROOT)) + "%";
        return (root, criteriaQuery, builder) -> {
            Expression<String> firstName = builder.lower(root.get("firstName"));
            Expression<String> lastName = builder.lower(root.get("lastName"));
            Expression<String> email = builder.lower(root.get("email"));
            Expression<String> phone = builder.lower(root.get("phone"));
            return builder.or(
                    builder.like(firstName, pattern, '\\'),
                    builder.like(lastName, pattern, '\\'),
                    builder.like(email, pattern, '\\'),
                    builder.like(phone, pattern, '\\'));
        };
    }

    public static Specification<Customer> hasActiveState(Boolean active) {
        return active == null
                ? Specification.unrestricted()
                : (root, criteriaQuery, builder) -> builder.equal(root.get("active"), active);
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
