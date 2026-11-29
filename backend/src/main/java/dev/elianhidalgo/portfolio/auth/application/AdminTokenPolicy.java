package dev.elianhidalgo.portfolio.auth.application;

import dev.elianhidalgo.portfolio.auth.domain.AdminAccountRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;

/**
 * Whether a signed admin token still belongs to the current admin. A token stops counting once
 * the admin is removed, renamed or gets a new password, instead of living out its full lifetime.
 * Database errors propagate: they are not a verdict on the token.
 */
@Service
public class AdminTokenPolicy {

    private final AdminAccountRepository accounts;

    public AdminTokenPolicy(AdminAccountRepository accounts) {
        this.accounts = accounts;
    }

    public boolean isCurrent(String subject, Instant issuedAt) {
        if (subject == null || issuedAt == null) {
            return false;
        }
        // iat has whole seconds: a token issued in the same second as the change stays valid.
        Instant issuedSecond = issuedAt.truncatedTo(ChronoUnit.SECONDS);
        return accounts.findByUsername(subject)
                .map(account -> !issuedSecond.isBefore(account.getUpdatedAt().truncatedTo(ChronoUnit.SECONDS)))
                .orElse(false);
    }
}
