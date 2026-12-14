package dev.regressionlab.testmanagement.infra.security;

import dev.regressionlab.testmanagement.application.port.CurrentActor;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public final class AccessIdentity implements CurrentActor {
    public enum Mode { DEMO, OIDC }
    public enum Permission { READ, EDIT_CATALOG, EXECUTE_RUN, MANAGE_POLICY }
    public record Access(Mode mode, boolean authenticated, String role, String actorRef, String displayName,
                         List<Permission> permissions) {}

    private final Mode mode;
    private final boolean worker;

    public AccessIdentity(@Value("${regression-lab.access.mode}") Mode mode, Environment environment) {
        this.mode = mode;
        this.worker = environment.acceptsProfiles(Profiles.of("worker"));
    }

    public Mode mode() { return mode; }

    public Access current() {
        if (mode == Mode.DEMO) return new Access(mode, false, null, null, null, List.of(Permission.values()));
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()) {
            if (auth.getPrincipal() instanceof OidcUser user) {
                var roles = user.getIdToken().getClaimAsStringList("rl_roles");
                String role = roles == null ? null : List.of("ADMIN", "TESTER", "VIEWER").stream()
                        .filter(roles::contains).findFirst().orElse(null);
                List<Permission> permissions = switch (role) {
                    case "ADMIN" -> List.of(Permission.values());
                    case "TESTER" -> List.of(Permission.READ, Permission.EDIT_CATALOG, Permission.EXECUTE_RUN);
                    case "VIEWER" -> List.of(Permission.READ);
                    case null, default -> List.of();
                };
                return new Access(mode, true, role, hash(user.getIssuer() + "|user|" + user.getSubject()),
                        user.getPreferredUsername(), permissions);
            }
            if (auth.getPrincipal() instanceof Jwt jwt) {
                var scopes = auth.getAuthorities().stream().map(a -> a.getAuthority()).toList();
                List<Permission> permissions = !scopes.contains("SCOPE_rl.read") ? List.of()
                        : scopes.contains("SCOPE_rl.execute") ? List.of(Permission.READ, Permission.EXECUTE_RUN)
                        : List.of(Permission.READ);
                return new Access(mode, true, "SERVICE", hash(jwt.getIssuer() + "|client|" + jwt.getClaimAsString("azp")),
                        null, permissions);
            }
        }
        return new Access(mode, false, null, null, null, List.of());
    }

    @Override
    public String reference() {
        if (worker) return "worker";
        if (mode == Mode.DEMO) return "demo";
        String ref = current().actorRef();
        if (ref == null) throw new IllegalStateException("Missing actor.");
        return ref;
    }

    private static String hash(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
