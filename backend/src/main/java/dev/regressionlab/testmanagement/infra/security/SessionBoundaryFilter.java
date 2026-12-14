package dev.regressionlab.testmanagement.infra.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.filter.OncePerRequestFilter;

final class SessionBoundaryFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var credentials = Collections.list(request.getHeaders("Authorization"));
        if (!credentials.isEmpty() && (credentials.size() != 1 ||
                !credentials.getFirst().regionMatches(true, 0, "Bearer ", 0, 7)
                || request.getCookies() != null && Arrays.stream(request.getCookies())
                .anyMatch(cookie -> "RL_SESSION".equals(cookie.getName())))) {
            AccessFailure.write(response, 401, null);
            return;
        }

        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof OidcUser user
                && !Instant.now().isBefore(user.getIdToken().getIssuedAt().plusSeconds(300))) {
            var session = request.getSession(false);
            if (session != null) session.invalidate();
            SecurityContextHolder.clearContext();
        }
        chain.doFilter(request, response);
    }
}
