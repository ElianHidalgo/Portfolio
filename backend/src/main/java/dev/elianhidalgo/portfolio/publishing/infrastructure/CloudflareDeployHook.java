package dev.elianhidalgo.portfolio.publishing.infrastructure;

import com.fasterxml.jackson.annotation.JsonProperty;
import dev.elianhidalgo.portfolio.publishing.application.RebuildFailedException;
import dev.elianhidalgo.portfolio.publishing.application.SiteRebuildTrigger;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Rebuilds the site through a Cloudflare Workers Builds Deploy Hook: a POST to a secret URL.
 * The URL is a credential, so it is never logged nor put in error messages.
 */
public class CloudflareDeployHook implements SiteRebuildTrigger {

    private static final Logger log = LoggerFactory.getLogger(CloudflareDeployHook.class);

    record HookResponse(Result result) {
        record Result(@JsonProperty("build_uuid") String buildUuid) {}
    }

    private static final int MAX_BUILD_ID_LENGTH = 64;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final RestClient client;
    private final String hookUrl;

    public CloudflareDeployHook(RestClient.Builder builder, String hookUrl) {
        this.client = builder.build();
        this.hookUrl = hookUrl;
    }

    @Override
    public boolean isConfigured() {
        return true;
    }

    @Override
    public Optional<String> trigger() {
        try {
            String body = client.post().uri(hookUrl).retrieve().body(String.class);
            return readBuildId(body);
        } catch (RestClientResponseException refused) {
            log.warn("Site rebuild failed: Cloudflare answered {}", refused.getStatusCode().value());
            throw new RebuildFailedException("Cloudflare answered " + refused.getStatusCode().value());
        } catch (RestClientException unreachable) {
            log.warn("Site rebuild failed: Cloudflare could not be reached");
            throw new RebuildFailedException("Cloudflare could not be reached");
        }
    }

    /** The rebuild already started: an odd answer only means we cannot report a build id. */
    private Optional<String> readBuildId(String body) {
        try {
            HookResponse response = JSON.readValue(body, HookResponse.class);
            return Optional.ofNullable(response)
                    .map(HookResponse::result)
                    .map(HookResponse.Result::buildUuid)
                    .filter(id -> id.length() <= MAX_BUILD_ID_LENGTH);
        } catch (JacksonException | IllegalArgumentException unreadable) {
            log.debug("Cloudflare answered with a body that has no readable build id");
            return Optional.empty();
        }
    }
}
