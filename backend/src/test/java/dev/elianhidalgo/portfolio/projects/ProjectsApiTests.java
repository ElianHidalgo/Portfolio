package dev.elianhidalgo.portfolio.projects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ProjectsApiTests {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void listsPublishedProjectsInDisplayOrder() throws Exception {
        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].slug").value(contains("portfolio", "bajo-sospecha", "proxy-cache-api")))
                .andExpect(jsonPath("$[0].title.en").value("Personal portfolio"))
                .andExpect(jsonPath("$[0].technologies").value(hasItem("Spring Boot")))
                .andExpect(jsonPath("$[0].repoUrl").value("https://github.com/ElianHidalgo/Portfolio"))
                .andExpect(jsonPath("$[0].featured").value(true))
                .andExpect(jsonPath("$[0].description").doesNotExist());
    }

    @Test
    void marksCourseworkAsAcademic() throws Exception {
        mockMvc.perform(get("/api/projects"))
                .andExpect(jsonPath("$[*].academic").value(contains(false, true, true)));
        mockMvc.perform(get("/api/projects/proxy-cache-api")).andExpect(jsonPath("$.academic").value(true));
        mockMvc.perform(get("/api/projects/bajo-sospecha")).andExpect(jsonPath("$.academic").value(true));
    }

    @Test
    void hidesGameVault() throws Exception {
        mockMvc.perform(get("/api/projects/gamevault")).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select 'MVVM' = any(technologies) from projects.project "
                + "where slug = 'gamevault'", Boolean.class)).isFalse();
    }

    @Test
    void breaksDisplayOrderTiesBySlug() throws Exception {
        jdbc.update("insert into projects.project (slug, title_es, title_en, summary_es, summary_en, description_es, description_en, display_order) "
                + "values ('aaa', 'A', 'A', 'a', 'a', 'a', 'a', 1)");

        mockMvc.perform(get("/api/projects")).andExpect(jsonPath("$[0].slug").value("aaa"));
    }

    @Test
    void hidesUnpublishedProjects() throws Exception {
        jdbc.update("update projects.project set published = false where slug = 'bajo-sospecha'");

        mockMvc.perform(get("/api/projects")).andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get("/api/projects/bajo-sospecha")).andExpect(status().isNotFound());
    }

    @Test
    void returnsProjectDetailBySlug() throws Exception {
        mockMvc.perform(get("/api/projects/bajo-sospecha"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title.es").value("Bajo Sospecha"))
                .andExpect(jsonPath("$.repoUrl").value("https://github.com/ElianHidalgo/Bajo-Sospecha"))
                .andExpect(jsonPath("$.demoUrl").value(startsWith("https://play.unity.com/")))
                .andExpect(jsonPath("$.description.en").value(startsWith("Built for the Video Game Development course (UDLA) in a team of two.")));
    }

    @Test
    void returnsNotFoundProblemForUnknownSlug() throws Exception {
        mockMvc.perform(get("/api/projects/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Project not found"));
    }
}
