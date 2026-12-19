# OSIRIS — AI Incident Intelligence

> **Documento de arranque técnico y funcional para un agente de programación**  
> Estado: propuesta inicial / definición de MVP  
> Fecha: 2026-11-04  
> Idioma del proyecto y documentación: español (identificadores y código en inglés)

## 0. Instrucción principal para el agente de programación

Construye **iterativamente** el MVP de **OSIRIS — AI Incident Intelligence**, una aplicación local para registrar, consultar y procesar de forma asíncrona incidentes técnicos mediante **Java 21, Spring Boot, Spring for GraphQL, PostgreSQL y RabbitMQ**. El proyecto está pensado para integrar inteligencia artificial en una fase futura, **pero NO debe requerir API keys, servicios de IA ni conexión a LLM para arrancar o completar el MVP**.

**Primera entrega deseada:** una API GraphQL funcional, persistencia PostgreSQL, publicación de trabajos de análisis en RabbitMQ y consumidor que simule el análisis con una respuesta determinista, actualizando el incidente. Prioriza calidad, simplicidad, pruebas reproducibles y ejecución local.

No construyas microservicios innecesarios, no agregues funcionalidades de IA ficticias presentadas como reales y no asumas credenciales, puertos personalizados ni esquemas existentes. Si algún detalle de infraestructura local falta, usa variables de entorno y valores de desarrollo documentados sin incluir secretos.

---

## 1. Visión, problema y objetivos

### Visión

OSIRIS será un pequeño **centro de investigación de incidentes técnicos**. Se registran errores de servicios, se solicita un análisis asíncrono y se consulta su estado y diagnóstico desde GraphQL. Posteriormente se añadirá un agente de IA que utilice herramientas de investigación controladas y pueda fundamentar hipótesis con evidencia.

### Valor del proyecto

- Aplicar GraphQL en un caso real (queries, mutations y más adelante subscriptions).
- Persistir incidentes e historial en PostgreSQL.
- Desacoplar solicitudes de análisis con RabbitMQ.
- Aprender diseño modular, transiciones de estado, idempotencia, manejo de errores y observabilidad.
- Preparar una interfaz de integración con IA intercambiable sin implementar todavía el proveedor.
- Integrar Oracle en una iteración posterior como fuente secundaria de información.

### No objetivos del MVP

- No conectar ChatGPT, una IA corporativa, Azure OpenAI ni otro LLM.
- No construir un chatbot, un agente autónomo, RAG ni búsqueda vectorial.
- No hacer consultas SQL arbitrarias generadas por IA.
- No desplegar Kubernetes, Terraform ni una plataforma de microservicios.
- No crear el frontend React en la primera entrega.
- No conectar sistemas productivos ni ingerir información sensible real.

---

## 2. Infraestructura disponible y componentes pendientes

### Confirmado por el usuario

| Componente | Situación | Rol previsto |
|---|---|---|
| PostgreSQL local | Disponible | Base principal de incidentes, diagnósticos e historial |
| Oracle local | Disponible | Fuente secundaria **en fase futura** |
| RabbitMQ local | Disponible | Cola de solicitudes de análisis |
| Acceso a IA empresarial y ChatGPT | Disponible a nivel de usuario | **Integración aplazada**; no se presupone acceso API |

### Por verificar / preparar

- Java JDK 21.
- Git y un IDE (VS Code o IntelliJ IDEA).
- Maven instalado o Maven Wrapper generado con el proyecto.
- Spring Boot y dependencias compatibles seleccionadas mediante Spring Initializr; verificar versiones actuales antes de fijarlas.
- Conectividad y credenciales locales de PostgreSQL y RabbitMQ, mediante configuración externa.
- Docker, **opcional** (los servicios ya existen localmente).
- Herramienta de pruebas GraphQL: GraphiQL integrada o Postman/Altair.

Comandos sugeridos para verificar el ambiente:

```bash
java -version
mvn -version
git --version
docker --version
```

Si Maven no está instalado, usar `./mvnw` o `mvnw.cmd` del proyecto.

---

