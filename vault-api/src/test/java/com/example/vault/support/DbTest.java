package com.example.vault.support;

import com.example.vault.config.RootConfig;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.annotation.Transactional;

/**
 * One annotation for every test that needs the real database layer: starts the RootConfig beans against an
 * in-memory H2 database, and rolls back each test's changes so tests never affect each other.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@SpringJUnitConfig(RootConfig.class)
@TestPropertySource(properties = {
    "db.driver=org.h2.Driver",
    "db.url=jdbc:h2:mem:vaulttest;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "db.username=sa",
    "db.password=",
    "app.password.min-length=8",
    "app.login.max-attempts=3"
})
@Transactional
public @interface DbTest {
}
