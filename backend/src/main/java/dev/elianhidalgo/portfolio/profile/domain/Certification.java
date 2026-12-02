package dev.elianhidalgo.portfolio.profile.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** A certification the owner holds. Read-only: its content arrives through migrations. */
@Entity
@Immutable
@Table(schema = "profile", name = "certification")
public class Certification {

    @Id
    private Long id;

    private String name;
    private String issuer;
    private short issuedIn;

    protected Certification() {
        // for JPA
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getIssuer() { return issuer; }
    public short getIssuedIn() { return issuedIn; }
}
