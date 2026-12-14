package dev.regressionlab.testmanagement.infra.security;

import static dev.regressionlab.testmanagement.infra.security.AccessIdentity.Permission.*;
import static org.springframework.http.HttpMethod.*;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

@Configuration(proxyBeanMethods = false)
class AccessConfiguration {
    private static final String CASES = "/api/v1/test-cases";
    private static final String RUNS = "/api/v1/test-runs";
    private static final String POLICY = "/api/v1/quality-gate-policy";
    private final AccessIdentity identity;
    private final JdbcClient jdbc;

    AccessConfiguration(AccessIdentity identity, JdbcClient jdbc) {
        this.identity = identity;
        this.jdbc = jdbc;
    }

    @Scheduled(fixedDelayString = "24h", initialDelayString = "1h")
    void expireAudit() {
        jdbc.sql("delete from audit_effects where occurred_at < current_timestamp - interval '90 days'").update();
    }

    @Bean
    SecurityFilterChain access(HttpSecurity http, Environment env, ObjectProvider<ClientRegistrationRepository> clients,
                               ObjectProvider<JwtDecoder> tokens) throws Exception {
        http.requestCache(AbstractHttpConfigurer::disable).logout(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable).httpBasic(AbstractHttpConfigurer::disable);
        if (env.acceptsProfiles(Profiles.of("worker"))) {
            return http.authorizeHttpRequests(r -> r.requestMatchers("/actuator/**").permitAll()
                    .anyRequest().denyAll()).build();
        }
        if (identity.mode() == AccessIdentity.Mode.DEMO) {
            if (jdbc.sql("select protected_since is not null from installation_access").query(Boolean.class).single()) {
                throw new IllegalStateException("This installation requires OIDC.");
            }
            return http.csrf(AbstractHttpConfigurer::disable)
                    .authorizeHttpRequests(r -> r.anyRequest().permitAll()).build();
        }
        var registrations = clients.getObject();
        var decoder = tokens.getObject();
        var csrf = new HttpSessionCsrfTokenRepository();
        http.addFilterAfter(new SessionBoundaryFilter(), SecurityContextHolderFilter.class)
                .csrf(c -> c.csrfTokenRepository(csrf).csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                        .ignoringRequestMatchers(req -> req.getHeader("Authorization") != null || req.getSession(false) == null))
                .exceptionHandling(e -> e.authenticationEntryPoint((q, p, ex) -> AccessFailure.write(p, 401, ex))
                        .accessDeniedHandler((q, p, ex) -> AccessFailure.write(p, identity.current().authenticated() ? 403 : 401, ex)))
                .oauth2Login(o -> o.clientRegistrationRepository(registrations)
                        .loginPage("/auth/login")
                        .authorizationEndpoint(a -> a.authorizationRequestResolver(OidcConfiguration.login(registrations)))
                        .redirectionEndpoint(r -> r.baseUri("/auth/callback"))
                        .successHandler((req, res, auth) -> {
                            // Initialize once before concurrent tabs can observe distinct lazy tokens.
                            csrf.saveToken(csrf.generateToken(req), req, res);
                            res.sendRedirect("/");
                        })
                        .failureHandler((req, res, error) -> res.sendRedirect("/?login=failed")))
                .oauth2ResourceServer(o -> o.jwt(j -> j.decoder(decoder))
                        .authenticationEntryPoint((q, p, ex) -> AccessFailure.write(p, 401, ex))
                        .accessDeniedHandler((q, p, ex) -> AccessFailure.write(p, 403, ex)))
                .authorizeHttpRequests(r -> r.requestMatchers("/actuator/**", "/auth/login", "/auth/callback").permitAll()
                        .requestMatchers(GET, "/api/v1/session").permitAll()
                        .requestMatchers(POST, "/api/v1/session/logout").access((a, context) ->
                                new AuthorizationDecision(identity.current().authenticated()
                                        && !"SERVICE".equals(identity.current().role())))
                        .requestMatchers(GET, CASES, CASES + "/*", RUNS, RUNS + "/*", RUNS + "/*/comparison",
                                RUNS + "/*/items/*/attempts", RUNS + "/*/imports", RUNS + "/*/imports/*",
                                RUNS + "/*/imports/*/entries", RUNS + "/*/quality-gate", POLICY).access(require(READ))
                        .requestMatchers(POST, CASES, CASES + "/*/archive").access(require(EDIT_CATALOG))
                        .requestMatchers(PUT, CASES + "/*").access(require(EDIT_CATALOG))
                        .requestMatchers(POST, RUNS, RUNS + "/*/close", RUNS + "/*/imports").access(require(EXECUTE_RUN))
                        .requestMatchers(PUT, RUNS + "/*/items/*/result").access(require(EXECUTE_RUN))
                        .requestMatchers(PUT, POLICY).access(require(MANAGE_POLICY)).anyRequest().denyAll());
        var chain = http.build();
        jdbc.sql("update installation_access set protected_since=clock_timestamp() where protected_since is null").update();
        return chain;
    }

    private AuthorizationManager<RequestAuthorizationContext> require(AccessIdentity.Permission permission) {
        return (auth, context) -> new AuthorizationDecision(identity.current().permissions().contains(permission));
    }
}
