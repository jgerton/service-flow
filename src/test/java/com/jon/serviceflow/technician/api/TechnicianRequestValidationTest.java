package com.jon.serviceflow.technician.api;

import static com.jon.serviceflow.technician.domain.TechnicianSkill.PLUMBING;
import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TechnicianRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void rejectsInvalidContactAndEmptySkills() {
        TechnicianCreateRequest request =
                new TechnicianCreateRequest(" ", "Smith", "not-email", "abc", Set.of());

        assertThat(validator.validate(request))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("firstName", "email", "phone", "skills");
    }

    @Test
    void acceptsPortfolioContractExampleSkill() {
        TechnicianCreateRequest request = new TechnicianCreateRequest(
                "Alex", "Smith", "alex@example.com", "907-555-0100", Set.of(PLUMBING));

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void phoneRequiresSevenDigitsAndSupportsExtensions() {
        TechnicianCreateRequest tooShort = new TechnicianCreateRequest(
                "Alex", "Smith", "alex@example.com", "555-12", Set.of(PLUMBING));
        TechnicianCreateRequest withExtension = new TechnicianCreateRequest(
                "Alex", "Smith", "alex@example.com", "+1 (907) 555-0100 ext. 42", Set.of(PLUMBING));

        assertThat(validator.validate(tooShort))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("phone");
        assertThat(validator.validate(withExtension)).isEmpty();
    }
}
