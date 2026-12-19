package com.osiris.incidentintelligence.incident.application;

public final class IncidentPersistenceException extends RuntimeException {

	public IncidentPersistenceException(Throwable cause) {
		super("Incident persistence operation failed", cause);
	}
}
