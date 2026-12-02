package dev.elianhidalgo.portfolio.profile.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.List;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A job on the owner's CV. Read-only: its content arrives through migrations. */
@Entity
@Immutable
@Table(schema = "profile", name = "experience")
public class Experience {

    @Id
    private Long id;

    private String roleEs;
    private String roleEn;
    private String organization;
    private LocalDate startedOn;
    private LocalDate endedOn;

    /** The headline figure: the four metric columns are all set or all null. */
    private String metricValueEs;
    private String metricValueEn;
    private String metricLabelEs;
    private String metricLabelEn;

    @JdbcTypeCode(SqlTypes.ARRAY)
    private List<String> highlightsEs;

    @JdbcTypeCode(SqlTypes.ARRAY)
    private List<String> highlightsEn;

    protected Experience() {
        // for JPA
    }

    public Long getId() { return id; }
    public String getRoleEs() { return roleEs; }
    public String getRoleEn() { return roleEn; }
    public String getOrganization() { return organization; }
    public LocalDate getStartedOn() { return startedOn; }
    public LocalDate getEndedOn() { return endedOn; }
    public String getMetricValueEs() { return metricValueEs; }
    public String getMetricValueEn() { return metricValueEn; }
    public String getMetricLabelEs() { return metricLabelEs; }
    public String getMetricLabelEn() { return metricLabelEn; }
    public List<String> getHighlightsEs() { return highlightsEs; }
    public List<String> getHighlightsEn() { return highlightsEn; }
}
