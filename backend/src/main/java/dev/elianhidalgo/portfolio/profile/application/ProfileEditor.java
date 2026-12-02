package dev.elianhidalgo.portfolio.profile.application;

import dev.elianhidalgo.portfolio.profile.domain.ProfileChanges;
import dev.elianhidalgo.portfolio.profile.domain.ProfileRepository;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileEditor {

    private final ProfileRepository profiles;
    private final ProfileService profileService;

    public ProfileEditor(ProfileRepository profiles, ProfileService profileService) {
        this.profiles = profiles;
        this.profileService = profileService;
    }

    @Transactional
    public FullProfile update(ProfileChanges changes) {
        var profile = profiles.findFirstByOrderByIdAsc().orElseThrow(ProfileNotFoundException::new);
        profile.update(changes, Instant.now());
        return profileService.getProfile();
    }
}
