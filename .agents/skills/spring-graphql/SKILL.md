---
name: spring-graphql
description: Implementa o revisa schemas, queries, mutations, resolvers y pruebas Spring for GraphQL en OSIRIS. Usar en cambios de API GraphQL y contratos.
---

# Spring for GraphQL — OSIRIS
1. Revisa el esquema activo y `infrastructure.graphql`. Invoca puertos de entrada según `docs/ARCHITECTURE.md`.
2. Respeta el contrato en sección 6 del documento principal.
3. Prefiere schema-first; usa DTOs y servicios de aplicación, mantén los modelos de persistencia fuera de la API.
4. En WebFlux devuelve Mono o Flux según el contrato. Spring gestiona la suscripción. Evita block(), subscribe() manual y E/S bloqueante.
5. Valida inputs y estados; maneja incidentes inexistentes mediante errores claros.
6. Limita paginación y evita consultas N+1 cuando proceda.
7. Añade pruebas GraphQL focalizadas y ejecuta únicamente las pertinentes antes del cierre.
8. No implementes subscriptions hasta que se apruebe una iteración posterior.
