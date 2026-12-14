package dev.regressionlab.testmanagement.infra.security;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Only check the provider for a new browser login. Existing sessions and service tokens are independent. */
@Component
@Profile("!worker")
@ConditionalOnProperty(name = "regression-lab.access.mode", havingValue = "OIDC")
final class LoginAvailability implements AutoCloseable {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();
    private final HttpRequest request;
    private volatile long validUntil;

    LoginAvailability(@Value("${RL_OIDC_INTERNAL}") String internal) {
        request = HttpRequest.newBuilder(URI.create(internal + "/protocol/openid-connect/certs"))
                .timeout(Duration.ofSeconds(2)).GET().build();
    }

    boolean available() {
        if (System.currentTimeMillis() < validUntil) return true;
        try {
            if (client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() != 200) return false;
            validUntil = System.currentTimeMillis() + 3000;
            return true;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        } catch (IOException unavailable) {
            return false;
        }
    }

    @Override
    public void close() {
        client.close();
    }
}
