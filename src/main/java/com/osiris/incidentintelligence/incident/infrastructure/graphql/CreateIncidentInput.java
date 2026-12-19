package com.osiris.incidentintelligence.incident.infrastructure.graphql;

import jakarta.validation.constraints.NotBlank;

public record CreateIncidentInput(@NotBlank String service, @NotBlank String description) {

	void validateServiceLength() {
		if (service.codePointCount(0, service.length()) > 120) {
			throw new IllegalArgumentException("Service exceeds 120 characters");
		}
	}
}
