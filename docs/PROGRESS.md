# Estado de implementación — OSIRIS

> Actualizar solo con acciones comprobadas. No marcar tareas como realizadas sin evidencia.

## Hito 0 inicial completado el 2026-12-15
- [x] Verificar Corretto 21.0.12.1, Maven Wrapper 3.3.4 con Maven 3.10.2 y Git 2.55.0.
- [x] Verificar PostgreSQL 17.12 local en instancias temporales con base y rol dedicados.
- [x] Crear el proyecto Maven con Spring Boot 4.2.0 y Spring for GraphQL 2.1.0.
- [x] Configurar perfiles local/test y variables de entorno.
- [x] Configurar y comprobar Flyway, GraphiQL y Actuator.
- [x] Ejecutar la prueba de contexto y verificar el JAR.

## Hito 1 completado en entorno aislado y validado en desarrollo local
- [x] Hito 1A. Dominio de incidentes y pruebas de comportamiento.
- [x] Hito 1B. Puertos, casos de uso reactivos y regla de aplicación de ArchUnit.
- [x] Hito 1C. Adaptador R2DBC, inyección de dependencias y regla de ArchUnit para persistencia.
- [x] Migración inicial de `incidents` verificada en PostgreSQL aislado.
- [x] Hito 1D. Adaptador GraphQL con dos consultas, cinco mutaciones y reglas ArchUnit.
- [x] DTOs independientes, validaciones, manejo de errores y paginación acotada.
- [x] Pruebas focalizadas y de integración HTTP con PostgreSQL aislado.

## Hito 2 — RabbitMQ (NO iniciar todavía)
- [ ] Analizador simulado y publicación/consumo.
- [ ] Estados, persistencia del diagnóstico e idempotencia.

## Hito 3 — Robustez (NO iniciar todavía)
- [ ] Reintentos, DLQ, observabilidad y pruebas de integración.

## Decisiones confirmadas
- IA real diferida; Oracle diferido; frontend diferido.
- Arquitectura MVP: monolito modular (según documento principal).

- ADR-009 aprobada. WebFlux, Reactor y R2DBC para solicitudes. JDBC reservado a Flyway al iniciar.

## Evidencia histórica del arranque inicial, anterior a ADR-009
- El 2026-12-15 se ejecutaron `java -version`, `javac -version`, `git --version`, `git init -b main` y `.\mvnw.cmd -v`. Se usaron Java y Git desde sus instalaciones locales sin modificar el PATH del sistema.
- `.\mvnw.cmd compile`, `.\mvnw.cmd test`, `.\mvnw.cmd package -DskipTests` y `.\mvnw.cmd clean verify` finalizaron correctamente. Tanto test como verify ejecutaron 1 prueba de contexto, sin fallos, errores ni omisiones. El perfil test excluye el DataSource.
- La primera compilación recibió avisos HTTP 401 al consultar metadatos de repositorios transitivos de Flyway. Se configuró Maven para ignorar repositorios transitivos. La verificación final usó Maven Central sin esos avisos.
- Con Docker detenido, se usaron binarios temporales de PostgreSQL de Zonky, externos al proyecto. Se ejecutó `java -jar target/incident-intelligence-0.0.1-SNAPSHOT.jar` en perfil local con Flyway activado y desactivado, en bases nuevas independientes. En ambos casos, GET /actuator/health devolvió UP, GET /graphiql respondió 200 y POST /graphql con `{ __typename }` devolvió Query. Se detuvieron los procesos.
- Flyway validó 0 migraciones y creó su historial únicamente en la instancia de prueba habilitada. Por defecto permanece desactivado para evitar escrituras. Hibernate usa validate. El esquema local contiene una raíz temporal con el campo sin resolver `_bootstrap` para habilitar GraphiQL.
## Último avance comprobado el 2026-12-15 — Hito 0 reactivo

