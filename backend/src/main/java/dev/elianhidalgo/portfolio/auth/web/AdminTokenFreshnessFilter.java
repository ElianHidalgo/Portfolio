package dev.elianhidalgo.portfolio.auth.web;

import dev.elianhidalgo.portfolio.auth.application.AdminTokenPolicy;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.TransactionException;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Runs right after bearer authentication: a correctly signed token is refused (uniform 401)
 * once it no longer matches the current admin. If the check itself cannot run, the answer is
 * 503 rather than 401, because the admin panel signs out on any 401 and would lose unsaved edits.
 * Not a bean, so Boot does not also register it as a global servlet filter.
 */
class AdminTokenFreshnessFilter extends OncePerRequestFilter {

    private final AdminTokenPolicy policy;
    private final ProblemAuthenticationHandlers problems;

    AdminTokenFreshnessFilter(AdminTokenPolicy policy, ProblemAuthenticationHandlers problems) {
        this.policy = policy;
        this.problems = problems;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!(SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken authentication)) {
            chain.doFilter(request, response);
            return;
        }
        boolean current;
        try {
            current = policy.isCurrent(authentication.getToken().getSubject(), authentication.getToken().getIssuedAt());
        } catch (DataAccessException | TransactionException e) {
            // Connection failures can surface while opening the read-only transaction.
            logger.warn("Admin token check unavailable: " + e.getClass().getSimpleName());
            ProblemAuthenticationHandlers.write(response, HttpStatus.SERVICE_UNAVAILABLE,
                    "Sign-in check unavailable, try again", request);
            return;
        }
        if (!current) {
            SecurityContextHolder.clearContext();
            problems.commence(request, response, new InvalidBearerTokenException("Token no longer matches the admin"));
            return;
        }
        chain.doFilter(request, response);
    }
}
