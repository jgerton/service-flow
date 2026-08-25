package com.jon.serviceflow.common.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class DatabaseConstraintTest {

    @Test
    void recognizesOnlyTheNamedConstraintAnywhereInTheCauseChain() {
        var hibernateFailure = new ConstraintViolationException(
                "duplicate", new SQLException("duplicate"), "insert", "customers_email_key");
        var springFailure = new DataIntegrityViolationException("write failed", hibernateFailure);

        assertThat(DatabaseConstraint.isNamed(springFailure, "customers_email_key")).isTrue();
        assertThat(DatabaseConstraint.isNamed(springFailure, "technicians_email_key")).isFalse();
        assertThat(DatabaseConstraint.isNamed(
                        new DataIntegrityViolationException("other failure"), "customers_email_key"))
                .isFalse();
    }
}
