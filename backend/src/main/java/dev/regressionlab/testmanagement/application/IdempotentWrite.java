package dev.regressionlab.testmanagement.application;

import dev.regressionlab.testmanagement.application.port.IdempotencyStore;
import dev.regressionlab.testmanagement.application.port.TransactionRunner;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

public final class IdempotentWrite {
    public record Result<T>(T current, boolean replayed) {
    }

    private final TransactionRunner transactions;
    private final IdempotencyStore store;

    public IdempotentWrite(TransactionRunner transactions, IdempotencyStore store) {
        this.transactions = transactions;
        this.store = store;
    }

    public <T> Result<T> execute(IdempotencyStore.Key key, String fingerprint, Supplier<T> write,
                                 Function<T, UUID> resourceId, Function<UUID, T> read) {
        return transactions.execute(() -> {
            var completed = store.reserve(key, fingerprint);
            if (completed.isPresent()) {
                var original = completed.orElseThrow();
                if (!original.fingerprint().equals(fingerprint)) {
                    throw ApplicationException.idempotencyKeyReused();
                }
                return new Result<>(read.apply(original.resourceId()), true);
            }

            T result = write.get();
            store.complete(key, resourceId.apply(result));
            return new Result<>(result, false);
        });
    }
}