## 3. Decisiones arquitectónicas (ADRs iniciales)

| ID | Decisión | Razón | Trade-off |
|---|---|---|---|
| ADR-001 | Java 21 + Spring Boot | Ecosistema maduro para GraphQL, R2DBC y AMQP | Requiere JDK y configuración de dependencias |
| ADR-002 | Spring for GraphQL | GraphQL dentro del backend; no requiere servidor GraphQL aparte | Requiere definir schema y resolvers |
| ADR-003 | Monolito modular con consumidor RabbitMQ dentro del mismo despliegue **en MVP** | Menos componentes para desarrollar y depurar | Escalado independiente pendiente; extraíble más adelante |
| ADR-004 | PostgreSQL como sistema de registro | Fuente única de estados y análisis | Oracle no participa en MVP |
| ADR-005 | RabbitMQ para trabajos asíncronos | La mutation no bloquea durante el análisis | Implica reintentos, duplicados y errores de mensajería |
| ADR-006 | `MockIncidentAnalyzer` determinista | Prueba flujo end-to-end sin IA real | Diagnósticos simulados, no inteligencia real |
| ADR-007 | IA detrás de interfaz `IncidentAnalyzer` | Sustituir mock por adaptador LLM en otra fase | Abstracción adicional deliberada |
| ADR-008 | GraphQL HTTP primero; subscriptions después | Entregar valor verificable en pasos pequeños | Sin actualización push en el primer hito |
| ADR-009 | WebFlux, Reactor y Spring Data R2DBC para PostgreSQL | Evita ocupar hilos durante la espera de E/S | Exige composición reactiva, SQL explícito para relaciones y pruebas de integración del esquema |
| [ADR-010](decisions/ADR-010-arquitectura-hexagonal.md) | Arquitectura hexagonal por funcionalidad | Aísla el dominio y los casos de uso | Requiere puertos, mapeos y verificación con ArchUnit |

**Nota sobre servicios:** se había considerado una API y un worker independientes. Para el **MVP más pequeño**, implementar el consumidor como módulo del mismo Spring Boot, desacoplado por AMQP. Si el proyecto lo amerita, después separar el worker en un segundo proceso, manteniendo los contratos.

---

## 4. Arquitectura objetivo

```mermaid
flowchart TD
    U[Cliente GraphQL / GraphiQL] -->|HTTP| API[Spring for GraphQL sobre WebFlux]
    API --> APP[Servicios con Reactor]
    APP -->|Spring Data R2DBC| PG[(PostgreSQL)]
    F[Flyway al arrancar] -->|JDBC| PG
    APP -->|Publica AnalyzeIncidentRequested| MQ[(RabbitMQ)]
    MQ -->|Consume| WORKER[Incident Analysis Consumer]
    WORKER --> ANALYZER[IncidentAnalyzer interface]
    ANALYZER --> MOCK[MockIncidentAnalyzer - MVP]
    ANALYZER -.->|Fase IA| LLM[LLM corporativo o API OpenAI]
    WORKER --> PG
    WORKER -.->|Fase subscriptions| EVENTS[GraphQL event publisher]
    EVENTS -.-> U
    WORKER -.->|Fase Oracle| ORA[(Oracle)]
```

### ADR-009 aprobada para el Hito 0

Spring for GraphQL se ejecuta sobre WebFlux y Reactor Netty. Los casos de uso devuelven `Mono` para cero o un resultado y `Flux` para secuencias. Spring gestiona la suscripción. Los resolvers y servicios deben evitar `block()`, suscripciones manuales y E/S bloqueante en el event loop. Las transacciones R2DBC comparten el contexto de Reactor dentro de la cadena.

El equipo debe controlar la carga de relaciones, la paginación y los límites del pool. Al retirar JPA se pierde la validación de esquema de Hibernate. Las migraciones versionadas y las pruebas contra PostgreSQL deben cubrir esa responsabilidad. Flyway usa JDBC síncrono únicamente durante el arranque autorizado. Esto añade un segundo driver y tiempo de inicio sin introducir JDBC en las solicitudes.

