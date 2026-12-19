package com.osiris.incidentintelligence.incident.infrastructure;

import java.util.UUID;

import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@ActiveProfiles("test")
public abstract class IsolatedPostgresTest {

	protected static final String DATABASE = "osiris_db";
	private static final String PASSWORD = UUID.randomUUID().toString();

	@Container
	static final GenericContainer<?> postgres = new GenericContainer<>("postgres:17.12-alpine3.24")
			.withEnv("POSTGRES_DB", DATABASE)
			.withEnv("POSTGRES_PASSWORD", PASSWORD)
			.withExposedPorts(5432);

	@DynamicPropertySource
	static void isolatedDatabase(DynamicPropertyRegistry properties) {
		String endpoint = "postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/" + DATABASE;
		properties.add("spring.r2dbc.url", () -> "r2dbc:" + endpoint);
		properties.add("spring.flyway.url", () -> "jdbc:" + endpoint);
		properties.add("spring.r2dbc.username", () -> "postgres");
		properties.add("spring.flyway.user", () -> "postgres");
		properties.add("spring.r2dbc.password", () -> PASSWORD);
		properties.add("spring.flyway.password", () -> PASSWORD);
		properties.add("spring.flyway.enabled", () -> true);
	}
}
