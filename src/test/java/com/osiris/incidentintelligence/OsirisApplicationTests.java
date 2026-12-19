package com.osiris.incidentintelligence;

import javax.sql.DataSource;

import io.r2dbc.spi.ConnectionFactory;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.DispatcherHandler;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "spring.flyway.enabled=false")
@ActiveProfiles("test")
class OsirisApplicationTests {

	@Test
	void webFluxStartsWithoutMvc(@Autowired ApplicationContext context) {
		assertThat(context.getBeansOfType(DispatcherHandler.class)).hasSize(1);
		assertThat(context.containsBean("dispatcherServlet")).isFalse();
		WebTestClient.bindToApplicationContext(context).build()
				.get().uri("/graphiql").exchange().expectStatus().isNotFound();
	}

	@Test
	void postgresUsesReactiveInfrastructure(@Autowired ApplicationContext context) {
		var factory = context.getBean(ConnectionFactory.class);
		assertThat(factory.getMetadata().getName()).containsIgnoringCase("postgresql");
		assertThat(context.getBean(DatabaseClient.class).getConnectionFactory()).isSameAs(factory);
		assertThat(context.getBean(R2dbcTransactionManager.class).getConnectionFactory()).isSameAs(factory);
		assertThat(context.getBeansOfType(DataSource.class)).isEmpty();
		assertThat(context.getBeansOfType(Flyway.class)).isEmpty();
	}

}
