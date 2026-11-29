package dev.elianhidalgo.portfolio.shared.web;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI description of the API for local development (springdoc is off unless
 * {@code SPRINGDOC_ENABLED=true}). Admin operations require the bearer token returned by
 * {@code POST /api/auth/login}; public operations carry no security requirement.
 */
@Configuration
@ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true")
class OpenApiConfig {

    static final String BEARER_SCHEME = "bearer-jwt";

    private static final String ADMIN_PREFIX = "/api/admin/";

    @Bean
    OpenAPI portfolioOpenApi() {
        return new OpenAPI()
                .info(new Info().title("Portfolio API").description("Public portfolio content and the admin editor."))
                // Relative server: "Try it out" calls the host and port the UI was loaded from
                // (e.g. through the compose nginx proxy), whatever Host header the proxy forwards.
                .servers(List.of(new Server().url("/")))
                .components(new Components().addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")));
    }

    /** Applies the bearer scheme to /api/admin/** operations only (mirrors SecurityConfig). */
    @Bean
    OpenApiCustomizer adminOperationsRequireBearer() {
        return openApi -> {
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().forEach((path, item) -> {
                if (path.startsWith(ADMIN_PREFIX)) {
                    item.readOperations().forEach(operation ->
                            operation.addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME)));
                }
            });
        };
    }
}