- Spring Boot 4.2.0 y Spring for GraphQL 2.1.0. WebFlux 7.1.0, Reactor Core 3.9.0, Spring Data R2DBC 4.2.0 y r2dbc-postgresql 1.1.3.RELEASE. Se retiraron MVC y JPA. El árbol de Maven no incluye Hibernate ORM ni HikariCP. Hibernate Validator permanece para Jakarta Validation.
- DB_HOST, DB_PORT y DB_NAME reemplazan DB_URL. Se conservan DB_USERNAME y DB_PASSWORD. Inicialización SQL desactivada. Flyway usa su propia URL JDBC con activación explícita.
- `.\mvnw.cmd compile` y `.\mvnw.cmd clean verify dependency:tree` correctos. Se corrigieron dos fallos iniciales de prueba, el usuario vacío del driver y la redirección 307 de GraphiQL. Resultado final de cuatro pruebas, cero fallos, errores u omisiones. Cobertura de WebFlux, GraphiQL por perfil, introspección y configuración de R2DBC sin conexión externa.
- JAR en perfil local con PostgreSQL 17.12 temporal y aislado. Flyway validó cero migraciones y creó su historial solo allí. GET /actuator/health y su componente r2dbc devolvieron UP. GET /graphiql terminó en 200 y POST /graphql devolvió Query para `{ __typename }`. Se detuvieron los procesos de prueba.
- Docker `osiris-postgres` publicado en 127.0.0.1:5433. Una consulta de solo lectura por socket confirmó `osiris_db` y PostgreSQL 17.12. La configuración inicial del contenedor produjo 28P01. Al cargar las variables de `.env` en el proceso local, el JAR arrancó en Reactor Netty y Actuator confirmó UP tanto global como en r2dbc. GraphiQL respondió 200 tras la redirección y POST /graphql devolvió Query. Flyway permaneció desactivado en Docker. No se alteró la base ni se versionó `.env`.
- Hito 0 reactivo verificado. La base está preparada para desarrollar el Hito 1. Antes de migrar la base permanente se requiere validar el destino y contar con autorización.


## Configuración local centralizada · 2026-12-15

- Spring Boot importa `.env` de forma opcional desde el directorio de ejecución con formato Properties. El perfil local y las cinco claves de PostgreSQL se definen en un solo archivo. Git ignora `.env*` salvo `.env.example`.
- `.\mvnw.cmd clean verify` finalizó con 4 pruebas correctas. Se arrancó el JAR desde la raíz sin variables DB_* ni SPRING_* en el proceso. Actuator confirmó UP global y R2DBC por TCP contra `osiris_db` en el puerto 5433. GraphiQL devolvió 200 y la introspección devolvió Query.
- Flyway estuvo desactivado. El contenedor permaneció en ejecución sin cambios. Se comprobó la exclusión de archivos privados con `git check-ignore`.

## Preparación arquitectónica del Hito 1 · 2026-12-15

- Se aprobó la [ADR-010](decisions/ADR-010-arquitectura-hexagonal.md). Se documentaron [arquitectura](ARCHITECTURE.md), [estándares](CODING_STANDARDS.md) y [pruebas](TESTING_STRATEGY.md). El descriptor GraphQL pasó a `incident.infrastructure.graphql`. No se crearon casos de uso ni puertos vacíos.
- ArchUnit 1.5.1 tiene alcance de prueba. `.\mvnw.cmd "-Dtest=ArchitectureTests" test` ejecutó 7 pruebas correctas. Las capas contienen solo descriptores y la selección de adaptadores aún está vacía.
- Comprobación negativa temporal con `javac` en `target/` y `.\mvnw.cmd "-Dtest=ArchitectureTests" surefire:test`. Las 7 reglas detectaron las infracciones introducidas deliberadamente, incluidas la anotación Spring en dominio y la dependencia circular.
- `.\mvnw.cmd clean verify` eliminó los ejemplos, compiló y empaquetó el proyecto. Resultado final de 11 pruebas correctas (7 de arquitectura, 2 de contexto y 2 de GraphQL), sin fallos, errores ni omisiones. Se comprobó que el JAR no contiene ArchUnit ni los ejemplos.
- No se ejecutaron pruebas externas ni migraciones. La integración con PostgreSQL aislado y las pruebas de comportamiento corresponden al Hito 1. Se puede iniciar ese hito cuando se solicite.

## Hito 1A completado · 2026-12-15

Se implementaron `Incident` e `IncidentStatus` en Java puro. La creación genera un UUID y exige `service` y `description` con contenido y un `Instant` de creación. El estado inicial es `PENDING`. Ambas fechas comienzan iguales. Cada operación recibe su instante y permite igualdad con la última actualización, pero nunca retroceso. La identidad y la fecha de creación permanecen fijas.

