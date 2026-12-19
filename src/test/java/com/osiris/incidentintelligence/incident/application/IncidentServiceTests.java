package com.osiris.incidentintelligence.incident.application;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.function.Function;

import com.osiris.incidentintelligence.incident.application.port.in.AnalysisOperations;
import com.osiris.incidentintelligence.incident.application.port.in.IncidentOperations;
import com.osiris.incidentintelligence.incident.application.port.out.IncidentRepositoryPort;
import com.osiris.incidentintelligence.incident.application.port.out.IncidentRepositoryPort.VersionedIncident;
import com.osiris.incidentintelligence.incident.domain.Incident;
import com.osiris.incidentintelligence.incident.domain.IncidentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static com.osiris.incidentintelligence.incident.domain.IncidentStatus.ANALYZING;
import static com.osiris.incidentintelligence.incident.domain.IncidentStatus.COMPLETED;
import static com.osiris.incidentintelligence.incident.domain.IncidentStatus.FAILED;
import static com.osiris.incidentintelligence.incident.domain.IncidentStatus.PENDING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IncidentServiceTests {

	private static final Instant NOW = Instant.parse("2026-12-15T12:00:00Z");
	private static final long VERSION = 7L;

	@Mock
	private IncidentRepositoryPort repository;
	private IncidentOperations incidents;
	private AnalysisOperations analysis;

	@BeforeEach
	void setUp() {
		var service = new IncidentService(repository, Clock.fixed(NOW, ZoneOffset.UTC));
		incidents = service;
		analysis = service;
	}

	@Test
	void createsAndSavesOnlyOnSubscription() {
		when(repository.insert(any())).thenReturn(Mono.empty());
		Mono<Incident> result = incidents.create("payments", "Timeout");
		verifyNoInteractions(repository);

		StepVerifier.create(result).assertNext(created -> {
			assertThat(created.status()).isEqualTo(PENDING);
			assertThat(created.service()).isEqualTo("payments");
			assertThat(created.description()).isEqualTo("Timeout");
			assertThat(created.createdAt()).isEqualTo(NOW);
			verify(repository).insert(created);
		}).verifyComplete();
	}

	@ParameterizedTest
	@CsvSource({"'',Timeout", "payments,'  '"})
	void rejectsInvalidInputWithoutWriting(String service, String description) {
		StepVerifier.create(incidents.create(service, description))
				.verifyError(IllegalArgumentException.class);
		verifyNoInteractions(repository);
	}

	@Test
	void returnsTheIncidentWithoutExposingItsVersion() {
		Incident incident = pending();
		givenStored(incident);
		StepVerifier.create(incidents.findById(incident.id())).expectNext(incident).verifyComplete();
	}

	@Test
	void reportsMissingIncidentOnLookupAndAnalysis() {
		UUID id = UUID.randomUUID();
		when(repository.findById(id)).thenReturn(Mono.empty());

		StepVerifier.create(incidents.findById(id)).verifyError(IncidentNotFoundException.class);
		StepVerifier.create(analysis.startAnalysis(id)).verifyError(IncidentNotFoundException.class);
		verify(repository, times(2)).findById(id);
		verifyNoMoreInteractions(repository);
	}

	@Test
	void rejectsMissingIdBeforeReading() {
		StepVerifier.create(incidents.findById(null)).verifyError(IllegalArgumentException.class);
		StepVerifier.create(analysis.retryAnalysis(null)).verifyError(IllegalArgumentException.class);
		verifyNoInteractions(repository);
	}

	@Test
	void forwardsFilterAndPagePreservingRepositoryOrder() {
		Incident first = pending();
		Incident second = pending();
		when(repository.list(PENDING, 2, 10)).thenReturn(Flux.just(first, second));

		StepVerifier.create(incidents.list(PENDING, 2, 10)).expectNext(first, second).verifyComplete();
	}

	@Test
	void acceptsAnEmptyUnfilteredPage() {
		when(repository.list(null, 100, 0)).thenReturn(Flux.empty());
		StepVerifier.create(incidents.list(null, 100, 0)).verifyComplete();
	}

	@ParameterizedTest
	@CsvSource({"0,0", "101,0", "1,-1"})
	void rejectsInvalidPages(int limit, int offset) {
		StepVerifier.create(incidents.list(null, limit, offset)).verifyError(IllegalArgumentException.class);
		verifyNoInteractions(repository);
	}

	@Test
	void startsPendingAnalysis() {
		assertTransition(pending(), analysis::startAnalysis, ANALYZING);
	}

	@Test
	void completesRunningAnalysis() {
		assertTransition(analyzing(), analysis::completeAnalysis, COMPLETED);
	}

	@Test
	void failsRunningAnalysis() {
		assertTransition(analyzing(), analysis::failAnalysis, FAILED);
	}

	@Test
	void retriesFailedAnalysisExplicitly() {
		Incident incident = analyzing();
		incident.failAnalysis(NOW.minusSeconds(1));
		assertTransition(incident, analysis::retryAnalysis, ANALYZING);
	}

	@Test
	void rejectedTransitionNeverReachesTheWritePort() {
		Incident incident = pending();
		givenStored(incident);

		StepVerifier.create(analysis.completeAnalysis(incident.id())).verifyError(IllegalStateException.class);
		assertThat(incident.status()).isEqualTo(PENDING);
		verify(repository).findById(incident.id());
		verifyNoMoreInteractions(repository);
	}

	@Test
	void propagatesVersionConflictWithoutReloadOrRetry() {
		Incident incident = pending();
		givenStored(incident);
		var conflict = new IncidentConflictException(incident.id());
		when(repository.updateStatus(incident, VERSION)).thenReturn(Mono.error(conflict));

		StepVerifier.create(analysis.startAnalysis(incident.id())).expectErrorMatches(e -> e == conflict).verify();
		verify(repository).findById(incident.id());
		verify(repository).updateStatus(incident, VERSION);
		verifyNoMoreInteractions(repository);
	}

	@Test
	void propagatesInsertFailureWithoutEmittingAnIncident() {
		var failure = new RuntimeException("Insert failed");
		when(repository.insert(any())).thenReturn(Mono.error(failure));
		StepVerifier.create(incidents.create("payments", "Timeout")).expectErrorMatches(e -> e == failure).verify();
	}

	@Test
	void failedWriteDoesNotEmitTheModifiedIncidentOrRepeatTheTransition() {
		Incident incident = analyzing();
		givenStored(incident);
		var failure = new RuntimeException("Update failed");
		when(repository.updateStatus(incident, VERSION)).thenReturn(Mono.error(failure));

		StepVerifier.create(analysis.failAnalysis(incident.id())).expectErrorMatches(e -> e == failure).verify();
		verify(repository).findById(incident.id());
		verify(repository).updateStatus(incident, VERSION);
		verifyNoMoreInteractions(repository);
	}

	@Test
	void preservesReadFailureInsteadOfReportingMissingIncident() {
		UUID id = UUID.randomUUID();
		var failure = new RuntimeException("Read failed");
		when(repository.findById(id)).thenReturn(Mono.error(failure));
		StepVerifier.create(analysis.startAnalysis(id)).expectErrorMatches(e -> e == failure).verify();
		verify(repository).findById(id);
		verifyNoMoreInteractions(repository);
	}

	private void assertTransition(Incident incident, Function<UUID, Mono<Incident>> operation, IncidentStatus expected) {
		givenStored(incident);
		when(repository.updateStatus(incident, VERSION)).thenReturn(Mono.empty());
		Mono<Incident> result = operation.apply(incident.id());
		verifyNoInteractions(repository);

		StepVerifier.create(result).assertNext(updated -> {
			assertThat(updated).isSameAs(incident);
			assertThat(updated.status()).isEqualTo(expected);
			assertThat(updated.updatedAt()).isEqualTo(NOW);
		}).verifyComplete();
		verify(repository).updateStatus(incident, VERSION);
	}

	private void givenStored(Incident incident) {
		when(repository.findById(incident.id())).thenReturn(Mono.just(new VersionedIncident(incident, VERSION)));
	}

	private static Incident pending() {
		return Incident.create("payments", "Timeout", NOW.minusSeconds(3));
	}

	private static Incident analyzing() {
		Incident incident = pending();
		incident.startAnalysis(NOW.minusSeconds(2));
		return incident;
	}
}
