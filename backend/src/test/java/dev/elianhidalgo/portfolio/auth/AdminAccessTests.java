package dev.elianhidalgo.portfolio.auth;

import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.elianhidalgo.portfolio.TestTokens;
import dev.elianhidalgo.portfolio.TestcontainersConfiguration;
import dev.elianhidalgo.portfolio.auth.application.AdminAccountInitializer;
import dev.elianhidalgo.portfolio.auth.application.AdminCredentials;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Only a valid admin token opens /api/admin/**; everything public stays public. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AdminAccessTests {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    AdminAccountInitializer initializer;

    @Autowired
    PostgreSQLContainer postgres;

    private SingleConnectionDataSource ownerConnection;
    private JdbcTemplate owner;

    @BeforeEach
    void connectAsOwner() {
        ownerConnection = new SingleConnectionDataSource(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword(), true);
        owner = new JdbcTemplate(ownerConnection);
    }

    @AfterEach
    void restoreTheAdmin() {
        initializer.sync(new AdminCredentials(TestcontainersConfiguration.ADMIN_USERNAME, TestcontainersConfiguration.ADMIN_PASSWORD));
        owner.update("update auth.admin_user set updated_at = now() - interval '1 day'");
        ownerConnection.destroy();
    }

    private static String tokenFor(String subject, Instant issuedAt, Instant notBefore) {
        return TestTokens.signed(TestcontainersConfiguration.JWT_SECRET, "portfolio-api", subject, issuedAt, notBefore,
                Duration.ofHours(2));
    }

    private ResultActions session(String authorization) throws Exception {
        var request = get("/api/admin/session");
        return mockMvc.perform(authorization == null ? request : request.header("Authorization", authorization));
    }

    private ResultActions expectUnauthorized(ResultActions result) throws Exception {
        return result.andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Authentication required"))
                .andExpect(header().string("WWW-Authenticate", startsWith("Bearer")))
                .andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test
    void sessionRequiresAToken() throws Exception {
        expectUnauthorized(session(null));
    }

    @Test
    void validTokenOpensTheSession() throws Exception {
        session("Bearer " + TestTokens.valid())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.expiresAt").exists())
                .andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        String expired = TestTokens.signed(TestcontainersConfiguration.JWT_SECRET, "portfolio-api",
                Instant.now().minus(Duration.ofHours(3)), Duration.ofHours(2));
        expectUnauthorized(session("Bearer " + expired));
    }

    @Test
    void rejectsTokenSignedWithAnotherKey() throws Exception {
        String forged = TestTokens.signed(TestTokens.OTHER_SECRET, "portfolio-api", Instant.now(), Duration.ofHours(2));
        expectUnauthorized(session("Bearer " + forged));
    }

    @Test
    void rejectsUnsignedToken() throws Exception {
        expectUnauthorized(session("Bearer " + TestTokens.unsigned()));
    }

    @Test
    void rejectsTokenFromAnotherIssuer() throws Exception {
        String foreign = TestTokens.signed(TestcontainersConfiguration.JWT_SECRET, "someone-else", Instant.now(), Duration.ofHours(2));
        expectUnauthorized(session("Bearer " + foreign));
    }

    @Test
    void rejectsMalformedAuthorizationHeader() throws Exception {
        expectUnauthorized(session("Bearer not-a-jwt"));
    }

    @Test
    void rejectsTokenIssuedBeforeThePasswordChange() throws Exception {
        owner.update("update auth.admin_user set updated_at = now()");
        String stale = tokenFor("admin", Instant.now().minus(Duration.ofMinutes(10)), null);
        expectUnauthorized(session("Bearer " + stale));
    }

    @Test
    void tokenIssuedInTheSameSecondAsThePasswordChangeIsAccepted() throws Exception {
        // The database clock decides the second, so container clock drift cannot flake the test.
        Instant second = owner.queryForObject("select date_trunc('second', now())", Timestamp.class).toInstant();
        owner.update("update auth.admin_user set updated_at = ?::timestamptz + interval '0.7 second'", Timestamp.from(second));
        session("Bearer " + tokenFor("admin", second, null)).andExpect(status().isOk());
    }

    @Test
    void rejectsTokenForAnotherUsername() throws Exception {
        expectUnauthorized(session("Bearer " + tokenFor("someone-else", Instant.now(), null)));
    }

    @Test
    void rejectsTokenOnceTheAdminIsRemoved() throws Exception {
        String token = TestTokens.valid();
        owner.update("delete from auth.admin_user");
        expectUnauthorized(session("Bearer " + token));
    }

    @Test
    void rejectsTokenNotValidYet() throws Exception {
        // Beyond the validator's default 60 s clock skew.
        Instant now = Instant.now();
        expectUnauthorized(session("Bearer " + tokenFor("admin", now, now.plus(Duration.ofMinutes(5)))));
    }

    @Test
    void secretRotationRevokesEveryToken() throws Exception {
        // A token minted under the previous JWT_SECRET: rotating the secret signs everyone out at once.
        String underOldSecret = TestTokens.signed(TestTokens.OTHER_SECRET, "portfolio-api", "admin", Instant.now(), null,
                Duration.ofHours(2));
        expectUnauthorized(session("Bearer " + underOldSecret));
    }

    @Test
    void publicEndpointsStayPublicAndCacheable() throws Exception {
        mockMvc.perform(get("/api/profile"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "public, max-age=60"));
        mockMvc.perform(get("/api/health")).andExpect(status().isOk());
        mockMvc.perform(post("/api/contact").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void defaultLogoutEndpointIsGone() throws Exception {
        mockMvc.perform(post("/logout"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().doesNotExist("Location"));
    }

    @Test
    void publicEndpointsIgnoreABrokenBearerToken() throws Exception {
        mockMvc.perform(get("/api/profile").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/contact").header("Authorization", "Bearer not-a-jwt")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void preflightAllowsTheAuthorizationHeader() throws Exception {
        mockMvc.perform(options("/api/admin/session").header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Headers", containsStringIgnoringCase("authorization")))
                .andExpect(header().string("Access-Control-Allow-Origin", not("*")));
    }
}
