package com.osiris.incidentintelligence.incident.application;

import java.util.UUID;

public final class IncidentNotFoundException extends RuntimeException {

	public IncidentNotFoundException(UUID id) {
		super("Incident not found: " + id);
	}
}