| Operación | Desde | Hasta |
|---|---|---|
| `startAnalysis` | PENDING | ANALYZING |
| `completeAnalysis` | ANALYZING | COMPLETED |
| `failAnalysis` | ANALYZING | FAILED |
| `retryAnalysis` | FAILED | ANALYZING |

Solo se reintenta por solicitud explícita después de un fallo. El dominio no programa reintentos ni impone un máximo. `COMPLETED` es terminal. Una operación rechazada conserva estado y fechas. El flujo futuro con `QUEUED` de la sección 4 de la especificación queda fuera de 1A y deberá revisarse al abordar la cola.

### Evidencia

- TDD con `.\mvnw.cmd "-Dtest=IncidentTests" test`. La primera ejecución falló en compilación por ausencia de los tipos de dominio. Después de implementarlos pasaron 26 casos, incluidas las 12 combinaciones inválidas de operación y estado.
- Se retiró la tolerancia a selecciones vacías en tres reglas de ArchUnit aplicables al núcleo. `.\mvnw.cmd "-Dtest=IncidentTests,ArchitectureTests" test` pasó los 33 casos.
- `.\mvnw.cmd clean verify` compiló y empaquetó el proyecto. Pasaron 37 pruebas (26 de dominio, 7 de arquitectura y 4 preexistentes de contexto y GraphQL), sin fallos, errores ni omisiones.
- Sin cambios de infraestructura, migraciones ni acceso a PostgreSQL. Quedan pendientes los casos de uso, puertos y adaptadores de incidentes.

## Hito 1B completado · 2026-12-15

- `IncidentOperations` y `AnalysisOperations` agrupan siete operaciones implementadas por `IncidentService` con Reactor y Clock. Se reutilizó el dominio sin modificarlo.
- `IncidentRepositoryPort` separa inserción, lectura versionada, listado y actualización condicional. Se documentaron la ausencia, el conflicto y la prohibición de reintentos automáticos en [arquitectura](ARCHITECTURE.md).
- TDD con `.\mvnw.cmd "-Dtest=IncidentServiceTests" test`. La primera compilación falló por los contratos aún inexistentes. Una prueba adicional detectó que un UUID nulo llegaba al repositorio. Se corrigió en la lectura común. Se añadió `reactor-test` solo en pruebas para StepVerifier.
- `.\mvnw.cmd "-Dtest=IncidentServiceTests,ArchitectureTests" test` pasó 20 casos de aplicación y 7 reglas arquitectónicas. La regla de dependencias de aplicación ya exige una selección no vacía.
- `.\mvnw.cmd clean verify` compiló y empaquetó el proyecto. Pasaron 57 pruebas (20 de aplicación, 26 de dominio, 7 de arquitectura y 4 de contexto y GraphQL), sin fallos, errores ni omisiones.
- Sin adaptadores nuevos, migraciones ni acceso a PostgreSQL. Pendiente verificar la atomicidad del control de versión en una base aislada cuando exista persistencia.

## Hito 1C completado · 2026-12-15

- V1 crea `incidents` con PK UUID, validación de estados, fechas y versión inicial cero. Dos índices cubren las páginas globales y filtradas. Flyway permanece desactivado por defecto. Su estrategia consulta `current_database()` antes de migrar y rechaza nombres distintos de `osiris_db`.
- Se implementaron `IncidentPersistenceAdapter` con DatabaseClient, `IncidentRowMapper` y la configuración de Spring. `Incident.restore` conserva identidad y fechas porque `create` genera un UUID nuevo. No se cambió la máquina de estados ni `IncidentService`.
- Una sentencia condicional actualiza por ID y versión. Si no afecta filas, distingue ausencia de conflicto según la instantánea de la sentencia. Dos escritores sobre la misma versión produjeron un éxito, un conflicto y un incremento. Se verificó la fecha ganadora sin reintentos.
- La primera ejecución aislada confirmó V1 y falló por ausencia del adaptador aún sin implementar. Con el adaptador, `.\mvnw.cmd -Pintegration "-Dtest=MigrationConfigurationTests" "-Dit.test=IncidentPersistenceIT" verify` pasó una prueba de protección y 9 de integración.
- `.\mvnw.cmd "-Dtest=IncidentTests,IncidentServiceTests,ArchitectureTests" test` pasó 54 pruebas. `.\mvnw.cmd clean verify` pasó 59. La verificación final `.\mvnw.cmd -Pintegration clean verify` pasó 59 rápidas y 9 de integración, sin fallos, errores ni omisiones. Informes en `target/surefire-reports/` y `target/failsafe-reports/`.
- Testcontainers ejecutó PostgreSQL 17.12 efímero. Se comprobó V1 en el historial, inserción, lectura independiente, paginación, restricciones, errores y ciclo completo incluido reintento hasta versión 4.
- En desarrollo, el JAR con `.env` y Flyway desactivado confirmó R2DBC UP. El contenedor existente conservó su identidad y hora de inicio. Una consulta de solo lectura confirmó que `public.incidents` sigue ausente. La aplicación de V1 a la instancia permanente queda pendiente de autorización. El siguiente desarrollo corresponde a GraphQL de negocio.

