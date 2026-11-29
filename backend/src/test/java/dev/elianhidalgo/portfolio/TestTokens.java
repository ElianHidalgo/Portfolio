package dev.elianhidalgo.portfolio;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/** Mints JWTs for tests, valid or deliberately broken. */
public final class TestTokens {

    public static final String OTHER_SECRET = Base64.getEncoder().encodeToString("another-48-byte-secret-for-forged-tokens-0000000".getBytes(StandardCharsets.UTF_8));

    private TestTokens() {}

    public static String valid() {
        return signed(TestcontainersConfiguration.JWT_SECRET, "portfolio-api", Instant.now(), Duration.ofHours(2));
    }

    public static String signed(String base64Secret, String issuer, Instant issuedAt, Duration lifetime) {
        return signed(base64Secret, issuer, TestcontainersConfiguration.ADMIN_USERNAME, issuedAt, null, lifetime);
    }

    /** {@code notBefore} may be null to leave the claim out. */
    public static String signed(String base64Secret, String issuer, String subject, Instant issuedAt, Instant notBefore,
            Duration lifetime) {
        var key = new SecretKeySpec(Base64.getDecoder().decode(base64Secret), "HmacSHA256");
        var encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        var claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(subject)
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(lifetime));
        if (notBefore != null) {
            claims.notBefore(notBefore);
        }
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
                .getTokenValue();
    }

    /** {"alg":"none"} with valid claims and no signature: must never be accepted. */
    public static String unsigned() {
        var url = Base64.getUrlEncoder().withoutPadding();
        long now = Instant.now().getEpochSecond();
        String header = url.encodeToString("{\"alg\":\"none\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = url.encodeToString(("{\"iss\":\"portfolio-api\",\"sub\":\"admin\",\"iat\":" + now
                + ",\"exp\":" + (now + 3600) + "}").getBytes(StandardCharsets.UTF_8));
        return header + "." + payload + ".";
    }
}
