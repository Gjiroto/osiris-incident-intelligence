package com.osiris.incidentintelligence.incident.infrastructure.persistence;

import java.time.Instant;
import java.util.UUID;

import com.osiris.incidentintelligence.incident.application.IncidentConflictException;
import com.osiris.incidentintelligence.incident.application.IncidentNotFoundException;
import com.osiris.incidentintelligence.incident.application.IncidentPersistenceException;
import com.osiris.incidentintelligence.incident.application.port.in.AnalysisOperations;
import com.osiris.incidentintelligence.incident.application.port.in.IncidentOperations;
import com.osiris.incidentintelligence.incident.application.port.out.IncidentRepositoryPort;
import com.osiris.incidentintelligence.incident.domain.Incident;
import com.osiris.incidentintelligence.incident.infrastructure.IsolatedPostgresTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static com.osiris.incidentintelligence.incident.domain.IncidentStatus.ANALYZING;
import static com.osiris.incidentintelligence.incident.domain.IncidentStatus.COMPLETED;
import static com.osiris.incidentintelligence.incident.domain.IncidentStatus.PENDING;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Timeout(20)
class IncidentPersistenceIT extends IsolatedPostgresTest {

	private static final Instant CREATED = Instant.parse("2026-01-01T10:00:00.123456Z");

	@Autowired DatabaseClient database;
	@Autowired IncidentRepositoryPort repository;
	@Autowired IncidentOperations incidents;
	@Autowired AnalysisOperations analysis;

	@Test
	void migratedTheIsolatedDatabase() {
		StepVerifier.create(database.sql("""
				SELECT current_database() AS db FROM flyway_schema_history
				WHERE version = '1' AND success AND script = 'V1__create_incidents.sql'
				""").map(row -> row.get("db", String.class)).one())
				.expectNext(DATABASE).verifyComplete();
	}

	@Test
	void databaseRejectsUnknownStatus() {
		StepVerifier.create(database.sql("""
				INSERT INTO incidents (id, service, description, status, created_at, updated_at)
				VALUES (:id, 'billing', 'Unknown status', 'INVALID', now(), now())
				""").bind("id", UUID.randomUUID()).then())
				.verifyError(DataIntegrityViolationException.class);
	}

	@Test
	void roundTripPreservesIdentityTimestampsAndIndependentInstances() {
		Incident original = Incident.create("billing", "Timeout", CREATED);
		StepVerifier.create(repository.insert(original).then(Mono.zip(
				repository.findById(original.id()), repository.findById(original.id()))))
				.assertNext(pair -> {
					var copy = pair.getT1().incident();
					assertThat(copy).isNotSameAs(original).isNotSameAs(pair.getT2().incident());
					assertThat(copy.id()).isEqualTo(original.id());
					assertThat(copy.service()).isEqualTo(original.service());
					assertThat(copy.description()).isEqualTo(original.description());
					assertThat(copy.createdAt()).isEqualTo(CREATED);
					assertThat(copy.updatedAt()).isEqualTo(CREATED);
					assertThat(pair.getT1().version()).isZero();
					copy.startAnalysis(CREATED);
					assertThat(pair.getT2().incident().status()).isEqualTo(PENDING);
				}).verifyComplete();
	}

	@Test
	void filtersBeforePagingAndOrdersNewestFirst() {
		Instant base = Instant.parse("2099-01-01T00:00:00Z");
		var older = Incident.create("billing", "Older", base);
		var middle = Incident.create("billing", "Middle", base.plusSeconds(1));
		var newer = Incident.create("billing", "Newer", base.plusSeconds(2));
		StepVerifier.create(repository.insert(older).then(repository.insert(middle)).then(repository.insert(newer))
				.then(Mono.defer(() -> {
					middle.startAnalysis(middle.createdAt());
					return repository.updateStatus(middle, 0);
				}))).verifyComplete();
		StepVerifier.create(incidents.list(null, 2, 0).map(Incident::id))
				.expectNext(newer.id(), middle.id()).verifyComplete();
		StepVerifier.create(incidents.list(PENDING, 1, 1).map(Incident::id))
				.expectNext(older.id()).verifyComplete();
	}

