package dev.regressionlab.testmanagement.application.port;

import java.util.function.Supplier;

public interface TransactionRunner {
    <T> T snapshot(Supplier<T> work);

    <T> T execute(Supplier<T> work);
}