### Flujo MVP

1. Un usuario ejecuta `createIncident` en GraphQL.
2. El backend valida datos, persiste el incidente en PostgreSQL con `PENDING` y devuelve su ID.
3. Un usuario ejecuta `analyzeIncident(id)`.
4. El servicio marca el incidente como solicitado para análisis y publica `AnalyzeIncidentRequested` en RabbitMQ. La publicación debe ocurrir **después de confirmar la transacción de base de datos**; para el MVP puede usarse publicación después de commit con manejo claro de fallos. Un patrón transactional outbox se considera mejora posterior si se requiere garantía fuerte DB↔broker.
5. El consumidor lee el mensaje, realiza transición a `ANALYZING` y usa `MockIncidentAnalyzer`.
6. El mock produce un resultado determinista y explícitamente identificado como `SIMULATED`.
7. El consumidor guarda el diagnóstico, registra evento/historial y pasa el incidente a `COMPLETED`.
8. El cliente consulta `incident(id)` o `incidents` para ver el resultado.
9. Si hay error, se registra el intento y se aplica política de reintento; los fallos definitivos dejan `FAILED` y no se pierden silenciosamente.

La mutation **no debe esperar** a que termine el análisis.

### Transiciones de estado

```text
PENDING --analyzeIncident--> QUEUED --> ANALYZING --> COMPLETED
                                   \--> FAILED
```

Se permite reintentar desde `FAILED` mediante una nueva solicitud (definir regla explícita). Evitar dos análisis simultáneos sobre el mismo incidente. `PENDING` representa recién creado; `QUEUED`, trabajo solicitado; `ANALYZING`, consumidor ejecutando; `COMPLETED`, análisis persistido; `FAILED`, error definitivo.

---

## 5. Estructura sugerida del repositorio

```text
osiris-incident-intelligence/
├── README.md
├── docs/
│   ├── architecture.md
│   ├── graphql-examples.md
│   └── decisions/
├── .env.example
├── .gitignore
├── pom.xml
├── mvnw
├── mvnw.cmd
└── src/
    ├── main/
    │   ├── java/com/osiris/incidentintelligence/
    │   │   ├── OsirisApplication.java
    │   │   ├── incident/
    │   │   │   ├── domain/
    │   │   │   ├── application/
    │   │   │   ├── infrastructure/persistence/
    │   │   │   ├── infrastructure/messaging/
    │   │   │   └── infrastructure/graphql/
    │   │   ├── analysis/
    │   │   │   ├── application/
    │   │   │   ├── domain/
    │   │   │   └── infrastructure/mock/
    │   │   └── config/
    │   └── resources/
    │       ├── application.yml
    │       ├── graphql/schema.graphqls
    │       └── db/migration/
    └── test/
        └── java/com/osiris/incidentintelligence/
```

No crear capas artificiales ni grandes frameworks internos; separar responsabilidades con criterio.

---

## 6. Contrato GraphQL del Hito 1D

El [esquema ejecutable](../src/main/resources/graphql/schema.graphqls) define el contrato vigente. Consultar el [README](../README.md) para ver ejemplos, parámetros y códigos de error.

- La consulta `incident` devuelve un incidente por UUID. Si falta, devuelve el campo nulo y el error `INCIDENT_NOT_FOUND`.
- `incidents` admite estado opcional y paginación. El límite predeterminado es 20, con máximo de 100. El desplazamiento empieza en cero.
- `createIncident` requiere servicio y descripción. Las fechas se representan como cadenas ISO 8601 UTC sin dependencia de escalares adicionales.
- `startIncidentAnalysis`, `completeIncidentAnalysis`, `failIncidentAnalysis` y `retryIncidentAnalysis` exponen las transiciones explícitas del dominio. Las cuatro operan sobre un UUID y devuelven el incidente actualizado.
- En este hito solo existen PENDING, ANALYZING, COMPLETED y FAILED. El flujo de la sección 4 con `analyzeIncident`, QUEUED y diagnóstico pertenece al Hito 2. Estos elementos no forman parte del contrato activo.