	@Test
	void persistsTheCompleteLifecycleIncludingExplicitRetry() {
		StepVerifier.create(incidents.create("payments", "Timeout").flatMap(created -> {
			UUID id = created.id();
			return analysis.startAnalysis(id).then(analysis.failAnalysis(id))
					.then(analysis.retryAnalysis(id)).then(analysis.completeAnalysis(id))
					.flatMap(completed -> repository.findById(id).doOnNext(stored -> {
						assertThat(stored.version()).isEqualTo(4);
						assertThat(stored.incident().createdAt()).isEqualTo(created.createdAt());
						assertThat(stored.incident().updatedAt()).isEqualTo(completed.updatedAt());
						assertThat(stored.incident().status()).isEqualTo(COMPLETED);
					}));
		})).expectNextCount(1).verifyComplete();
	}

	@Test
	void restoredCompletedIncidentRemainsTerminal() {
		var incident = Incident.create("orders", "Terminal", CREATED);
		var id = incident.id();
		StepVerifier.create(repository.insert(incident)
				.then(analysis.startAnalysis(id))
				.then(analysis.completeAnalysis(id))).expectNextCount(1).verifyComplete();
		StepVerifier.create(analysis.retryAnalysis(id)).verifyError(IllegalStateException.class);
		StepVerifier.create(repository.findById(id)).assertNext(stored -> {
			assertThat(stored.version()).isEqualTo(2);
			assertThat(stored.incident().status()).isEqualTo(COMPLETED);
		}).verifyComplete();
	}

	@Test
	void distinguishesMissingRowsFromStaleVersions() {
		var missing = Incident.create("payments", "Missing", CREATED);
		missing.startAnalysis(CREATED);
		StepVerifier.create(repository.findById(missing.id())).verifyComplete();
		StepVerifier.create(incidents.findById(missing.id())).verifyError(IncidentNotFoundException.class);
		StepVerifier.create(repository.updateStatus(missing, 0)).verifyError(IncidentNotFoundException.class);
		var stale = Incident.create("payments", "Stale", CREATED);
		StepVerifier.create(repository.insert(stale)).verifyComplete();
		stale.startAnalysis(CREATED);
		StepVerifier.create(repository.updateStatus(stale, 0)).verifyComplete();
		stale.completeAnalysis(CREATED.plusSeconds(1));
		StepVerifier.create(repository.updateStatus(stale, 0)).verifyError(IncidentConflictException.class);
		StepVerifier.create(repository.findById(stale.id())).assertNext(stored -> {
			assertThat(stored.incident().status()).isEqualTo(ANALYZING);
			assertThat(stored.version()).isOne();
		}).verifyComplete();
	}

	@Test
	void translatesDuplicateIdentityAndStorageErrors() {
		var original = Incident.create("billing", "Duplicate", CREATED);
		StepVerifier.create(repository.insert(original)).verifyComplete();
		StepVerifier.create(repository.insert(original)).verifyError(IncidentConflictException.class);
		var oversized = Incident.create("x".repeat(121), "Invalid length", CREATED);
		StepVerifier.create(repository.insert(oversized)).verifyError(IncidentPersistenceException.class);
	}

	@Test
	void concurrentWritersHaveExactlyOneWinner() {
		var incident = Incident.create("orders", "Conflict", CREATED);
		var id = incident.id();
		StepVerifier.create(repository.insert(incident).then(Mono.zip(repository.findById(id), repository.findById(id)))
				.flatMap(reads -> {
					var first = reads.getT1();
					var second = reads.getT2();
					first.incident().startAnalysis(CREATED.plusSeconds(1));
					second.incident().startAnalysis(CREATED.plusSeconds(2));
					return Mono.zip(repository.updateStatus(first.incident(), first.version()).materialize(),
							repository.updateStatus(second.incident(), second.version()).materialize());
				}).flatMap(results -> {
					var first = results.getT1();
					var second = results.getT2();
					assertThat(first.isOnComplete()).isNotEqualTo(second.isOnComplete());
					assertThat((first.isOnError() ? first : second).getThrowable())
							.isInstanceOf(IncidentConflictException.class);
					Instant winner = CREATED.plusSeconds(first.isOnComplete() ? 1 : 2);
					return repository.findById(id).doOnNext(stored ->
							assertThat(stored.incident().updatedAt()).isEqualTo(winner));
				})).assertNext(stored -> {
			assertThat(stored.version()).isOne();
			assertThat(stored.incident().status()).isEqualTo(ANALYZING);
		}).verifyComplete();
	}
}
