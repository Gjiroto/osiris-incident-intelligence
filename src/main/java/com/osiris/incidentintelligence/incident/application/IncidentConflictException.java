package com.osiris.incidentintelligence.incident.application;

import java.util.UUID;

public final class IncidentConflictException extends RuntimeException {

	public IncidentConflictException(UUID id) {
		super("Incident changed since it was read: " + id);
	}
}