El endpoint HTTP es `POST /graphql`. GraphiQL está disponible solo en el perfil local en `/graphiql`.

### Subscriptions: iteración posterior

```graphql
type Subscription {
  incidentUpdated(id: ID!): Incident!
}
```

No implementarlas hasta validar la persistencia y el procesamiento AMQP. Una instancia local puede usar un publisher interno de eventos, pero si API y worker se separan, se necesitará distribución de eventos entre procesos. Verificar transporte WebSocket y comportamiento de reconexión.

---

## 7. Modelo de datos PostgreSQL

Usar **Flyway** para migrations SQL versionadas. Tablas mínimas propuestas:

### `incidents`

| Campo | Tipo sugerido | Notas |
|---|---|---|
| `id` | UUID PK | Identificador |
| `service` | VARCHAR(120) NOT NULL | Servicio afectado |
| `description` | TEXT NOT NULL | Descripción sanitizada del error |
| `status` | VARCHAR(24) NOT NULL | Enum de estado |
| `created_at` | TIMESTAMPTZ NOT NULL | Creación |
| `updated_at` | TIMESTAMPTZ NOT NULL | Última actualización |
| `version` | BIGINT NOT NULL | Optimistic locking opcional/recomendado |

### `diagnoses`

| Campo | Tipo sugerido | Notas |
|---|---|---|
| `id` | UUID PK | Identificador |
| `incident_id` | UUID FK UNIQUE NOT NULL | Un diagnóstico vigente por incidente en MVP |
| `summary` | TEXT NOT NULL | Resumen |
| `possible_cause` | TEXT | Hipótesis |
| `recommendations` | JSONB NOT NULL | Lista de recomendaciones |
| `source` | VARCHAR(24) NOT NULL | `SIMULATED` inicialmente |
| `created_at` | TIMESTAMPTZ NOT NULL | Fecha |

### `analysis_jobs` (recomendado)

| Campo | Tipo sugerido | Notas |
|---|---|---|
| `id` | UUID PK | Identificador de solicitud para deduplicación |
| `incident_id` | UUID FK NOT NULL | Referencia |
| `status` | VARCHAR(24) NOT NULL | `QUEUED`, `ANALYZING`, `COMPLETED`, `FAILED` |
| `attempt_count` | INTEGER NOT NULL DEFAULT 0 | Intentos |
| `last_error` | TEXT | Error sanitizado |
| `created_at` | TIMESTAMPTZ NOT NULL | Fecha |
| `updated_at` | TIMESTAMPTZ NOT NULL | Fecha |

Definir índices en `incidents(status, created_at DESC)` y `analysis_jobs(incident_id, status)`. Incluir restricciones y claves foráneas. No guardar secretos ni datos confidenciales en `description`, `last_error` o los logs.

---

## 8. RabbitMQ: contrato y robustez

Topología sugerida (nombres configurables):

```text
Exchange: osiris.analysis.exchange (direct)
Routing key: incident.analyze
Queue: osiris.analysis.requests
Dead-letter exchange: osiris.analysis.dlx
Dead-letter queue: osiris.analysis.dlq
```

Payload del evento:

```json
{
  "eventId": "UUID",
  "jobId": "UUID",
  "incidentId": "UUID",
  "eventType": "AnalyzeIncidentRequested",
  "schemaVersion": 1,
  "occurredAt": "2026-11-04T20:00:00Z"
}
```

### Reglas mínimas

- Declarar exchange y queue durables, mensajes persistentes; validar rutas y bindings.
- No transmitir descripciones completas ni credenciales en el mensaje; transportar identificadores y consultar los datos desde el worker.
- El consumidor debe ser **idempotente** respecto de `jobId` (reentregas no provocan doble diagnóstico).
- Usar `ack` tras persistencia exitosa y tratamiento explícito de `nack`/requeue.
- Implementar reintentos **acotados**, evitando bucles infinitos de requeue; fallos definitivos a DLQ.
- Si el broker no está disponible al enviar, no fingir éxito: registrar fallo y permitir recuperar/reintentar publicación. Documentar que la publicación tras commit sin outbox puede dejar brecha de consistencia; agregar outbox cuando se priorice confiabilidad.
- Establecer reglas para solicitudes duplicadas concurrentes.
- Incluir pruebas de manejo de mensajes duplicados y errores del mock.

