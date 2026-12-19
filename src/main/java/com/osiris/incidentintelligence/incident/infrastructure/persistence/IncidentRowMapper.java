package com.osiris.incidentintelligence.incident.infrastructure.persistence;

import java.time.Instant;
import java.util.UUID;

import com.osiris.incidentintelligence.incident.application.port.out.IncidentRepositoryPort.VersionedIncident;
import com.osiris.incidentintelligence.incident.domain.Incident;
import com.osiris.incidentintelligence.incident.domain.IncidentStatus;
import io.r2dbc.spi.Readable;

final class IncidentRowMapper {

	private IncidentRowMapper() {}

	static VersionedIncident versioned(Readable row) {
		return new VersionedIncident(incident(row), row.get("version", Long.class));
	}

	static Incident incident(Readable row) {
		return Incident.restore(
				row.get("id", UUID.class),
				row.get("service", String.class),
				row.get("description", String.class),
				IncidentStatus.valueOf(row.get("status", String.class)),
				row.get("created_at", Instant.class),
				row.get("updated_at", Instant.class));
	}
}
