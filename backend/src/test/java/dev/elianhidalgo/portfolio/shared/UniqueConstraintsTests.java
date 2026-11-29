package dev.elianhidalgo.portfolio.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class UniqueConstraintsTests {

    private static DataIntegrityViolationException violationOf(String constraintName) {
        return new DataIntegrityViolationException("boom",
                new ConstraintViolationException("boom", new SQLException("boom"), constraintName));
    }

    @Test
    void matchesTheNamedConstraint() {
        assertThat(UniqueConstraints.isViolationOf(violationOf("skill_name_key"), "skill_name_key")).isTrue();
    }

    @Test
    void matchesSchemaQualifiedName() {
        assertThat(UniqueConstraints.isViolationOf(
                violationOf("profile.skill_name_lower_key"), "skill_name_key", "skill_name_lower_key")).isTrue();
    }

    @Test
    void otherConstraintIsNotAMatch() {
        assertThat(UniqueConstraints.isViolationOf(violationOf("project_slug_key"), "skill_name_key")).isFalse();
    }

    @Test
    void noConstraintInfoIsNotAMatch() {
        assertThat(UniqueConstraints.isViolationOf(new DataIntegrityViolationException("boom"), "skill_name_key"))
                .isFalse();
    }
}
