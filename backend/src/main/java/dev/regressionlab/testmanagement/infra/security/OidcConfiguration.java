package dev.regressionlab.testmanagement.infra.security;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Duration;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.security.oauth2.client.registration.*;
import org.springframework.security.oauth2.client.web.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.util.Assert;

@Configuration(proxyBeanMethods = false)
@Profile("!worker")
@ConditionalOnProperty(name = "regression-lab.access.mode", havingValue = "OIDC")
class OidcConfiguration {
    private final String issuer;
    private final String internal;
    private final String web;
    private final String secret;
    private final Set<String> services;

    OidcConfiguration(Environment env) {
        issuer = address(env, "RL_OIDC_ISSUER");
        internal = address(env, "RL_OIDC_INTERNAL") + "/protocol/openid-connect";
        web = address(env, "RL_WEB_ORIGIN");
        secret = env.getRequiredProperty("RL_BROWSER_SECRET");
        Assert.hasText(secret, "Browser secret required");
        services = Set.of(env.getRequiredProperty("RL_SERVICE_CLIENTS").split(","));
        Assert.isTrue(services.stream().noneMatch(String::isBlank), "Service client required");
        Assert.isTrue(!services.contains("rl-browser"), "Separate service and browser clients");
        if (web.startsWith("https:")) {
            Assert.isTrue(env.getProperty("server.servlet.session.cookie.secure", Boolean.class, true),
                    "Secure cookie required");
        }
    }

    private static String address(Environment env, String key) {
        var raw = env.getRequiredProperty(key);
        var uri = URI.create(raw);
        Assert.isTrue(uri.getHost() != null && uri.getUserInfo() == null && uri.getQuery() == null
                && uri.getFragment() == null && !raw.endsWith("/") && ("https".equals(uri.getScheme())
                || "http".equals(uri.getScheme()) && Set.of("localhost", "127.0.0.1", "keycloak").contains(uri.getHost())),
                "Expected HTTPS or local lab origin");
        return raw;
    }

    @Bean
    ClientRegistrationRepository clients() {
        var client = ClientRegistration.withRegistrationId("lab")
                .clientId("rl-browser").clientSecret(secret)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .scope("openid", "profile").redirectUri(web + "/auth/callback")
                .issuerUri(issuer).authorizationUri(issuer + "/protocol/openid-connect/auth")
                .tokenUri(internal + "/token").jwkSetUri(internal + "/certs")
                .clientName("Regression Lab").build();
        return new InMemoryClientRegistrationRepository(client);
    }

    @Bean
    JwtDecoder serviceTokens() {
        var decoder = NimbusJwtDecoder.withJwkSetUri(internal + "/certs").build();
        decoder.setJwtValidator(serviceValidator(issuer, services));
        return decoder;
    }

    static OAuth2TokenValidator<Jwt> serviceValidator(String issuer, Set<String> services) {
        OAuth2TokenValidator<Jwt> service = jwt -> {
            var issued = jwt.getIssuedAt();
            var expires = jwt.getExpiresAt();
            String client = jwt.getClaimAsString("azp");
            if (issued != null && expires != null && expires.isAfter(issued)
                    && Duration.between(issued, expires).compareTo(Duration.ofMinutes(5)) <= 0
                    && expires.isAfter(java.time.Instant.now()) && jwt.getAudience() != null
                    && jwt.getAudience().contains("regression-lab") && "Bearer".equals(jwt.getClaimAsString("typ"))
                    && client != null && services.contains(client) && jwt.getSubject() != null) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
        };
        return new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer), service);
    }

    static OAuth2AuthorizationRequestResolver login(ClientRegistrationRepository clients) {
        var resolver = new DefaultOAuth2AuthorizationRequestResolver(clients, "/auth");
        resolver.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
        return new OAuth2AuthorizationRequestResolver() {
            public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
                return "/auth/login".equals(request.getRequestURI()) && "GET".equals(request.getMethod())
                        ? resolver.resolve(request, "lab") : null;
            }
            public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String id) {
                return resolve(request);
            }
        };
    }
}
