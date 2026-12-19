# Prompt inicial para Codex

Actúa como Lead Engineer Java para OSIRIS — AI Incident Intelligence.

Consulta `AGENTS.md`, `docs/PROGRESS.md` y **solo las secciones relevantes** de `docs/OSIRIS_AI_Incident_Intelligence_Proyecto.md`. Utiliza las skills del proyecto cuando correspondan.

**Implementa exclusivamente el Hito 0**:
1. Comprueba las herramientas instaladas sin modificar el equipo ni revelar credenciales.
2. Crea un proyecto Maven Wrapper, Java 21 y Spring Boot compatible con WebFlux, Reactor, Spring for GraphQL, Spring Data R2DBC, PostgreSQL, Flyway por JDBC al arrancar, Validation y Actuator.
3. Prepara configuración local mediante variables de entorno, GraphiQL y health checks.
4. Agrega una prueba mínima de arranque y README con comandos reproducibles.
5. Ejecuta las pruebas disponibles y registra evidencia y estado en `docs/PROGRESS.md`.

**No implementes todavía** Hito 1, RabbitMQ funcional, Oracle, IA, React ni servicios adicionales.

Al cerrar: enumera archivos creados, pruebas realmente ejecutadas y cualquier bloqueo. Si no puedes iniciar PostgreSQL, documenta el procedimiento para hacerlo sin inventar resultados.
