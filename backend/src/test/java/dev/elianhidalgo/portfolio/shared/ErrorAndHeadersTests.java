package dev.elianhidalgo.portfolio.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.elianhidalgo.portfolio.TestcontainersConfiguration;
import dev.elianhidalgo.portfolio.shared.web.ApiHeadersFilter;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ErrorAndHeadersTests {

    @Autowired
    MockMvc mockMvc;

    @LocalServerPort
    int port;

    @Test
    void directErrorPathAnswersProblemJson() throws Exception {
        mockMvc.perform(get("/error"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void publicApiResponsesCarrySecurityAndCacheHeaders() throws Exception {
        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("Cache-Control", "public, max-age=60"));
    }

    @Test
    void unknownProjectIsNotCached() throws Exception {
        mockMvc.perform(get("/api/projects/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test
    void unknownProjectIsNotCachedOverHttp() throws Exception {
        HttpResponse<String> response = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/projects/does-not-exist")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.headers().allValues("Cache-Control")).containsExactly("no-store");
    }

    @Test
    void cacheHeadersWrittenAfterAnErrorStatusCannotReEnableCaching() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        new ApiHeadersFilter().doFilter(new MockHttpServletRequest("GET", "/api/profile"), response, (req, res) -> {
            HttpServletResponse http = (HttpServletResponse) res;
            http.setStatus(404);
            http.setHeader("Cache-Control", "public, max-age=60");
            http.addHeader("cache-control", "max-age=3600");
        });

        assertThat(response.getHeaders("Cache-Control")).containsExactly("no-store");
    }

    @Test
    void expiresHeaderCannotReEnableCachingOnErrors() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        new ApiHeadersFilter().doFilter(new MockHttpServletRequest("GET", "/api/profile"), response, (req, res) -> {
            HttpServletResponse http = (HttpServletResponse) res;
            http.setStatus(500);
            http.setDateHeader("Expires", System.currentTimeMillis() + 3_600_000);
            http.addDateHeader("Expires", System.currentTimeMillis() + 7_200_000);
            http.setHeader("Expires", "Wed, 21 Oct 2037 07:28:00 GMT");
        });

        assertThat(response.containsHeader("Expires")).isFalse();
        assertThat(response.getHeaders("Cache-Control")).containsExactly("no-store");
    }

    @Test
    void otherApiResponsesAreNeverCached() throws Exception {
        mockMvc.perform(get("/api/unknown"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void malformedUrlsGetNoServerReport() throws Exception {
        HttpResponse<String> response = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/projects/..%2Fprofile")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).doesNotContain("Tomcat").doesNotContain("Exception").doesNotContain("<style");
    }
}
