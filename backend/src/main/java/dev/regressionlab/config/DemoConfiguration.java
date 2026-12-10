package dev.regressionlab.config;

import javax.sql.DataSource;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "regression-lab.demo-enabled", havingValue = "true")
class DemoConfiguration {
    @Bean
    ApplicationRunner demoCases(DataSource dataSource) {
        var populator = new ResourceDatabasePopulator(new ClassPathResource("demo/test-cases.sql"));
        populator.setSqlScriptEncoding("UTF-8");
        return args -> populator.execute(dataSource);
    }
}
