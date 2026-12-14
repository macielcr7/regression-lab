package dev.regressionlab.testmanagement.infra.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@Profile("!worker")
@RestController
@RequestMapping("/api/v1/session")
class SessionController {
    private final AccessIdentity identity;

    private final ObjectProvider<LoginAvailability> login;

    SessionController(AccessIdentity identity, ObjectProvider<LoginAvailability> login) {
        this.login = login;
        this.identity = identity;
    }

    @GetMapping
    AccessIdentity.Access session(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setHeader("Cache-Control", "no-store");
        var access = identity.current();
        if (access.mode() == AccessIdentity.Mode.OIDC && !access.authenticated() && !login.getObject().available()) {
            AccessFailure.write(response, 503, null);
            return null;
        }
        if (access.authenticated() && !"SERVICE".equals(access.role())) {
            CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
            response.setHeader("X-CSRF-Token", token.getToken());
        }
        return access;
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(HttpServletRequest request, HttpServletResponse response) {
        new SecurityContextLogoutHandler().logout(request, response, SecurityContextHolder.getContext().getAuthentication());
    }
}
