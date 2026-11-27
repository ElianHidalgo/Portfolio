package dev.elianhidalgo.portfolio.shared;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.elianhidalgo.portfolio.TestcontainersConfiguration;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OpenApiDocsTests {

    @Autowired
    MockMvc mockMvc;

    /** With default properties (production), the docs and the UI answer like any unknown path (the last case). */
    @ParameterizedTest
    @ValueSource(strings = {
        "/v3/api-docs",
        "/v3/api-docs/swagger-config",
        "/v3/api-docs.yaml",
        "/swagger-ui.html",
        "/swagger-ui/index.html",
        "/swagger-ui/swagger-ui.css",
        "/webjars/swagger-ui/index.html",
        "/not-a-page"
    })
    void docsAreHiddenByDefault(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Nested
    @TestPropertySource(properties = {"springdoc.api-docs.enabled=true", "springdoc.swagger-ui.enabled=true"})
    class WhenEnabled {

        @Test
        void docsListPublicAndAdminEndpoints() throws Exception {
            mockMvc.perform(get("/v3/api-docs"))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.info.title").value("Portfolio API"))
                    .andExpect(jsonPath("$.paths['/api/profile']").exists())
                    .andExpect(jsonPath("$.paths['/api/projects']").exists())
                    .andExpect(jsonPath("$.paths['/api/contact']").exists())
                    .andExpect(jsonPath("$.paths['/api/auth/login']").exists())
                    .andExpect(jsonPath("$.paths['/api/admin/projects']").exists())
                    .andExpect(jsonPath("$.components.securitySchemes.bearer-jwt.type").value("http"))
                    .andExpect(jsonPath("$.components.securitySchemes.bearer-jwt.scheme").value("bearer"))
                    .andExpect(jsonPath("$.paths['/api/admin/projects'].get.security[0].bearer-jwt").exists())
                    .andExpect(jsonPath("$.paths['/api/profile'].get.security").doesNotExist())
                    .andExpect(jsonPath("$.paths['/api/auth/login'].post.security").doesNotExist())
                    .andExpect(jsonPath("$.paths['/error']").doesNotExist())
                    .andExpect(jsonPath("$.security").doesNotExist());
        }

        @Test
        void swaggerUiIsServed() throws Exception {
            mockMvc.perform(get("/swagger-ui/index.html"))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));
            mockMvc.perform(get("/swagger-ui/swagger-ui.css")).andExpect(status().isOk());
            mockMvc.perform(get("/v3/api-docs/swagger-config")).andExpect(status().isOk());
        }
    }
}
