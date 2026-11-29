package dev.elianhidalgo.portfolio.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.elianhidalgo.portfolio.auth.application.AdminTokenPolicy;
import jakarta.servlet.FilterChain;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** The freshness check never turns a database problem into a sign-out, and leaves other requests alone. */
class AdminTokenFreshnessFilterTests {

    private static final String TOKEN_VALUE = "header.payload.signature";

    private final AdminTokenPolicy policy = mock(AdminTokenPolicy.class);
    private final AdminTokenFreshnessFilter filter = new AdminTokenFreshnessFilter(policy, new ProblemAuthenticationHandlers());
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/admin/session");
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final FilterChain chain = mock(FilterChain.class);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private static void signInWithJwt() {
        Instant now = Instant.now();
        Jwt jwt = Jwt.withTokenValue(TOKEN_VALUE).header("alg", "HS256")
                .subject("admin").issuedAt(now).expiresAt(now.plusSeconds(3600)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @Test
    void databaseFailureAnswers503() throws Exception {
        signInWithJwt();
        when(policy.isCurrent(any(), any())).thenThrow(new DataAccessResourceFailureException("connection refused"));

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(MediaType.parseMediaType(response.getContentType())).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(response.getContentAsString()).contains("Sign-in check unavailable, try again").doesNotContain(TOKEN_VALUE);
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void notCurrentTokenClearsTheContextAndAnswers401() throws Exception {
        signInWithJwt();
        when(policy.isCurrent(any(), any())).thenReturn(false);

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader("WWW-Authenticate")).isEqualTo("Bearer");
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(response.getContentAsString()).contains("Authentication required").doesNotContain(TOKEN_VALUE);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void currentTokenPassesThrough() throws Exception {
        signInWithJwt();
        when(policy.isCurrent(any(), any())).thenReturn(true);

        filter.doFilter(request, response, chain);

        verify(chain, times(1)).doFilter(request, response);
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void requestsWithoutJwtAreUntouched() throws Exception {
        filter.doFilter(request, response, chain);

        verifyNoInteractions(policy);
        verify(chain, times(1)).doFilter(request, response);
    }
}
