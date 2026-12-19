package com.osiris.incidentintelligence.incident.application.port.in;

import java.util.UUID;

import com.osiris.incidentintelligence.incident.domain.Incident;
import com.osiris.incidentintelligence.incident.domain.IncidentStatus;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface IncidentOperations {

	int MAX_PAGE_SIZE = 100;

	Mono<Incident> create(String service, String description);

	/** La ausencia se comunica mediante IncidentNotFoundException. */
	Mono<Incident> findById(UUID id);

	/** Un estado nulo incluye todos los estados. Se admite una página vacía. */
	Flux<Incident> list(IncidentStatus status, int limit, int offset);
}
