package com.osiris.incidentintelligence.incident.infrastructure.graphql;

import java.time.Instant;

import com.osiris.incidentintelligence.incident.application.port.in.AnalysisOperations;
import com.osiris.incidentintelligence.incident.application.port.in.IncidentOperations;
import com.osiris.incidentintelligence.incident.domain.Incident;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class IncidentGraphQlControllerTests {

	private final IncidentOperations incidents = mock(IncidentOperations.class);
	private final AnalysisOperations analysis = mock(AnalysisOperations.class);
	private final IncidentGraphQlController controller = new IncidentGraphQlController(incidents, analysis);

	@Test
	void mapsDomainToTransportWithoutLosingTimePrecision() {
		Instant created = Instant.parse("2026-01-01T10:00:00.123456Z");
		Incident incident = Incident.create("payments", "Timeout", created);
		incident.startAnalysis(created.plusSeconds(1));
		String id = incident.id().toString();
		when(incidents.findById(incident.id())).thenReturn(Mono.just(incident));

		StepVerifier.create(controller.incident(id))
				.expectNext(new IncidentResponse(id, "payments", "Timeout", "ANALYZING",
						"2026-01-01T10:00:00.123456Z", "2026-01-01T10:00:01.123456Z"))
				.verifyComplete();
	}

	@Test
	void rejectsAbbreviatedUuidBeforeInvokingPorts() {
		assertThatIllegalArgumentException().isThrownBy(() -> controller.failIncidentAnalysis("1-2-3-4-5"));
		verifyNoInteractions(analysis, incidents);
	}
}
