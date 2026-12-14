package dev.regressionlab.testmanagement.infra.transaction;

import dev.regressionlab.testmanagement.application.port.CurrentActor;
import dev.regressionlab.testmanagement.application.port.TransactionRunner;
import java.util.function.Supplier;
import org.slf4j.MDC;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

public final class SpringTransactionRunner implements TransactionRunner {
    private final TransactionTemplate template;
    private final CurrentActor actor;
    private final JdbcClient jdbc;

    public SpringTransactionRunner(TransactionTemplate template, CurrentActor actor, JdbcClient jdbc) {
        this.actor = actor;
        this.jdbc = jdbc;
        this.template = template;
    }

    @Override
    public <T> T snapshot(Supplier<T> work) {
        var read = new TransactionTemplate(template.getTransactionManager());
        read.setReadOnly(true);
        read.setIsolationLevel(TransactionTemplate.ISOLATION_REPEATABLE_READ);
        return read.execute(status -> work.get());
    }

    @Override
    public <T> T execute(Supplier<T> work) {
        return template.execute(status -> {
            jdbc.sql("select set_config('lab.actor', :actor, true) as actor, set_config('lab.request', :request, true)")
                    .param("actor", actor.reference())
                    .param("request", java.util.Objects.toString(MDC.get("requestId"), MDC.get("traceId")))
                    .query().singleRow();
            return work.get();
        });
    }
}
