package com.osiris.incidentintelligence.incident.application.port.out;

import java.util.UUID;

import com.osiris.incidentintelligence.incident.domain.Incident;
import com.osiris.incidentintelligence.incident.domain.IncidentStatus;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface IncidentRepositoryPort {

	record VersionedIncident(Incident incident, long version) {}

	Mono<Void> insert(Incident incident);

	/** Devuelve una instancia independiente por lectura o completa vacío si no existe. */
	Mono<VersionedIncident> findById(UUID id);

	/** Aplica el filtro opcional antes de paginar con orden estable. */
	Flux<Incident> list(IncidentStatus status, int limit, int offset);

	/**
	 * Actualiza estado y fecha e incrementa la versión en una sola operación
	 * condicionada por ID y versión. Si falta el ID emite IncidentNotFoundException.
	 * Una versión obsoleta produce IncidentConflictException.
	 */
	Mono<Void> updateStatus(Incident incident, long expectedVersion);
}
