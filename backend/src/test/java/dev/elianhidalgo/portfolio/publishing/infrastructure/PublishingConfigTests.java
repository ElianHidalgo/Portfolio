package dev.elianhidalgo.portfolio.publishing.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** Only a Cloudflare API address may ever receive the deploy hook POST. */
@ExtendWith(OutputCaptureExtension.class)
class PublishingConfigTests {

    @ParameterizedTest
    @ValueSource(strings = {
        "https://api.cloudflare.com/client/v4/workers/builds/deploy_hooks/x",
        "HTTPS://API.CLOUDFLARE.COM/x"
    })
    void acceptsCloudflareHookUrls(String url) {
        assertThat(PublishingConfig.isAcceptedHookUrl(url)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "http://api.cloudflare.com/x",
        "https://api.cloudflare.com:8443/x",
        "https://evil.example/x",
        "https://api.cloudflare.com.evil.example/x",
        "https://user@api.cloudflare.com/x",
        "not a url"
    })
    void rejectsEverythingElse(String url) {
        assertThat(PublishingConfig.isAcceptedHookUrl(url)).isFalse();
    }

    @Test
    void surroundingSpacesAreStrippedBeforeChecking() {
        var trigger = new PublishingConfig().siteRebuildTrigger("  https://api.cloudflare.com/x  ");

        assertThat(trigger.isConfigured()).isTrue();
    }

    @Test
    void hookClientUsesTheConfiguredTimeouts() {
        var factory = PublishingConfig.hookRequestFactory();

        assertThat(factory).extracting("connectTimeout").isEqualTo((int) Duration.ofSeconds(5).toMillis());
        assertThat(factory).extracting("readTimeout").isEqualTo((int) Duration.ofSeconds(15).toMillis());
    }

    @Test
    void foreignUrlDisablesPublishingWithoutLoggingIt(CapturedOutput output) {
        var trigger = new PublishingConfig().siteRebuildTrigger("https://evil.example/x");

        assertThat(trigger.isConfigured()).isFalse();
        assertThat(output.getAll()).doesNotContain("evil.example");
    }
}
