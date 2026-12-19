package com.osiris.incidentintelligence.incident.infrastructure.graphql;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import com.osiris.incidentintelligence.incident.application.IncidentConflictException;
import com.osiris.incidentintelligence.incident.application.IncidentPersistenceException;
import com.osiris.incidentintelligence.incident.application.port.out.IncidentRepositoryPort;
import com.osiris.incidentintelligence.incident.application.port.out.IncidentRepositoryPort.VersionedIncident;
import com.osiris.incidentintelligence.incident.domain.Incident;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import static com.osiris.incidentintelligence.incident.domain.IncidentStatus.PENDING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = "spring.flyway.enabled=false")
@ActiveProfiles("test")
class IncidentGraphQlTests {

	private static final String CREATE = """
			mutation($input: CreateIncidentInput!) {
			  createIncident(input: $input) { id service description status createdAt updatedAt }
			}
			""";
	private static final String LOOKUP = "query($id: ID!) { incident(id: $id) { id service status } }";

	@MockitoBean IncidentRepositoryPort repository;
	private GraphQlTester api;

	@BeforeEach
	void setUp(@Autowired ApplicationContext context) {
		api = HttpGraphQlTester.create(WebTestClient.bindToApplicationContext(context)
				.configureClient().baseUrl("/graphql").build());
	}

	@Test
	void createsIncidentAtServiceLengthBoundary() {
		String service = "a".repeat(120);
		when(repository.insert(any())).thenReturn(Mono.empty());
		api.document(CREATE).variable("input", Map.of("service", service, "description", "Timeout"))
				.execute().path("createIncident.service").entity(String.class).isEqualTo(service)
				.path("createIncident.status").entity(String.class).isEqualTo("PENDING")
				.path("createIncident.description").entity(String.class).isEqualTo("Timeout")
				.path("createIncident.id").entity(String.class).satisfies(UUID::fromString)
				.path("createIncident.createdAt").entity(String.class).satisfies(Instant::parse)
				.path("createIncident.updatedAt").entity(String.class).satisfies(Instant::parse);
	}

	@ParameterizedTest
	@CsvSource({"'  ',Timeout", "payments,''"})
	void rejectsBlankFields(String service, String description) {
		assertError(api.document(CREATE).variable("input", Map.of("service", service, "description", description))
				.execute(), "INVALID_INPUT");
		verifyNoInteractions(repository);
	}

	@Test
	void rejectsOversizedService() {
		assertError(api.document(CREATE).variable("input", Map.of("service", "x".repeat(121), "description", "A"))
				.execute(), "INVALID_INPUT");
		verifyNoInteractions(repository);
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"{ incident(id: \"1-2-3-4-5\") { id } }",
			"mutation { startIncidentAnalysis(id: \"bad\") { id } }",
			"mutation { createIncident(input: {service: \"A\"}) { id } }",
			"mutation { createIncident(input: {description: \"A\"}) { id } }",
			"{ incidents(limit: 0) { id } }",
			"{ incidents(limit: 101) { id } }",
			"{ incidents(offset: -1) { id } }",
			"{ incidents(status: QUEUED) { id } }"
	})
	void rejectsInvalidArgumentsBeforePersistence(String document) {
		assertError(api.document(document).execute(), "INVALID_INPUT");
		verifyNoInteractions(repository);
	}

	@Test
	void rejectsAnInvalidEnumVariableWithoutEchoingItsValue() {
		assertError(api.document("query($s: IncidentStatus){ incidents(status: $s) { id } }")
				.variable("s", "private diagnostic").execute(), "INVALID_INPUT");
		verifyNoInteractions(repository);
	}

	@Test
	void masksUnexpectedFailures() {
		UUID id = UUID.randomUUID();
		when(repository.findById(id)).thenReturn(Mono.error(new RuntimeException("private diagnostic")));
		assertError(api.document(LOOKUP).variable("id", id.toString()).execute(), "INTERNAL_ERROR");
	}

	@Test
	void looksUpExistingIncident() {
		Incident incident = stored();
		api.document(LOOKUP).variable("id", incident.id().toString()).execute()
				.path("incident.service").entity(String.class).isEqualTo("payments")
				.path("incident.id").entity(String.class).isEqualTo(incident.id().toString());
	}

	@Test
	void paginatesAndFilters() {
		var incident = Incident.create("payments", "Timeout", Instant.EPOCH);
		when(repository.list(PENDING, 1, 3)).thenReturn(Flux.just(incident));
		api.document("{ incidents(status: PENDING, limit: 1, offset: 3) { id } }").execute()
				.path("incidents[*].id").entityList(String.class).containsExactly(incident.id().toString());
	}

	@Test
	void defaultsToFirstPageWithoutFilter() {
		when(repository.list(null, 20, 0)).thenReturn(Flux.empty());
		api.document("{ incidents { id } }").execute().path("incidents").entityList(Object.class).hasSize(0);
	}

	@Test
	void missingIncidentHasTypedErrorAndNullData() {
		UUID id = UUID.randomUUID();
		when(repository.findById(id)).thenReturn(Mono.empty());
		assertError(api.document(LOOKUP).variable("id", id.toString()).execute(), "INCIDENT_NOT_FOUND")
				.path("incident").valueIsNull();
	}

	@Test
	void rejectsCompletingPendingIncident() {
		var incident = stored();
		assertError(api.document("mutation($id: ID!){ completeIncidentAnalysis(id: $id) { id } }")
				.variable("id", incident.id().toString()).execute(), "INVALID_TRANSITION");
	}

	@Test
	void mapsConcurrentUpdateConflict() {
		var incident = stored();
		when(repository.updateStatus(incident, 2)).thenReturn(Mono.error(new IncidentConflictException(incident.id())));
		assertError(api.document("mutation($id: ID!){ startIncidentAnalysis(id: $id) { id } }")
				.variable("id", incident.id().toString()).execute(), "INCIDENT_CONFLICT");
	}

	@Test
	void hidesPersistenceDetails() {
		UUID id = UUID.randomUUID();
		when(repository.findById(id)).thenReturn(Mono.error(
				new IncidentPersistenceException(new RuntimeException("private diagnostic"))));
		assertError(api.document(LOOKUP).variable("id", id.toString()).execute(), "PERSISTENCE_ERROR");
	}

	private Incident stored() {
		var incident = Incident.create("payments", "Timeout", Instant.EPOCH);
		when(repository.findById(incident.id())).thenReturn(Mono.just(new VersionedIncident(incident, 2)));
		return incident;
	}

	private GraphQlTester.Traversable assertError(GraphQlTester.Response response, String code) {
		return response.errors().satisfy(errors -> assertThat(errors).singleElement().satisfies(error -> {
			assertThat(error.getExtensions()).containsEntry("code", code).containsKey("traceId")
					.doesNotContainKeys("exception", "stacktrace");
			assertThat(error.getMessage()).doesNotContain("private diagnostic", "Exception", "SELECT", "INSERT");
		}));
	}
}
