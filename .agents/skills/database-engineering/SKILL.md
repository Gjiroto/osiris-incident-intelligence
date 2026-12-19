---
name: database-engineering
description: Diseña y modifica persistencia de OSIRIS mediante PostgreSQL, Spring Data R2DBC y migraciones Flyway. Usar en tablas, índices, repositorios, transacciones y pruebas de base de datos.
---

# Persistencia — OSIRIS
1. Revisa puertos de salida, adaptadores y migraciones según `docs/ARCHITECTURE.md`. Mantén filas y repositorios R2DBC en infraestructura.
2. PostgreSQL es la fuente primaria; Oracle está fuera del MVP inicial.
3. Versiona cambios de esquema con nuevas migraciones Flyway, sin reescribir migraciones aplicadas.
4. Conserva restricciones, claves foráneas e índices relevantes; aplica paginación limitada.
5. Usa transacciones reactivas con R2dbcTransactionManager o TransactionalOperator y evita operaciones destructivas no autorizadas.
6. Configura secretos vía entorno, sin valores reales en archivos o logs.
7. Para pruebas de integración usa una base aislada o Testcontainers cuando esté disponible.
8. Usa repositorios reactivos o DatabaseClient y compón Mono/Flux sin bloquear. Reserva JDBC para Flyway al arrancar. Valida la identidad de la base y la autorización antes de migrar.
9. Comprueba el comportamiento mediante pruebas dirigidas; indica si no hubo base disponible.
