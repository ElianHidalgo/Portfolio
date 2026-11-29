package dev.elianhidalgo.portfolio.profile.application;

/** Raised when the profile row has not been created yet; the web layer renders it as a 404. */
public class ProfileNotFoundException extends RuntimeException {

    public ProfileNotFoundException() {
        super("Profile has not been created yet");
    }
}
