package dev.elianhidalgo.portfolio.shared.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Security and cache headers for every API response. Public content (profile, projects) may
 * be cached by browsers for a minute; everything else — errors, and later contact and admin
 * endpoints — must never be stored. A public request that ends in an error is switched to
 * {@code no-store} the moment its error status is set, so a 404 or 500 is never cached.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiHeadersFilter extends OncePerRequestFilter {

    private static final String CACHE_CONTROL = "Cache-Control";
    private static final String NO_STORE = "no-store";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "no-referrer");
        if (isPublicContent(request)) {
            response.setHeader(CACHE_CONTROL, "public, max-age=60");
            chain.doFilter(request, new ErrorsAreNotCached(response));
        } else {
            response.setHeader(CACHE_CONTROL, NO_STORE);
            chain.doFilter(request, response);
        }
    }

    private static boolean isPublicContent(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "GET".equals(request.getMethod())
                && (path.equals("/api/profile") || path.equals("/api/projects") || path.startsWith("/api/projects/"));
    }

    /** Forces {@code Cache-Control: no-store} and refuses {@code Expires} once the status is an error, whoever sets them. */
    private static final class ErrorsAreNotCached extends HttpServletResponseWrapper {

        ErrorsAreNotCached(HttpServletResponse response) {
            super(response);
        }

        @Override
        public void setStatus(int sc) {
            super.setStatus(sc);
            noStoreIfError(sc);
        }

        @Override
        public void sendError(int sc) throws IOException {
            noStoreIfError(sc);
            super.sendError(sc);
        }

        @Override
        public void sendError(int sc, String msg) throws IOException {
            noStoreIfError(sc);
            super.sendError(sc, msg);
        }

        @Override
        public void setHeader(String name, String value) {
            if (!isErrorExpires(name)) {
                super.setHeader(name, guard(name, value));
            }
        }

        @Override
        public void addHeader(String name, String value) {
            if (isErrorCacheControl(name)) {
                super.setHeader(name, NO_STORE);
            } else if (!isErrorExpires(name)) {
                super.addHeader(name, value);
            }
        }

        @Override
        public void setDateHeader(String name, long date) {
            if (!isErrorExpires(name)) {
                super.setDateHeader(name, date);
            }
        }

        @Override
        public void addDateHeader(String name, long date) {
            if (!isErrorExpires(name)) {
                super.addDateHeader(name, date);
            }
        }

        private void noStoreIfError(int sc) {
            if (sc >= 400) {
                super.setHeader(CACHE_CONTROL, NO_STORE);
            }
        }

        private String guard(String name, String value) {
            return isErrorCacheControl(name) ? NO_STORE : value;
        }

        private boolean isErrorCacheControl(String name) {
            return CACHE_CONTROL.equalsIgnoreCase(name) && getStatus() >= 400;
        }

        /** An {@code Expires} date would let a cache keep an error that {@code no-store} forbids. */
        private boolean isErrorExpires(String name) {
            return "Expires".equalsIgnoreCase(name) && getStatus() >= 400;
        }
    }
}
