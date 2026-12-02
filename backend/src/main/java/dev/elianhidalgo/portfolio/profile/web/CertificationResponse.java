package dev.elianhidalgo.portfolio.profile.web;

import dev.elianhidalgo.portfolio.profile.domain.Certification;

public record CertificationResponse(Long id, String name, String issuer, int year) {

    static CertificationResponse from(Certification c) {
        return new CertificationResponse(c.getId(), c.getName(), c.getIssuer(), c.getIssuedIn());
    }
}
