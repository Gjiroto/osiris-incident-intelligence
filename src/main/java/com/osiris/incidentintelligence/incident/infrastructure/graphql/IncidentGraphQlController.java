package com.osiris.incidentintelligence.incident.infrastructure.graphql;

import java.util.UUID;

import com.osiris.incidentintelligence.incident.application.port.in.AnalysisOperations;
import com.osiris.incidentintelligence.incident.application.port.in.IncidentOperations;
import com.osiris.incidentintelligence.incident.domain.IncidentStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Controller
public final class IncidentGraphQlController {

	private final IncidentOperations incidents;
	private final AnalysisOperations analysis;

	public IncidentGraphQlController(IncidentOperations incidents, AnalysisOperations analysis) {
		this.incidents = incidents;
		this.analysis = analysis;
	}

	@QueryMapping
	public Mono<IncidentResponse> incident(@Argument String id) {
		return incidents.findById(parseId(id)).map(IncidentResponse::from);
	}

	@QueryMapping
	public Flux<IncidentResponse> incidents(@Argument IncidentStatus status,
			@Argument @Min(1) @Max(IncidentOperations.MAX_PAGE_SIZE) Integer limit,
			@Argument @Min(0) Integer offset) {
		return incidents.list(status, limit == null ? 20 : limit, offset == null ? 0 : offset)
				.map(IncidentResponse::from);
	}

	@MutationMapping
	public Mono<IncidentResponse> createIncident(@Argument @Valid CreateIncidentInput input) {
		input.validateServiceLength();
		return incidents.create(input.service(), input.description()).map(IncidentResponse::from);
	}

	@MutationMapping
	public Mono<IncidentResponse> startIncidentAnalysis(@Argument String id) {
		return analysis.startAnalysis(parseId(id)).map(IncidentResponse::from);
	}

	@MutationMapping
	public Mono<IncidentResponse> completeIncidentAnalysis(@Argument String id) {
		return analysis.completeAnalysis(parseId(id)).map(IncidentResponse::from);
	}

	@MutationMapping
	public Mono<IncidentResponse> failIncidentAnalysis(@Argument String id) {
		return analysis.failAnalysis(parseId(id)).map(IncidentResponse::from);
	}

	@MutationMapping
	public Mono<IncidentResponse> retryIncidentAnalysis(@Argument String id) {
		return analysis.retryAnalysis(parseId(id)).map(IncidentResponse::from);
	}

	private static UUID parseId(String id) {
		UUID parsed = UUID.fromString(id);
		if (!parsed.toString().equalsIgnoreCase(id)) {
			throw new IllegalArgumentException("Expected a canonical UUID");
		}
		return parsed;
	}
}
