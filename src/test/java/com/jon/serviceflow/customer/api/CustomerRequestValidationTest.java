package com.jon.serviceflow.customer.api;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

class CustomerRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void phoneRequiresSevenDigitsAndSupportsCommonPunctuationAndExtensions() {
        CustomerRequest tooShort =
                new CustomerRequest("Ada", "Lovelace", "ada@example.com", "+1 555");
        CustomerRequest withExtension = new CustomerRequest(
                "Ada", "Lovelace", "ada@example.com", "+1 (907) 555-0100 ext. 42");

        assertThat(validator.validate(tooShort))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("phone");
        assertThat(validator.validate(withExtension)).isEmpty();
    }

    @Test
    void updateUsesTheSamePhoneRule() {
        CustomerUpdateRequest request = new CustomerUpdateRequest(
                "Ada", "Lovelace", "ada@example.com", "letters1234567", 0L);

        assertThat(validator.validate(request))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("phone");
    }
}
