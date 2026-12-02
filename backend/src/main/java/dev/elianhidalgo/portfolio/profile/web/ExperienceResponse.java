package dev.elianhidalgo.portfolio.profile.web;

import dev.elianhidalgo.portfolio.profile.domain.Experience;
import dev.elianhidalgo.portfolio.shared.LocalizedText;
import java.time.LocalDate;
import java.util.List;

/** {@code endedOn} and {@code metric} are null when they do not apply. */
public record ExperienceResponse(
        Long id,
        LocalizedText role,
        String organization,
        LocalDate startedOn,
        LocalDate endedOn,
        Metric metric,
        Highlights highlights) {

    public record Metric(LocalizedText value, LocalizedText label) {
    }

    public record Highlights(List<String> es, List<String> en) {
    }

    static ExperienceResponse from(Experience e) {
        var metric = e.getMetricValueEs() == null ? null : new Metric(
                new LocalizedText(e.getMetricValueEs(), e.getMetricValueEn()),
                new LocalizedText(e.getMetricLabelEs(), e.getMetricLabelEn()));
        return new ExperienceResponse(
                e.getId(),
                new LocalizedText(e.getRoleEs(), e.getRoleEn()),
                e.getOrganization(),
                e.getStartedOn(),
                e.getEndedOn(),
                metric,
                new Highlights(List.copyOf(e.getHighlightsEs()), List.copyOf(e.getHighlightsEn())));
    }
}
