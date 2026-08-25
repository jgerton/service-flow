package com.jon.serviceflow.auth.api;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

class LoginRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void requiresAValidEmailAndNonblankBoundedPassword() {
        assertThat(validator.validate(new LoginRequest("not-email", "")))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("email", "password");
        assertThat(validator.validate(new LoginRequest("user@example.com", "password")))
                .isEmpty();
    }
}
