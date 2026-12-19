package com.osiris.incidentintelligence.incident.infrastructure.config;

import java.time.Clock;
import java.time.Duration;

import com.osiris.incidentintelligence.incident.application.IncidentService;
import com.osiris.incidentintelligence.incident.application.port.out.IncidentRepositoryPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class IncidentConfiguration {

	@Bean
	Clock incidentClock() {
		// TIMESTAMPTZ conserva microsegundos.
		return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
	}

	@Bean
	IncidentService incidentService(IncidentRepositoryPort repository, Clock incidentClock) {
		return new IncidentService(repository, incidentClock);
	}
}
