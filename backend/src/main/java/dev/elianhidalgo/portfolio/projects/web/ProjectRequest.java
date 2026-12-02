package dev.elianhidalgo.portfolio.projects.web;

import dev.elianhidalgo.portfolio.projects.domain.ProjectChanges;
import dev.elianhidalgo.portfolio.shared.SafeLink;
import dev.elianhidalgo.portfolio.shared.TextRules;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/**
 * The project form as sent by the admin, without the slug (it is fixed once created). Values are
 * trimmed before validation, so the limits apply to what is stored; empty links become null.
 * Both records share the normalization helpers and the {@link Technologies} rule below.
 * Control characters are refused (PostgreSQL rejects NUL); descriptions may contain tabs and line breaks.
 */
public record ProjectRequest(
        @NotNull @Valid Title title,
        @NotNull @Valid Summary summary,
        @NotNull @Valid Description description,
        @NotNull @Size(max = 20) @Technologies List<String> technologies,
        @Size(max = 500) @SafeLink String repoUrl,
        @Size(max = 500) @SafeLink String demoUrl,
        @NotNull Boolean featured,
        @NotNull Boolean academic,
        @NotNull Boolean published) {

    static final String SLUG = "[a-z0-9]+(-[a-z0-9]+)*";

    public record Title(
            @NotBlank @Size(max = 120) @Pattern(regexp = TextRules.NO_CONTROL) String es,
            @NotBlank @Size(max = 120) @Pattern(regexp = TextRules.NO_CONTROL) String en) {

        public Title {
            es = strip(es);
            en = strip(en);
        }
    }

    public record Summary(
            @NotBlank @Size(max = 300) @Pattern(regexp = TextRules.NO_CONTROL) String es,
            @NotBlank @Size(max = 300) @Pattern(regexp = TextRules.NO_CONTROL) String en) {

        public Summary {
            es = strip(es);
            en = strip(en);
        }
    }

    public record Description(
            @NotBlank @Size(max = 4000) @Pattern(regexp = TextRules.NO_CONTROL_EXCEPT_WHITESPACE) String es,
            @NotBlank @Size(max = 4000) @Pattern(regexp = TextRules.NO_CONTROL_EXCEPT_WHITESPACE) String en) {

        public Description {
            es = strip(es);
            en = strip(en);
        }
    }

    /** The same form for a new project, which also carries its slug. */
    public record Create(
            @NotBlank @Size(max = 80) @Pattern(regexp = SLUG) String slug,
            @NotNull @Valid Title title,
            @NotNull @Valid Summary summary,
            @NotNull @Valid Description description,
            @NotNull @Size(max = 20) @Technologies List<String> technologies,
            @Size(max = 500) @SafeLink String repoUrl,
            @Size(max = 500) @SafeLink String demoUrl,
            @NotNull Boolean featured,
            @NotNull Boolean academic,
            @NotNull Boolean published) {

        public Create {
            slug = strip(slug);
            technologies = normalizeTechnologies(technologies);
            repoUrl = normalizeLink(repoUrl);
            demoUrl = normalizeLink(demoUrl);
        }

        ProjectRequest form() {
            return new ProjectRequest(title, summary, description, technologies, repoUrl, demoUrl, featured, academic, published);
        }
    }

    public ProjectRequest {
        technologies = normalizeTechnologies(technologies);
        repoUrl = normalizeLink(repoUrl);
        demoUrl = normalizeLink(demoUrl);
    }

    ProjectChanges toChanges() {
        return new ProjectChanges(title.es(), title.en(), summary.es(), summary.en(), description.es(),
                description.en(), technologies, repoUrl, demoUrl, featured, academic, published);
    }

    /** Technologies are stored stripped. */
    private static List<String> normalizeTechnologies(List<String> technologies) {
        return technologies == null ? null : technologies.stream().map(ProjectRequest::strip).toList();
    }

    /** Links are stored stripped; an empty link means none. */
    private static String normalizeLink(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static String strip(String value) {
        return value == null ? null : value.strip();
    }

    /**
     * Entries are 1 to 40 characters without control characters, and "Java" and "java" count as the
     * same. Null is valid (reported by {@code @NotNull}); the list size is checked by {@code @Size}.
     */
    @Documented
    @Constraint(validatedBy = Technologies.Validator.class)
    @Target({ElementType.FIELD, ElementType.RECORD_COMPONENT, ElementType.PARAMETER})
    @Retention(RetentionPolicy.RUNTIME)
    @interface Technologies {

        String message() default "must list up to 20 different names of 1 to 40 characters";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};

        final class Validator implements ConstraintValidator<Technologies, List<String>> {

            @Override
            public boolean isValid(List<String> technologies, ConstraintValidatorContext context) {
                if (technologies == null) {
                    return true;
                }
                var seen = new HashSet<String>();
                return technologies.stream().allMatch(t -> t != null && !t.isEmpty() && t.length() <= 40
                        && t.matches(TextRules.NO_CONTROL) && seen.add(t.toLowerCase(Locale.ROOT)));
            }
        }
    }
}
