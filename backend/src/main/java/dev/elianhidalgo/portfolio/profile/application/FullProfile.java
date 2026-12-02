package dev.elianhidalgo.portfolio.profile.application;

import dev.elianhidalgo.portfolio.profile.domain.Certification;
import dev.elianhidalgo.portfolio.profile.domain.Experience;
import dev.elianhidalgo.portfolio.profile.domain.Profile;
import dev.elianhidalgo.portfolio.profile.domain.Skill;
import java.util.List;

public record FullProfile(
        Profile profile, List<Skill> skills, List<Experience> experience, List<Certification> certifications) {
}
