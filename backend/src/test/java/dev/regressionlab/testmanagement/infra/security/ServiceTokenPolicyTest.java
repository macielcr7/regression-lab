package dev.regressionlab.testmanagement.infra.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class ServiceTokenPolicyTest {
    private static final String ISSUER = "https://identity.example.test/realms/qa";
    private final Instant now = Instant.now();

    private Jwt.Builder token() {
        return Jwt.withTokenValue("fixture").header("alg", "RS256").issuer(ISSUER).subject("service-account")
                .claim("typ", "Bearer").claim("aud", java.util.List.of("regression-lab")).claim("azp", "rl-ci")
                .issuedAt(now.minusSeconds(5)).expiresAt(now.plusSeconds(295));
    }

    @Test
    void serviceClaimsAreBoundToTheProductAndClient() {
        var validator = OidcConfiguration.serviceValidator(ISSUER, Set.of("rl-ci"));
        assertThat(validator.validate(token().build()).hasErrors()).isFalse();
        for (var invalid : java.util.List.of(token().issuer("https://other.example.test"),
                token().claim("aud", java.util.List.of("other")), token().claim("azp", "rl-browser"),
                token().claim("typ", "ID"), token().expiresAt(now.minusSeconds(1)),
                token().expiresAt(now.plusSeconds(301)))) {
            assertThat(validator.validate(invalid.build()).hasErrors()).isTrue();
        }
    }
}
