# OSIRIS — Codex Agent Instructions

## Objetivo y alcance
- Trabaja sobre OSIRIS — AI Incident Intelligence, de forma incremental.
- Stack objetivo: Java 21, Spring Boot, WebFlux, Reactor, Spring for GraphQL, Spring Data R2DBC, PostgreSQL, RabbitMQ; Maven Wrapper.
- Por ahora SOLO Hitos 0 y 1: bootstrap, GraphQL y persistencia PostgreSQL.
- IA real, Oracle, frontend, subscriptions y RabbitMQ funcional: fuera del primer hito; no integrarlos sin solicitud.
- Fuente de verdad: `docs/OSIRIS_AI_Incident_Intelligence_Proyecto.md`; si hay conflicto, consulta al usuario antes de cambiar decisiones de alcance.

## Gestión de contexto y tokens
- Antes de editar, identifica los archivos necesarios; evita leer todo el repositorio.
- Lee únicamente la sección pertinente de la especificación; no vuelvas a cargarla completa salvo que sea imprescindible.
- Emplea skills solo cuando la tarea coincida con su descripción; no invoques todas por defecto.
- Evita repetir análisis ya resueltos y no pegues archivos enteros en respuestas.
- Para tareas grandes, plan breve y ejecución por pequeños incrementos verificables.
- Mantén `docs/PROGRESS.md` actualizado al cerrar cada hito y registra decisiones nuevas relevantes.

## Estándares
- Sigue `docs/ARCHITECTURE.md` y `docs/CODING_STANDARDS.md`. Organiza por funcionalidad con arquitectura hexagonal, Clean Architecture, SOLID y DDD pragmático.
- Dominio en Java puro. Aplicación define casos de uso y puertos reactivos. GraphQL y R2DBC son adaptadores de infraestructura. Dirige dependencias hacia el núcleo.
- Prefiere composición, inyección por constructor y nombres expresivos. Crea interfaces y paquetes cuando haya una necesidad concreta.
- Compón Mono y Flux sin block() ni subscribe() manual. Reserva JDBC para Flyway al arrancar, previa validación del destino y autorización.
- Usa migraciones Flyway; nunca edites una migración aplicada sin plan explícito.
- Credenciales por variables de entorno; prohibido introducir secretos en archivos, código, logs o ejemplos.
- No agregues librerías, servicios o infraestructura adicionales sin explicar su necesidad.
- No ejecutar acciones destructivas en bases de datos sin autorización explícita.

## Pruebas y comunicación
- Consulta `docs/TESTING_STRATEGY.md`. Ejecuta `ArchitectureTests` al cambiar fronteras. Prueba persistencia únicamente en PostgreSQL aislado.
- Prueba primero el módulo/comportamiento cambiado; ejecuta suite completa al cerrar hito o cuando sea pertinente.
- Nunca afirmes que una prueba pasó sin haberla ejecutado.
- Responde en español, conciso; indica archivos cambiados, comandos/pruebas y pendientes.
- Si falta conectividad local, explica cómo verificarla; no inventes resultados.
