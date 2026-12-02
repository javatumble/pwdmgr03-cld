package com.example.vault.config;

import com.example.vault.service.LoginAttemptTracker;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.time.Clock;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.context.annotation.PropertySources;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.DataSourceInitializer;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/** The "back end" beans: settings, database, transactions, services. No web code here. */
@Configuration
@ComponentScan(basePackages = {"com.example.vault.dao", "com.example.vault.service"})
@EnableTransactionManagement
@PropertySources({
    @PropertySource("classpath:application.properties"),
    // Later sources win, so vault.properties (if it exists) overrides the defaults above.
    @PropertySource(value = "file:${vault.config:vault.properties}", ignoreResourceNotFound = true)
})
public class RootConfig {

    /** Makes ${...} placeholders in @Value work. Must be static. */
    @Bean
    public static PropertySourcesPlaceholderConfigurer placeholderConfigurer() {
        return new PropertySourcesPlaceholderConfigurer();
    }

    @Bean(destroyMethod = "close")
    public DataSource dataSource(@Value("${db.driver}") String driver,
                                 @Value("${db.url}") String url,
                                 @Value("${db.username}") String username,
                                 @Value("${db.password:}") String password,
                                 @Value("${db.pool.size:5}") int poolSize) {
        HikariConfig cfg = new HikariConfig();
        cfg.setDriverClassName(driver);
        cfg.setJdbcUrl(url);
        cfg.setUsername(username);
        cfg.setPassword(password);
        cfg.setMaximumPoolSize(poolSize);
        return new HikariDataSource(cfg);
    }

    @Bean
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean
    public PlatformTransactionManager transactionManager(DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    /** Runs db/schema.sql at start-up so the tables exist. */
    @Bean
    public DataSourceInitializer dataSourceInitializer(DataSource dataSource) {
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        populator.addScript(new ClassPathResource("db/schema.sql"));
        populator.setSqlScriptEncoding("UTF-8");
        DataSourceInitializer init = new DataSourceInitializer();
        init.setDataSource(dataSource);
        init.setDatabasePopulator(populator);
        return init;
    }

    @Bean
    public LoginAttemptTracker loginAttemptTracker(@Value("${app.login.max-attempts:5}") int max,
                                                   @Value("${app.login.lock-minutes:15}") int minutes) {
        return new LoginAttemptTracker(max, minutes, Clock.systemUTC());
    }
}
