package com.osiris.incidentintelligence.incident.infrastructure.config;

import java.sql.SQLException;

import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class MigrationConfiguration {

	@Bean
	FlywayMigrationStrategy migrateOsirisOnly() {
		return flyway -> {
			try (var connection = flyway.getConfiguration().getDataSource().getConnection();
					var statement = connection.createStatement();
					var result = statement.executeQuery("SELECT current_database()")) {
				if (!result.next() || !"osiris_db".equals(result.getString(1))) {
					throw new IllegalStateException("Flyway requires osiris_db");
				}
			} catch (SQLException failure) {
				throw new IllegalStateException("Unable to verify the Flyway target", failure);
			}
			flyway.migrate();
		};
	}
}