---

## 9. Integración de IA: explícitamente diferida

La IA empresarial está disponible para el usuario, pero **no está confirmado que exista una API accesible**, su proveedor, su protocolo o sus permisos. Una suscripción a ChatGPT **no equivale** a acceso de API de OpenAI.

### Diseño preparatorio, sin conexión real

```java
public interface IncidentAnalyzer {
    AnalysisResult analyze(IncidentContext context);
}
```

Implementar en MVP `MockIncidentAnalyzer` con reglas deterministas para ejemplos como `timeout`, `connection refused` y errores genéricos. Retornar `source = SIMULATED`. **No afirmar** que se trata de un diagnóstico generado por un LLM real.

En fase futura:

- Confirmar endpoint/API, autenticación, modelo, cuotas, políticas corporativas y autorización de tratamiento de datos.
- Evaluar Spring AI, capacidades de tool calling y respuestas estructuradas.
- Diseñar herramientas de acceso **solo lectura**, acotadas, auditadas y parametrizadas.
- Buscar incidentes similares, recuperar evidencias y proponer hipótesis indicando grado de incertidumbre.
- Prohibir SQL generado de ejecución libre, operaciones destructivas y exposición de secretos.
- Sustituir el mock mediante configuración/inyección de dependencias.

---

## 10. Oracle, frontend y otras ampliaciones futuras

### Oracle (fase posterior)

Como segunda fuente de datos, idealmente de pruebas o simulados, para enriquecer investigaciones. Definir adaptador JDBC de solo lectura, datasource separado y consultas parametrizadas. No tocarlo en MVP.

### React + Apollo Client (fase posterior)

Dashboard para listar incidentes, crear incidentes, lanzar análisis, ver estados y diagnósticos. Luego incorporar GraphQL subscriptions para actualizaciones en tiempo real.

### Observabilidad (básica desde MVP, avanzada después)

- Spring Boot Actuator: health/info y readiness si corresponde.
- Logs estructurados de incident/job ID sin payloads sensibles.
- Métricas mínimas: incidentes creados, análisis completados/fallidos, tiempo de procesamiento, profundidad de cola si está disponible.
- OpenTelemetry, Prometheus/Grafana y tracing distribuido en iteraciones posteriores.

---

## 11. Configuración local

El perfil `local` habilita GraphiQL y escucha en 127.0.0.1. El perfil `test` crea la infraestructura reactiva sin abrir conexiones. Consulta los comandos del [README](../README.md).

```dotenv
SPRING_PROFILES_ACTIVE=local
DB_HOST=127.0.0.1
DB_PORT=5433
DB_NAME=osiris_db
DB_USERNAME=
DB_PASSWORD=
```

El host, puerto y nombre sustituyen a `DB_URL` y determinan el mismo destino para `spring.r2dbc.url` y `spring.flyway.url`. Spring Boot importa el archivo privado de la raíz con `spring.config.import=optional:file:./.env[.properties]`. Las variables del entorno tienen prioridad. Flyway permanece desactivado por defecto. Nunca versionar secretos. La inicialización SQL automática está desactivada. Antes de habilitar Flyway, verificar la identidad de la base y la autorización de escritura. En entornos con roles separados, usar `SPRING_FLYWAY_USER` y `SPRING_FLYWAY_PASSWORD` para migrar.

---

## 12. Dependencias previstas

Generar un proyecto Maven desde **Spring Initializr** con versiones **estables y compatibles** (no fijar versiones a ciegas):

- Spring WebFlux y Reactor Netty
- Spring for GraphQL
- Spring Data R2DBC
- PostgreSQL R2DBC y driver JDBC reservado para Flyway
- Spring for RabbitMQ (AMQP)
- Validation
- Spring Boot Actuator
- Flyway Migration (más módulo PostgreSQL cuando la versión lo requiera)
- Spring Boot Test, WebTestClient y JUnit Jupiter
- Testcontainers para PostgreSQL/RabbitMQ (recomendado en pruebas de integración)

