package dev.elianhidalgo.portfolio.shared;

import java.util.Arrays;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

/** Tells a violated unique constraint apart from any other integrity failure. */
public final class UniqueConstraints {

    private UniqueConstraints() {}

    /** True when the exception was caused by one of the named constraints (schema prefix and case ignored). */
    public static boolean isViolationOf(DataIntegrityViolationException e, String... constraintNames) {
        for (Throwable cause = e; cause != null; cause = cause.getCause() == cause ? null : cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation) {
                String reported = bareName(violation.getConstraintName());
                return reported != null && Arrays.stream(constraintNames).anyMatch(reported::equalsIgnoreCase);
            }
        }
        return false;
    }

    private static String bareName(String name) {
        return name == null ? null : name.substring(name.lastIndexOf('.') + 1);
    }
}
