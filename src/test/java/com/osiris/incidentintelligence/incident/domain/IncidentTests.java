package com.osiris.incidentintelligence.incident.domain;

import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static com.osiris.incidentintelligence.incident.domain.IncidentStatus.ANALYZING;
import static com.osiris.incidentintelligence.incident.domain.IncidentStatus.COMPLETED;
import static com.osiris.incidentintelligence.incident.domain.IncidentStatus.FAILED;
import static com.osiris.incidentintelligence.incident.domain.IncidentStatus.PENDING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.junit.jupiter.params.provider.EnumSource.Mode.EXCLUDE;

class IncidentTests {

	private static final Instant CREATED = Instant.parse("2026-12-15T10:00:00Z");
	private static final Instant STARTED = CREATED.plusSeconds(1);
	private static final Instant FINISHED = STARTED.plusSeconds(1);

	@Test
	void restorationRejectsIncompleteOrInconsistentState() {
		UUID id = UUID.randomUUID();
		assertThatIllegalArgumentException().isThrownBy(() ->
				Incident.restore(null, "payments", "Timeout", PENDING, CREATED, CREATED));
		assertThatIllegalArgumentException().isThrownBy(() ->
				Incident.restore(id, "payments", "Timeout", null, CREATED, CREATED));
		assertThatIllegalArgumentException().isThrownBy(() ->
				Incident.restore(id, "payments", "Timeout", FAILED, STARTED, CREATED));
		assertThatIllegalArgumentException().isThrownBy(() ->
				Incident.restore(id, " ", "Timeout", ANALYZING, CREATED, STARTED));
	}

	@Test
	void creationAssignsUniqueIdentityAndInitialTimestamps() {
		Incident incident = pending();

		assertThat(incident.id()).isInstanceOf(UUID.class).isNotEqualTo(pending().id());
		assertThat(incident.service()).isEqualTo("payments");
		assertThat(incident.description()).isEqualTo("Gateway timeout");
		assertThat(incident.status()).isEqualTo(PENDING);
		assertThat(incident.createdAt()).isEqualTo(CREATED);
		assertThat(incident.updatedAt()).isEqualTo(CREATED);
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = {" ", "\t\n"})
	void rejectsMissingService(String service) {
		assertThatIllegalArgumentException()
				.isThrownBy(() -> Incident.create(service, "Gateway timeout", CREATED))
				.withMessageContaining("service");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = {" ", "\t\n"})
	void rejectsMissingDescription(String description) {
		assertThatIllegalArgumentException()
				.isThrownBy(() -> Incident.create("payments", description, CREATED))
				.withMessageContaining("description");
	}

	@Test
	void requiresCreationTime() {
		assertThatIllegalArgumentException().isThrownBy(() -> Incident.create("payments", "Timeout", null));
	}

	@Test
	void analysisCanFinishSuccessfully() {
		Incident incident = pending();
		UUID id = incident.id();

		incident.startAnalysis(STARTED);
		assertThat(incident.status()).isEqualTo(ANALYZING);
		assertThat(incident.updatedAt()).isEqualTo(STARTED);

		incident.completeAnalysis(FINISHED);
		assertThat(incident.status()).isEqualTo(COMPLETED);
		assertThat(incident.updatedAt()).isEqualTo(FINISHED);
		assertThat(incident.createdAt()).isEqualTo(CREATED);
		assertThat(incident.id()).isEqualTo(id);
	}

	@Test
	void failedAnalysisCanBeRetriedExplicitlyAfterEachFailure() {
		Incident incident = pending();
		incident.startAnalysis(STARTED);
		incident.failAnalysis(FINISHED);
		assertThat(incident.status()).isEqualTo(FAILED);
		assertThat(incident.updatedAt()).isEqualTo(FINISHED);

		incident.retryAnalysis(FINISHED.plusSeconds(1));
		assertThat(incident.status()).isEqualTo(ANALYZING);
		assertThat(incident.updatedAt()).isEqualTo(FINISHED.plusSeconds(1));
		incident.failAnalysis(FINISHED.plusSeconds(2));
		incident.retryAnalysis(FINISHED.plusSeconds(3));
		incident.completeAnalysis(FINISHED.plusSeconds(4));
		assertThat(incident.status()).isEqualTo(COMPLETED);
		assertThat(incident.createdAt()).isEqualTo(CREATED);
	}

	@Test
	void allowsMultipleEventsAtTheSameClockResolution() {
		Incident incident = pending();
		incident.startAnalysis(CREATED);
		incident.completeAnalysis(CREATED);
		assertThat(incident.updatedAt()).isEqualTo(CREATED);
	}

	@Test
	void rejectsMissingOrRegressiveTimeWithoutChangingState() {
		Incident incident = inState(ANALYZING);
		assertThatIllegalArgumentException().isThrownBy(() -> incident.completeAnalysis(null));
		assertThatIllegalArgumentException().isThrownBy(() -> incident.failAnalysis(STARTED.minusNanos(1)));
		assertThat(incident.status()).isEqualTo(ANALYZING);
		assertThat(incident.updatedAt()).isEqualTo(STARTED);
	}

	@ParameterizedTest
	@EnumSource(mode = EXCLUDE, names = "PENDING")
	void onlyPendingCanStart(IncidentStatus status) {
		assertRejected(status, incident -> incident.startAnalysis(FINISHED.plusSeconds(1)));
	}

	@ParameterizedTest
	@EnumSource(mode = EXCLUDE, names = "FAILED")
	void onlyFailedCanRetry(IncidentStatus status) {
		assertRejected(status, incident -> incident.retryAnalysis(FINISHED.plusSeconds(1)));
	}

	@ParameterizedTest
	@EnumSource(mode = EXCLUDE, names = "ANALYZING")
	void onlyAnalyzingCanComplete(IncidentStatus status) {
		assertRejected(status, incident -> incident.completeAnalysis(FINISHED.plusSeconds(1)));
	}

	@ParameterizedTest
	@EnumSource(mode = EXCLUDE, names = "ANALYZING")
	void onlyAnalyzingCanFail(IncidentStatus status) {
		assertRejected(status, incident -> incident.failAnalysis(FINISHED.plusSeconds(1)));
	}

	private static void assertRejected(IncidentStatus status, Consumer<Incident> operation) {
		Incident incident = inState(status);
		Instant previousUpdate = incident.updatedAt();
		assertThatIllegalStateException().isThrownBy(() -> operation.accept(incident));
		assertThat(incident.status()).isEqualTo(status);
		assertThat(incident.updatedAt()).isEqualTo(previousUpdate);
	}

	private static Incident inState(IncidentStatus status) {
		Incident incident = pending();
		if (status == PENDING) {
			return incident;
		}
		incident.startAnalysis(STARTED);
		if (status == FAILED) {
			incident.failAnalysis(FINISHED);
		} else if (status == COMPLETED) {
			incident.completeAnalysis(FINISHED);
		}
		return incident;
	}

	private static Incident pending() {
		return Incident.create("payments", "Gateway timeout", CREATED);
	}
}
