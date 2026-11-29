package dev.elianhidalgo.portfolio.publishing.infrastructure;

import dev.elianhidalgo.portfolio.publishing.application.PublishingNotConfiguredException;
import dev.elianhidalgo.portfolio.publishing.application.SiteRebuildTrigger;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Chooses the rebuild trigger: the Cloudflare hook when CLOUDFLARE_DEPLOY_HOOK_URL is set. */
@Configuration
class PublishingConfig {

    private static final Logger log = LoggerFactory.getLogger(PublishingConfig.class);
    private static final String HOOK_HOST = "api.cloudflare.com";

    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    static final Duration READ_TIMEOUT = Duration.ofSeconds(15);

    @Bean
    SiteRebuildTrigger siteRebuildTrigger(@Value("${app.publishing.deploy-hook-url:}") String hookUrl) {
        if (hookUrl == null || hookUrl.isBlank()) {
            return new NotConfigured();
        }
        String url = hookUrl.strip();
        if (!isAcceptedHookUrl(url)) {
            log.warn("CLOUDFLARE_DEPLOY_HOOK_URL is not a Cloudflare deploy hook URL: publishing disabled");
            return new NotConfigured();
        }
        return new CloudflareDeployHook(RestClient.builder().requestFactory(hookRequestFactory()), url);
    }

    static SimpleClientHttpRequestFactory hookRequestFactory() {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return requestFactory;
    }

    /** The hook is a credential: it may only ever be POSTed to https://api.cloudflare.com. */
    static boolean isAcceptedHookUrl(String url) {
        try {
            URI uri = new URI(url);
            return "https".equalsIgnoreCase(uri.getScheme())
                    && HOOK_HOST.equalsIgnoreCase(uri.getHost())
                    && uri.getPort() == -1
                    && uri.getUserInfo() == null;
        } catch (URISyntaxException invalid) {
            return false;
        }
    }

    /** Local development, or the Render variable is missing: publishing answers 503. */
    static final class NotConfigured implements SiteRebuildTrigger {

        @Override
        public boolean isConfigured() {
            return false;
        }

        @Override
        public Optional<String> trigger() {
            throw new PublishingNotConfiguredException();
        }
    }
}
