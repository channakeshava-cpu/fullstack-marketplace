package com.example.ecommerce;

import com.example.ecommerce.config.PostgresTestContainerConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestContainerConfiguration.class)
class EcommerceBackendApplicationTests {

	@Test
	void contextLoads() {
	}

}