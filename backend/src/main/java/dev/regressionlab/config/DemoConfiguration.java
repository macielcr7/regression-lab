package dev.regressionlab.config;

import javax.sql.DataSource;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "regression-lab.demo-enabled", havingValue = "true")
class DemoConfiguration {
    @Bean
    ApplicationRunner demoData(DataSource dataSource, JdbcTemplate jdbc, TransactionTemplate transactions) {
        var populator = new ResourceDatabasePopulator(
                new ClassPathResource("demo/test-cases.sql"), new ClassPathResource("demo/test-runs.sql"));
        populator.setSqlScriptEncoding("UTF-8");
        return args -> transactions.executeWithoutResult(transaction -> {
            if (!emptyCatalog(jdbc)) {
                return;
            }
            // Two API replicas starting together must agree on whether this is a fresh installation.
            jdbc.execute("lock table test_cases in share row exclusive mode");
            if (emptyCatalog(jdbc)) {
                populator.execute(dataSource);
            }
        });
    }

    private boolean emptyCatalog(JdbcTemplate jdbc) {
        return Boolean.FALSE.equals(jdbc.queryForObject("select exists(select 1 from test_cases)", Boolean.class));
    }
}
