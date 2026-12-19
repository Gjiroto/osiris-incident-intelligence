---
name: osiris-context
description: Recupera el contexto mínimo de OSIRIS, identifica el hito activo, aclara alcance y localiza decisiones arquitectónicas sin cargar documentación completa. Usar al planificar cambios o ante dudas de alcance.
---

# Contexto eficiente — OSIRIS
1. Lee `docs/PROGRESS.md` para determinar el hito activo.
2. Ubica encabezados/secciones relevantes de `docs/OSIRIS_AI_Incident_Intelligence_Proyecto.md`; lee solo esos fragmentos.
3. Para decisiones arquitectónicas consulta `docs/ARCHITECTURE.md` y el ADR aplicable. Documenta cambios y confirma cualquier ampliación de alcance.
4. No cargues otras skills ni documentación salvo que la tarea requiera esa especialidad.
5. Evita resúmenes extensos: expresa objetivo, archivos relevantes, restricciones y criterios de aceptación.

## Restricciones actuales
- Hito 0–1: GraphQL y PostgreSQL. IA, Oracle y frontend diferidos.
- RabbitMQ se incorpora en Hito 2.
- No leer secretos ni conectarse a producción.
