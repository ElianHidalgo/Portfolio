package dev.elianhidalgo.portfolio.profile.application;

import dev.elianhidalgo.portfolio.profile.domain.CertificationRepository;
import dev.elianhidalgo.portfolio.profile.domain.ExperienceRepository;
import dev.elianhidalgo.portfolio.profile.domain.ProfileRepository;
import dev.elianhidalgo.portfolio.profile.domain.SkillRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileService {

    private final ProfileRepository profiles;
    private final SkillRepository skills;
    private final ExperienceRepository experience;
    private final CertificationRepository certifications;

    public ProfileService(ProfileRepository profiles, SkillRepository skills, ExperienceRepository experience,
            CertificationRepository certifications) {
        this.profiles = profiles;
        this.skills = skills;
        this.experience = experience;
        this.certifications = certifications;
    }

    @Transactional(readOnly = true)
    public FullProfile getProfile() {
        var profile = profiles.findFirstByOrderByIdAsc()
                .orElseThrow(ProfileNotFoundException::new);
        return new FullProfile(profile, skills.findAllByOrderByDisplayOrderAscNameAsc(),
                experience.findAllByOrderByStartedOnDescIdAsc(),
                certifications.findAllByOrderByIssuedInDescNameAsc());
    }
}
