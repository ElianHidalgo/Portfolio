package dev.elianhidalgo.portfolio.profile.domain;

import java.util.List;
import org.springframework.data.repository.Repository;

public interface CertificationRepository extends Repository<Certification, Long> {

    List<Certification> findAllByOrderByIssuedInDescNameAsc();
}
