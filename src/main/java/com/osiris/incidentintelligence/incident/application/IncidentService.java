package com.osiris.incidentintelligence.incident.application;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.function.BiConsumer;

import com.osiris.incidentintelligence.incident.application.port.in.AnalysisOperations;
import com.osiris.incidentintelligence.incident.application.port.in.IncidentOperations;
import com.osiris.incidentintelligence.incident.application.port.out.IncidentRepositoryPort;
import com.osiris.incidentintelligence.incident.application.port.out.IncidentRepositoryPort.VersionedIncident;
import com.osiris.incidentintelligence.incident.domain.Incident;
import com.osiris.incidentintelligence.incident.domain.IncidentStatus;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public final class IncidentService implements IncidentOperations, AnalysisOperations {

	private final IncidentRepositoryPort repository;
	private final Clock clock;

	public IncidentService(IncidentRepositoryPort repository, Clock clock) {
		this.repository = repository;
		this.clock = clock;
	}

	@Override
	public Mono<Incident> create(String service, String description) {
		return Mono.defer(() -> {
			Incident incident = Incident.create(service, description, clock.instant());
			return repository.insert(incident).thenReturn(incident);
		});
	}

	@Override
	public Mono<Incident> findById(UUID id) {
		return load(id).map(VersionedIncident::incident);
	}

	@Override
	public Flux<Incident> list(IncidentStatus status, int limit, int offset) {
		return Flux.defer(() -> {
			if (limit < 1 || limit > MAX_PAGE_SIZE || offset < 0) {
				return Flux.error(new IllegalArgumentException(
						"Expected limit between 1 and " + MAX_PAGE_SIZE + " and a non-negative offset"));
			}
			return repository.list(status, limit, offset);
		});
	}

	@Override
	public Mono<Incident> startAnalysis(UUID id) {
		return transition(id, Incident::startAnalysis);
	}

	@Override
	public Mono<Incident> completeAnalysis(UUID id) {
		return transition(id, Incident::completeAnalysis);
	}

	@Override
	public Mono<Incident> failAnalysis(UUID id) {
		return transition(id, Incident::failAnalysis);
	}

	@Override
	public Mono<Incident> retryAnalysis(UUID id) {
		return transition(id, Incident::retryAnalysis);
	}

	private Mono<VersionedIncident> load(UUID id) {
		if (id == null) {
			return Mono.error(new IllegalArgumentException("Incident id is required"));
		}
		return Mono.defer(() -> repository.findById(id))
				.switchIfEmpty(Mono.error(() -> new IncidentNotFoundException(id)));
	}

	private Mono<Incident> transition(UUID id, BiConsumer<Incident, Instant> operation) {
		return load(id).flatMap(stored -> {
			Incident incident = stored.incident();
			operation.accept(incident, clock.instant());
			return repository.updateStatus(incident, stored.version()).thenReturn(incident);
		});
	}
}
