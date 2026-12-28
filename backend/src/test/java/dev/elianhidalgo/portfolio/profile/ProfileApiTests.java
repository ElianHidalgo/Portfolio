package dev.elianhidalgo.portfolio.profile;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.elianhidalgo.portfolio.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ProfileApiTests {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PostgreSQLContainer postgres;

    @Test
    void returnsOwnerProfileInBothLanguages() throws Exception {
        mockMvc.perform(get("/api/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Victor Hidalgo"))
                .andExpect(jsonPath("$.headline.en").value("Software Engineering student focused on backend and DevOps"))
                .andExpect(jsonPath("$.headline.es").value("Estudiante de Ingeniería de Software enfocado en backend y DevOps"))
                .andExpect(jsonPath("$.location").value("Quito, Ecuador"))
                .andExpect(jsonPath("$.githubUrl").value("https://github.com/ElianHidalgo"))
                .andExpect(jsonPath("$.linkedinUrl").value("https://www.linkedin.com/in/victor-hidalgo-889249303/"))
                .andExpect(jsonPath("$.cvUrl.es").value("cv/cv-es.pdf"))
                .andExpect(jsonPath("$.cvUrl.en").value("cv/cv-en.pdf"));
    }

    @Test
    void describesTheCurrentSreInternshipAndTheFinishedUdlaOne() throws Exception {
        // SRE internship at Banco Pichincha since December 2026; UDLA ended on 2026-11-12.
        mockMvc.perform(get("/api/profile"))
                .andExpect(jsonPath("$.about.es", allOf(
                        containsString("Desde diciembre de 2026 hago mi pasantía como SRE en Banco Pichincha"),
                        containsString("Antes, entre mayo y noviembre de 2026, hice mi pasantía en la UDLA"),
                        not(containsString("busco una pasantía")))))
                .andExpect(jsonPath("$.about.en", allOf(
                        containsString("Since December 2026 I have been an SRE intern at Banco Pichincha"),
                        containsString("Before that, from May to November 2026, I interned at UDLA"),
                        not(containsString("looking for an internship")))));
    }

    @Test
    void returnsExperienceNewestFirstWithItsFigures() throws Exception {
        mockMvc.perform(get("/api/profile"))
                .andExpect(jsonPath("$.experience[*].organization")
                        .value(contains("Banco Pichincha", "Universidad de las Américas (UDLA)", "Tecnik.ec")))
                .andExpect(jsonPath("$.experience[0].role.en").value("SRE Intern"))
                .andExpect(jsonPath("$.experience[0].startedOn").value("2026-12-01"))
                .andExpect(jsonPath("$.experience[0].endedOn").doesNotExist())
                .andExpect(jsonPath("$.experience[0].metric").doesNotExist())
                .andExpect(jsonPath("$.experience[0].highlights.es.length()").value(3))
                .andExpect(jsonPath("$.experience[1].metric.value.es").value("75 %"))
                .andExpect(jsonPath("$.about.es", containsString("tres bots redujeron en conjunto")))
                .andExpect(jsonPath("$.about.en", containsString("three bots together cut")))
                .andExpect(jsonPath("$.experience[1].startedOn").value("2026-05-01"))
                .andExpect(jsonPath("$.experience[1].highlights.en.length()").value(4))
                .andExpect(jsonPath("$.experience[2].metric.value.en").value("70+"))
                .andExpect(jsonPath("$.experience[2].highlights.es.length()").value(3));
    }

    @Test
    void returnsTheCiscoCertification() throws Exception {
        mockMvc.perform(get("/api/profile"))
                .andExpect(jsonPath("$.certifications.length()").value(1))
                .andExpect(jsonPath("$.certifications[0].issuer").value("Cisco"))
                .andExpect(jsonPath("$.certifications[0].year").value(2026));
    }

    @Test
    void returnsSkillsOrderedByDisplayOrderThenName() throws Exception {
        jdbc.update("insert into profile.skill (name, category, display_order) values ('Kotlin', 'BACKEND', 1)");

        mockMvc.perform(get("/api/profile"))
                .andExpect(jsonPath("$.skills[0:3].name").value(contains("Java", "Kotlin", "Spring Boot")))
                .andExpect(jsonPath("$.skills.length()").value(21))
                .andExpect(jsonPath("$.skills[0].category").value("BACKEND"));
    }

    @Test
    void returnsNotFoundProblemWhenProfileIsMissing() throws Exception {
        // The app role may only update the profile, so removing it takes the owner connection;
        // that change is committed, hence the explicit restore.
        var ownerConnection = new SingleConnectionDataSource(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword(), true);
        var owner = new JdbcTemplate(ownerConnection);
        var seeded = new ProfileSnapshot(owner);
        owner.update("delete from profile.profile");
        try {
            mockMvc.perform(get("/api/profile"))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.detail").value("Profile has not been created yet"));
        } finally {
            seeded.restore();
            ownerConnection.destroy();
        }
    }
}
