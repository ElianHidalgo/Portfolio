package dev.elianhidalgo.portfolio.profile.domain;

import java.util.List;
import org.springframework.data.repository.Repository;

public interface ExperienceRepository extends Repository<Experience, Long> {

    List<Experience> findAllByOrderByStartedOnDescIdAsc();
}
