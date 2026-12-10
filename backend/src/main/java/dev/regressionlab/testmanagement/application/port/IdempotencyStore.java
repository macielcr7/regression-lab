package dev.regressionlab.testmanagement.application.port;

import java.util.Optional;
import java.util.UUID;

public interface IdempotencyStore {
    record Key(String method, String path, UUID value) {
    }

    record Completed(String fingerprint, UUID resourceId) {
    }

    Optional<Completed> reserve(Key key, String fingerprint);

    void complete(Key key, UUID resourceId);
}