## Hito 1D completado · 2026-12-15

- El [esquema común](../src/main/resources/graphql/schema.graphqls) reemplaza al temporal. GraphiQL sigue limitado a local. Las cinco mutaciones delegan en los puertos de entrada. Se mantienen los cuatro estados de 1A y las fechas ISO 8601. Sin cambios de dominio, SQL ni mensajería.
- TDD con `IncidentGraphQlTests`. Los primeros 19 casos fallaron con HTTP 404 antes de añadir el esquema. Se añadió `spring-graphql-test` en alcance test. Se corrigió la visibilidad del nombre de base al compartir la configuración aislada entre las dos suites de integración.
- `.\mvnw.cmd "-Dtest=IncidentGraphQlControllerTests,IncidentGraphQlTests,ArchitectureTests" test` pasó 31 pruebas (2 unitarias, 21 de API y 8 de arquitectura). La traducción del conflicto se probó simulando el puerto de salida. La carrera real se comprobó en la suite de persistencia.
- `.\mvnw.cmd clean verify` pasó 83 pruebas rápidas. `.\mvnw.cmd -Pintegration clean verify` pasó esas 83 y 11 de integración (2 HTTP y 9 de persistencia), 94 en total, sin errores, fallos ni omisiones.
- `IncidentGraphQlIT` creó y consultó incidentes por HTTP contra PostgreSQL 17.12 de Testcontainers. Inicio, fallo, reintento y finalización produjeron COMPLETED con versión 4, comprobada por R2DBC tras rechazar un nuevo reintento. Se verificaron dos páginas filtradas y una página vacía.
- Flyway aplicó V1 únicamente en los entornos efímeros. No se ejecutaron operaciones sobre la instancia permanente. Aplicar V1 allí sigue pendiente de autorización explícita. El Hito 2 no se ha iniciado.

## Activación local autorizada del Hito 1 · 2026-12-15 (Bogotá)

- Se verificó por TCP en modo de solo lectura el destino `127.0.0.1:5433/osiris_db` con el rol `osiris_app`, esquema `public` y PostgreSQL 17.12. El servidor coincidió con el contenedor `osiris-postgres`. No había relaciones de usuario ni historial Flyway.
- El JAR contenía una única migración, idéntica a la V1 revisada. Flyway se activó solo en el arranque controlado de migración con destino 1. Se crearon `public.incidents`, sus índices y `public.flyway_schema_history`. Se confirmó una sola entrada, rango 1, versión 1, script `V1__create_incidents.sql`, checksum `1125853408` y éxito verdadero.
- Se inició la API con perfil local y Flyway desactivado. Actuator y R2DBC devolvieron UP y GraphiQL respondió 200. Se conservó el archivo privado de configuración y el contenedor mantuvo su identidad y fecha de inicio.
- `createIncident` registró `78d89637-ae3c-4c78-82b8-d9a0bd3fba6f` para `osiris-hito1-check`. La consulta por ID confirmó PENDING. `startIncidentAnalysis` pasó a ANALYZING. Repetir la misma mutación produjo `INVALID_TRANSITION` sin cambiar la fecha de actualización.
- Una consulta directa de solo lectura confirmó ANALYZING y versión 1, también después de las pruebas. El incidente se conservó para inspección manual.
- `.\mvnw.cmd -Pintegration verify` finalizó correctamente con 83 pruebas rápidas y 11 de integración aisladas mediante Testcontainers. Total de 94 sin fallos, errores ni omisiones. Hito 2 sin iniciar.
