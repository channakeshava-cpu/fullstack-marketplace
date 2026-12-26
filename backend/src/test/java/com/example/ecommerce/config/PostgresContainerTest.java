package com.example.ecommerce.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestContainerConfiguration.class)
class PostgresContainerTest {

    @Test
    void postgresContainerStartsAndApplicationContextLoads() {
        // If the application context loads, PostgreSQL and Flyway initialized successfully.
    }
}