package com.osiris.incidentintelligence.incident.domain;

import java.time.Instant;
import java.util.UUID;

import static com.osiris.incidentintelligence.incident.domain.IncidentStatus.ANALYZING;
import static com.osiris.incidentintelligence.incident.domain.IncidentStatus.COMPLETED;
import static com.osiris.incidentintelligence.incident.domain.IncidentStatus.FAILED;
import static com.osiris.incidentintelligence.incident.domain.IncidentStatus.PENDING;

public final class Incident {

	private final UUID id;
	private final String service;
	private final String description;
	private final Instant createdAt;
	private IncidentStatus status;
	private Instant updatedAt;

	private Incident(UUID id, String service, String description, IncidentStatus status,
			Instant createdAt, Instant updatedAt) {
		if (id == null || status == null) {
			throw new IllegalArgumentException("id and status are required");
		}
		if (service == null || service.isBlank()) {
			throw new IllegalArgumentException("service is required");
		}
		if (description == null || description.isBlank()) {
			throw new IllegalArgumentException("description is required");
		}
		if (createdAt == null) {
			throw new IllegalArgumentException("createdAt is required");
		}
		if (updatedAt == null || updatedAt.isBefore(createdAt)) {
			throw new IllegalArgumentException("updatedAt is required and cannot precede createdAt");
		}
		this.id = id;
		this.service = service;
		this.description = description;
		this.createdAt = createdAt;
		this.updatedAt = updatedAt;
		this.status = status;
	}

	public static Incident create(String service, String description, Instant createdAt) {
		return new Incident(UUID.randomUUID(), service, description, PENDING, createdAt, createdAt);
	}

	/** Reconstruye una instantánea previamente validada sin ejecutar transiciones. */
	public static Incident restore(UUID id, String service, String description, IncidentStatus status,
			Instant createdAt, Instant updatedAt) {
		return new Incident(id, service, description, status, createdAt, updatedAt);
	}

	public void startAnalysis(Instant at) {
		transition(PENDING, ANALYZING, at);
	}

	public void completeAnalysis(Instant at) {
		transition(ANALYZING, COMPLETED, at);
	}

	public void failAnalysis(Instant at) {
		transition(ANALYZING, FAILED, at);
	}

	/** Solo una solicitud explícita permite volver a analizar un incidente fallido. */
	public void retryAnalysis(Instant at) {
		transition(FAILED, ANALYZING, at);
	}

	private void transition(IncidentStatus required, IncidentStatus next, Instant at) {
		if (status != required) {
			throw new IllegalStateException("Expected " + required + " before " + next + ", found " + status);
		}
		if (at == null || at.isBefore(updatedAt)) {
			throw new IllegalArgumentException("Transition time is required and cannot precede updatedAt");
		}
		status = next;
		updatedAt = at;
	}

	public UUID id() {
		return id;
	}

	public String service() {
		return service;
	}

	public String description() {
		return description;
	}

	public Instant createdAt() {
		return createdAt;
	}

	public Instant updatedAt() {
		return updatedAt;
	}

	public IncidentStatus status() {
		return status;
	}
}
