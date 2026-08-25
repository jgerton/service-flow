package com.jon.serviceflow.common.persistence;

import java.lang.reflect.Method;
import java.sql.SQLException;
import org.hibernate.exception.ConstraintViolationException;

public final class DatabaseConstraint {

    private DatabaseConstraint() {}

    /** Returns true only when the failure chain identifies the expected database constraint. */
    public static boolean isNamed(Throwable failure, String expectedName) {
        Throwable current = failure;
        while (current != null) {
            if (current instanceof ConstraintViolationException constraintViolation
                    && expectedName.equals(constraintViolation.getConstraintName())) {
                return true;
            }
            if (expectedName.equals(postgresConstraintName(current))) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    /**
     * PostgreSQL exclusion violations are not assigned a constraint name by every Hibernate
     * extractor version. Read the driver's structured server error without making the JDBC driver
     * a compile-time application dependency.
     */
    private static String postgresConstraintName(Throwable failure) {
        if (!(failure instanceof SQLException sqlException)
                || !"org.postgresql.util.PSQLException".equals(failure.getClass().getName())
                || sqlException.getSQLState() == null
                || !sqlException.getSQLState().startsWith("23")) {
            return null;
        }
        try {
            Method serverErrorAccessor = failure.getClass().getMethod("getServerErrorMessage");
            Object serverError = serverErrorAccessor.invoke(failure);
            if (serverError == null) {
                return null;
            }
            Method constraintAccessor = serverError.getClass().getMethod("getConstraint");
            Object constraint = constraintAccessor.invoke(serverError);
            return constraint instanceof String name ? name : null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }
}