**Spring AI no es dependencia del MVP**. Incorporarla después de elegir proveedor y comprobar compatibilidad.

---

## 13. Plan de implementación con entregables

### Hito 0 — Bootstrap y verificación de ambiente

- Crear repositorio y proyecto Spring Boot Maven Java 21.
- Confirmar conectividad PostgreSQL y RabbitMQ (sin exponer credenciales).
- Configurar perfiles local/test, Flyway y health checks.
- Registrar instrucciones de arranque y `.env.example`.

**Aceptación:** `./mvnw test` compila y aplicación inicia con configuración válida.

### Hito 1 — CRUD mínimo por GraphQL

- Migraciones y entidades de incidentes.
- `createIncident`, `incident`, `incidents`.
- Validaciones, errores y paginación simple.
- Pruebas de resolvers, repositorios y servicios.

**Aceptación:** se registra un incidente y se recupera desde GraphQL, persistido en PostgreSQL.

### Hito 2 — Pipeline asíncrono

- `analyzeIncident` crea job y publica mensaje.
- Exchange, cola y consumidor RabbitMQ.
- `MockIncidentAnalyzer` produce diagnóstico simulado.
- Estados `QUEUED`, `ANALYZING`, `COMPLETED`, `FAILED`.
- Persistencia de diagnóstico y manejo de duplicados/fallos.

**Aceptación:** la mutation retorna sin esperar el análisis; por consulta posterior se observa `COMPLETED` y `source=SIMULATED`.

### Hito 3 — Robustez y documentación

- Reintentos acotados, DLQ y tratamiento de broker caído.
- Pruebas de integración con PostgreSQL y RabbitMQ.
- README, esquema de arquitectura, ejemplos GraphQL y guía de troubleshooting.
- Logs de correlación y Actuator.

**Aceptación:** pruebas de integración pasan, errores dejan estados trazables y no existen reintentos infinitos.

### Iteraciones posteriores (NO parte de la primera entrega)

1. Subscriptions GraphQL y dashboard React.
2. Separar worker en despliegue independiente si hay motivo técnico.
3. Integrar Oracle con consultas seguras y de solo lectura.
4. Elegir e integrar modelo de IA real; herramientas de investigación y evaluación de respuestas.
5. Outbox, métricas/tracing más avanzados y análisis de similitud.

---

## 14. Estrategia de QA y criterios de aceptación

La [estrategia de pruebas](TESTING_STRATEGY.md) distingue las verificaciones rápidas de las que requieren PostgreSQL aislado.

| ID | Escenario | Resultado esperado |
|---|---|---|
| QA-01 | Crear incidente válido | ID persistido; estado `PENDING` |
| QA-02 | Crear con campos vacíos | Error de validación claro |
| QA-03 | Consultar ID inexistente | `null` en query o error coherente según contrato |
| QA-04 | Listar con filtro de estado | Solo incidentes coincidentes |
| QA-05 | Solicitar análisis | Retorno rápido; transición `QUEUED` |
| QA-06 | Consumir mensaje válido | Estado `COMPLETED`, diagnóstico `SIMULATED` |
| QA-07 | Reentrega del mismo `jobId` | Sin procesamiento duplicado ni diagnóstico inconsistente |
| QA-08 | Dos solicitudes simultáneas | No se generan dos trabajos activos para el mismo incidente |
| QA-09 | Error del analizador | Reintentos limitados y estado final trazable |
| QA-10 | Mensaje no procesable | Política explícita de DLQ |
| QA-11 | RabbitMQ indisponible | Error recuperable, sin falso estado de éxito confirmado |
| QA-12 | Reiniciar aplicación | Incidentes y resultados continúan en PostgreSQL |

### Ejemplo Gherkin

