package com.osiris.incidentintelligence.incident.infrastructure.config;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.Configuration;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MigrationConfigurationTests {

	@Test
	void refusesToMigrateAnotherDatabase() throws SQLException {
		var flyway = mock(Flyway.class);
		var configuration = mock(Configuration.class);
		var dataSource = mock(DataSource.class);
		var connection = mock(Connection.class);
		var statement = mock(Statement.class);
		var result = mock(ResultSet.class);
		when(flyway.getConfiguration()).thenReturn(configuration);
		when(configuration.getDataSource()).thenReturn(dataSource);
		when(dataSource.getConnection()).thenReturn(connection);
		when(connection.createStatement()).thenReturn(statement);
		when(statement.executeQuery("SELECT current_database()")).thenReturn(result);
		when(result.next()).thenReturn(true);
		when(result.getString(1)).thenReturn("other_database");

		var strategy = new MigrationConfiguration().migrateOsirisOnly();
		assertThatIllegalStateException().isThrownBy(() -> strategy.migrate(flyway));
		verify(flyway, never()).migrate();
	}
}
