package com.osiris.incidentintelligence.incident.infrastructure.graphql;

import java.util.Map;

import com.osiris.incidentintelligence.incident.application.IncidentConflictException;
import com.osiris.incidentintelligence.incident.application.IncidentNotFoundException;
import com.osiris.incidentintelligence.incident.application.IncidentPersistenceException;
import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.graphql.server.WebGraphQlInterceptor;
import org.springframework.graphql.server.WebGraphQlRequest;
import org.springframework.graphql.server.WebGraphQlResponse;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindException;
import reactor.core.publisher.Mono;

@Component
final class IncidentGraphQlErrors extends DataFetcherExceptionResolverAdapter implements WebGraphQlInterceptor {

	private static final Logger LOG = LoggerFactory.getLogger(IncidentGraphQlErrors.class);

	@Override
	protected GraphQLError resolveToSingleError(Throwable failure, DataFetchingEnvironment env) {
		ErrorCode code = switch (failure) {
			case IncidentNotFoundException e -> ErrorCode.INCIDENT_NOT_FOUND;
			case IncidentConflictException e -> ErrorCode.INCIDENT_CONFLICT;
			case IncidentPersistenceException e -> ErrorCode.PERSISTENCE_ERROR;
			case IllegalStateException e -> ErrorCode.INVALID_TRANSITION;
			case IllegalArgumentException e -> ErrorCode.INVALID_INPUT;
			case ConstraintViolationException e -> ErrorCode.INVALID_INPUT;
			case BindException e -> ErrorCode.INVALID_INPUT;
			default -> ErrorCode.INTERNAL_ERROR;
		};
		var traceId = env.getExecutionId().toString();
		LOG.warn("GraphQL traceId={} field={} code={} type={}", traceId, env.getFieldDefinition().getName(),
				code, failure.getClass().getSimpleName());
		return GraphqlErrorBuilder.newError(env).errorType(code.type).message(code.message)
				.extensions(Map.of("code", code.name(), "traceId", traceId)).build();
	}

	// La validación del documento y las variables ocurre antes de los resolvers.
	@Override
	public Mono<WebGraphQlResponse> intercept(WebGraphQlRequest request, Chain chain) {
		return chain.next(request).map(response -> {
			var result = response.getExecutionResult();
			if (result.isDataPresent() || result.getErrors().isEmpty()) {
				return response;
			}
			var traceId = response.getExecutionInput().getExecutionId().toString();
			LOG.debug("GraphQL traceId={} code=INVALID_INPUT", traceId);
			var errors = result.getErrors().stream().map(error -> GraphqlErrorBuilder.newError()
					.locations(error.getLocations()).errorType(ErrorType.BAD_REQUEST)
					.message(ErrorCode.INVALID_INPUT.message)
					.extensions(Map.of("code", ErrorCode.INVALID_INPUT.name(), "traceId", traceId)).build()).toList();
			return response.transform(builder -> builder.errors(errors));
		});
	}

	private enum ErrorCode {
		INVALID_INPUT(ErrorType.BAD_REQUEST, "La entrada no es válida."),
		INCIDENT_NOT_FOUND(ErrorType.NOT_FOUND, "El incidente no existe."),
		INVALID_TRANSITION(ErrorType.BAD_REQUEST, "El estado actual no permite esa operación."),
		INCIDENT_CONFLICT(ErrorType.BAD_REQUEST, "El incidente cambió. Consulta su estado actual."),
		PERSISTENCE_ERROR(ErrorType.INTERNAL_ERROR, "No se pudo acceder a los incidentes."),
		INTERNAL_ERROR(ErrorType.INTERNAL_ERROR, "No se pudo completar la operación.");

		private final ErrorType type;
		private final String message;

		ErrorCode(ErrorType type, String message) {
			this.type = type;
			this.message = message;
		}
	}
}