```gherkin
Feature: Análisis asíncrono de incidentes
  Scenario: Análisis simulado exitoso
    Given existe un incidente en estado PENDING
    When solicito analyzeIncident para ese incidente
    Then el sistema registra el trabajo y devuelve el incidente en estado QUEUED
    And RabbitMQ recibe un evento AnalyzeIncidentRequested
    When el consumidor procesa el evento
    Then el incidente termina en estado COMPLETED
    And el diagnóstico almacenado indica fuente SIMULATED
```

---

## 15. Seguridad y buenas prácticas

- Datos **simulados**; nunca pegar logs con tokens, contraseñas, ICCID/IMEI u otros identificadores sensibles reales.
- Acceso por mínimo privilegio, validación de inputs y consultas parametrizadas.
- No exponer stack traces internos ni secretos por GraphQL.
- Configuración sensible solo con variables de entorno/gestor de secretos.
- Deshabilitar GraphiQL y restringir introspección/acceso cuando se lleve a un entorno no local (según requisitos).
- Sanitizar salida de errores, limitar tamaño de campos y profundidad/complejidad de queries cuando sea pertinente.
- IA futura: solo lectura, permisos restrictivos, auditoría y aprobación para acciones sensibles.

---

## 16. Definition of Done del MVP

Se considera completo el MVP si:

- [ ] Arranca localmente usando PostgreSQL y RabbitMQ existentes.
- [ ] Incluye migrations Flyway reproducibles.
- [ ] GraphQL ofrece las queries y mutations definidas.
- [ ] Crea y persiste incidentes correctamente.
- [ ] `analyzeIncident` publica una solicitud asíncrona.
- [ ] El consumidor procesa eventos y persiste diagnósticos simulados.
- [ ] Se verifican idempotencia, transiciones válidas y manejo de fallos.
- [ ] Hay pruebas unitarias y de integración relevantes.
- [ ] `README.md` documenta configuración, arranque, pruebas y ejemplos de llamadas.
- [ ] No se requiere ni se simula fraudulentamente una conexión de IA real.
- [ ] No hay secretos en el repositorio.

---

## 17. Primer encargo concreto al agente (copiar y pegar)

> Actúa como Lead Engineer Java. Lee completamente `OSIRIS_AI_Incident_Intelligence_Proyecto.md` y construye **solo Hito 0 e Hito 1** para empezar. Crea proyecto Maven con Java 21 y Spring Boot compatible, Spring for GraphQL, WebFlux, Reactor, PostgreSQL, Spring Data R2DBC, Flyway por JDBC al iniciar, Validation y Actuator; organiza el código por módulos de incidentes; implementa `createIncident`, `incident` e `incidents` con persistencia real, validaciones, pruebas y README. Habilita GraphiQL para uso local. Usa variables de entorno y `.env.example` sin credenciales reales. No integres IA, Oracle ni frontend, y no avances a RabbitMQ hasta verificar con pruebas el Hito 1. Entrega archivos completos, instrucciones exactas de arranque y comandos de prueba. Si no puedes ejecutar por falta de infraestructura o credenciales, señala la limitación sin inventar resultados.

---

## 18. Glosario breve

- **GraphQL:** lenguaje y runtime de API que permite solicitar campos específicos mediante queries/mutations/subscriptions.
- **GraphiQL:** interfaz de exploración y pruebas de GraphQL.
- **RabbitMQ:** broker para trabajo asíncrono basado en mensajes.
- **DLQ:** cola de mensajes que no pudieron procesarse de manera definitiva.
- **Idempotencia:** recibir el mismo evento varias veces no altera el resultado más de una vez.
- **Transactional outbox:** patrón que reduce brechas de consistencia entre cambios de base de datos y publicación de eventos.
- **LLM:** modelo de lenguaje que podrá integrarse en fase futura.
- **Mock:** implementación simulada y controlada para probar flujos sin proveedores reales.

---

**Prioridad inmediata:** completar Hitos 0–1 con GraphQL y PostgreSQL; después Hito 2 con RabbitMQ; dejar IA y Oracle fuera de alcance hasta contar con un flujo base verificable.
