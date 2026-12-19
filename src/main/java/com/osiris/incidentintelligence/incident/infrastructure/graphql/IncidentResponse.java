package com.osiris.incidentintelligence.incident.infrastructure.graphql;

import com.osiris.incidentintelligence.incident.domain.Incident;

public record IncidentResponse(String id, String service, String description, String status,
		String createdAt, String updatedAt) {

	static IncidentResponse from(Incident incident) {
		return new IncidentResponse(incident.id().toString(), incident.service(), incident.description(),
				incident.status().name(), incident.createdAt().toString(), incident.updatedAt().toString());
	}
}
