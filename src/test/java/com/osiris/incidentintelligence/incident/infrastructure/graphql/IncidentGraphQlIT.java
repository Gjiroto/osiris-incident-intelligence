package com.osiris.incidentintelligence.incident.infrastructure.graphql;

import java.util.UUID;

import com.osiris.incidentintelligence.incident.infrastructure.IsolatedPostgresTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Timeout(30)
class IncidentGraphQlIT extends IsolatedPostgresTest {

	private GraphQlTester api;

	@BeforeEach
	void setUp(@LocalServerPort int port) {
		api = HttpGraphQlTester.create(WebTestClient.bindToServer()
				.baseUrl("http://127.0.0.1:" + port + "/graphql").build());
	}

	@Test
	void persistsAllTransitionsAndKeepsCompletedIncidentTerminal(@Autowired DatabaseClient database) {
		String id = createIncident();
		transition("startIncidentAnalysis", id, "ANALYZING");
		transition("failIncidentAnalysis", id, "FAILED");
		transition("retryIncidentAnalysis", id, "ANALYZING");
		transition("completeIncidentAnalysis", id, "COMPLETED");

		api.document("mutation($id: ID!) { retryIncidentAnalysis(id: $id) { id } }")
				.variable("id", id).execute().errors()
				.expect(error -> "INVALID_TRANSITION".equals(error.getExtensions().get("code"))).verify();
		api.document("query($id: ID!) { incident(id: $id) { service status } }")
				.variable("id", id).execute()
				.path("incident.service").entity(String.class).isEqualTo("payments")
				.path("incident.status").entity(String.class).isEqualTo("COMPLETED");

		StepVerifier.create(database.sql("SELECT status, version FROM incidents WHERE id = :id")
				.bind("id", UUID.fromString(id)).fetch().one())
				.assertNext(row -> assertThat(row).containsEntry("status", "COMPLETED").containsEntry("version", 4L))
				.verifyComplete();
	}

	@Test
	void returnsOnlyTheRequestedPageOfFailedIncidents() {
		String first = createIncident();
		String second = createIncident();
		transition("startIncidentAnalysis", first, "ANALYZING");
		transition("failIncidentAnalysis", first, "FAILED");
		transition("startIncidentAnalysis", second, "ANALYZING");
		transition("failIncidentAnalysis", second, "FAILED");
		createIncident();

		String pages = """
				{
				  first: incidents(status: FAILED, limit: 1, offset: 0) { id }
				  second: incidents(status: FAILED, limit: 1, offset: 1) { id }
				  end: incidents(status: FAILED, limit: 1, offset: 2) { id }
				}
				""";
		var response = api.document(pages).execute();
		String pageOne = response.path("first[0].id").entity(String.class).get();
		String pageTwo = response.path("second[0].id").entity(String.class).get();
		assertThat(java.util.List.of(pageOne, pageTwo)).containsExactlyInAnyOrder(first, second);
		response.path("end").entityList(Object.class).hasSize(0);
	}

	private String createIncident() {
		return api.document("""
				mutation {
				  createIncident(input: {service: "payments", description: "Gateway timeout"}) { id status }
				}
				""").execute().path("createIncident.status").entity(String.class).isEqualTo("PENDING")
				.path("createIncident.id").entity(String.class).get();
	}

	private void transition(String operation, String id, String expectedStatus) {
		api.document("mutation($id: ID!) { " + operation + "(id: $id) { id status } }")
				.variable("id", id).execute().path(operation + ".id").entity(String.class).isEqualTo(id)
				.path(operation + ".status").entity(String.class).isEqualTo(expectedStatus);
	}
}
