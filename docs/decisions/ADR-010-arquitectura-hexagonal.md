# ADR-010 — Arquitectura hexagonal por funcionalidad

Aceptada el 2026-12-15, antes del Hito 1.

## Contexto

El arranque reactivo funciona. Los primeros casos de uso introducirán reglas de
negocio, un contrato GraphQL y persistencia PostgreSQL. Compartir un modelo
anotado entre los tres haría que cambios de transporte o esquema afectaran al dominio.

## Decisión

Conservar un único módulo Maven y agrupar el código por funcionalidad. Aplicar
inversión de dependencias mediante puertos definidos en aplicación. Mantener el
dominio en Java puro. Admitir Mono y Flux en aplicación y adaptadores. Ubicar
GraphQL y R2DBC en infraestructura. Reservar JDBC para Flyway al arrancar.

Comprobar las [fronteras](../ARCHITECTURE.md) con ArchUnit en pruebas.
Mantener las invariantes en el dominio y crear abstracciones solo para necesidades
concretas. Se descartan por ahora módulos Maven por capa, CQRS y Event Sourcing.

## Consecuencias

- El dominio se prueba sin contexto Spring y los puertos permiten sustituir adaptadores.
- Mapear DTOs, modelos de negocio y filas tiene un coste. Compartir conversiones
  solo cuando tengan la misma semántica.
- Aplicación acepta el acoplamiento a Reactor para expresar cardinalidad, errores
  y composición sin bloquear. Cambiar esa tecnología afectaría a los puertos.
- ArchUnit detecta infracciones al ejecutar pruebas. La revisión de código sigue
  siendo necesaria para evaluar invariantes, nombres y comportamiento en ejecución.
