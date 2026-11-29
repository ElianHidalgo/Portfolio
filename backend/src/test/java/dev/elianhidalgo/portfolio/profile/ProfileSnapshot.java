package dev.elianhidalgo.portfolio.profile;

import static java.util.Collections.nCopies;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Captures the seeded profile and skills through the owner connection and puts them back,
 * so tests that edit them leave ProfileApiTests (and each other) undisturbed.
 */
final class ProfileSnapshot {

    private final JdbcTemplate owner;
    private final Map<String, Object> profile;
    private final List<Map<String, Object>> skills;

    ProfileSnapshot(JdbcTemplate owner) {
        this.owner = owner;
        this.profile = owner.queryForMap("select * from profile.profile");
        this.skills = owner.queryForList("select * from profile.skill order by id");
    }

    void restore() {
        // Delete and re-insert, so it also works when a test removed the profile.
        owner.update("delete from profile.profile");
        String columns = String.join(", ", profile.keySet());
        String marks = String.join(", ", nCopies(profile.size(), "?"));
        owner.update("insert into profile.profile (" + columns + ") values (" + marks + ")", profile.values().toArray());
        owner.update("delete from profile.skill");
        for (var skill : skills) {
            owner.update("insert into profile.skill (id, name, category, display_order) values (?, ?, ?, ?)",
                    skill.get("id"), skill.get("name"), skill.get("category"), skill.get("display_order"));
        }
    }
}
