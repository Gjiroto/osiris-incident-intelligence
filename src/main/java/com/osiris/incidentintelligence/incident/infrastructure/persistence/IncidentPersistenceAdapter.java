package com.osiris.incidentintelligence.incident.infrastructure.persistence;

import java.util.UUID;

import com.osiris.incidentintelligence.incident.application.IncidentConflictException;
import com.osiris.incidentintelligence.incident.application.IncidentNotFoundException;
import com.osiris.incidentintelligence.incident.application.IncidentPersistenceException;
import com.osiris.incidentintelligence.incident.application.port.out.IncidentRepositoryPort;
import com.osiris.incidentintelligence.incident.domain.Incident;
import com.osiris.incidentintelligence.incident.domain.IncidentStatus;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
final class IncidentPersistenceAdapter implements IncidentRepositoryPort {

	private static final String SELECT = "SELECT id, service, description, status, created_at, updated_at";
	private static final String UPDATE_STATUS = """
			WITH updated AS (
			    UPDATE incidents
			       SET status = :status, updated_at = :updatedAt, version = version + 1
			     WHERE id = :id AND version = :expectedVersion
			 RETURNING id
			)
			SELECT (SELECT count(*) FROM updated) AS affected,
			       EXISTS (SELECT 1 FROM incidents WHERE id = :id) AS present
			""";

	private final DatabaseClient database;

	IncidentPersistenceAdapter(DatabaseClient database) {
		this.database = database;
	}

	@Override
	public Mono<Void> insert(Incident incident) {
		return database.sql("""
				INSERT INTO incidents (id, service, description, status, created_at, updated_at)
				VALUES (:id, :service, :description, :status, :createdAt, :updatedAt)
				""")
				.bind("id", incident.id())
				.bind("service", incident.service())
				.bind("description", incident.description())
				.bind("status", incident.status().name())
				.bind("createdAt", incident.createdAt())
				.bind("updatedAt", incident.updatedAt())
				.then()
				.onErrorMap(DuplicateKeyException.class, failure -> new IncidentConflictException(incident.id()))
				.onErrorMap(DataAccessException.class, IncidentPersistenceException::new);
	}

	@Override
	public Mono<VersionedIncident> findById(UUID id) {
		return database.sql(SELECT + ", version FROM incidents WHERE id = :id")
				.bind("id", id)
				.map(IncidentRowMapper::versioned).one()
				.onErrorMap(DataAccessException.class, IncidentPersistenceException::new);
	}

	@Override
	public Flux<Incident> list(IncidentStatus status, int limit, int offset) {
		String filter = status == null ? "" : " WHERE status = :status";
		var query = database.sql(SELECT + " FROM incidents" + filter
				+ " ORDER BY created_at DESC, id DESC LIMIT :limit OFFSET :offset");
		if (status != null) {
			query = query.bind("status", status.name());
		}
		return query.bind("limit", limit).bind("offset", offset)
				.map(IncidentRowMapper::incident).all()
				.onErrorMap(DataAccessException.class, IncidentPersistenceException::new);
	}

	@Override
	public Mono<Void> updateStatus(Incident incident, long expectedVersion) {
		return database.sql(UPDATE_STATUS)
				.bind("id", incident.id())
				.bind("expectedVersion", expectedVersion)
				.bind("status", incident.status().name())
				.bind("updatedAt", incident.updatedAt())
				.map(row -> {
					if (row.get("affected", Long.class) == 0) {
						if (Boolean.TRUE.equals(row.get("present", Boolean.class))) {
							throw new IncidentConflictException(incident.id());
						}
						throw new IncidentNotFoundException(incident.id());
					}
					return incident.id();
				}).one().then()
				.onErrorMap(DataAccessException.class, IncidentPersistenceException::new);
	}
}
