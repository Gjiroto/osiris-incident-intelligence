package com.osiris.incidentintelligence.incident.application.port.in;

import java.util.UUID;

import com.osiris.incidentintelligence.incident.domain.Incident;
import reactor.core.publisher.Mono;

public interface AnalysisOperations {

	Mono<Incident> startAnalysis(UUID id);

	Mono<Incident> completeAnalysis(UUID id);

	Mono<Incident> failAnalysis(UUID id);

	Mono<Incident> retryAnalysis(UUID id);
}
