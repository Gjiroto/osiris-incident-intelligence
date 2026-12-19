# Arquitectura de OSIRIS

OSIRIS es un monolito modular. Cada funcionalidad agrupa su dominio, sus casos de uso
y sus adaptadores. La [ADR-010](decisions/ADR-010-arquitectura-hexagonal.md)
complementa la decisión reactiva ADR-009 de la [especificación](OSIRIS_AI_Incident_Intelligence_Proyecto.md).

## Dirección de las dependencias

Las flechas representan dependencias de código. El control en ejecución puede ir
desde un caso de uso a un adaptador a través de una interfaz que pertenece a la aplicación.

```mermaid
flowchart LR
    G[infrastructure.graphql] --> I[application.port.in]
    U[application] -->|implementa| I
    U --> D[domain]
    U --> O[application.port.out]
    P[infrastructure.persistence] -->|implementa| O
    P --> D
```

## Paquetes de una funcionalidad

Para incidentes, la raíz es `com.osiris.incidentintelligence.incident`.
El Hito 1D conecta los adaptadores GraphQL y R2DBC a través de los puertos de aplicación.

| Paquete | Responsabilidad | Límites |
|---|---|---|
| `domain` | Entidades con identidad, objetos de valor, enumeraciones, invariantes y excepciones de negocio | Java puro, sin Spring, GraphQL, Reactor, JDBC ni anotaciones de persistencia |
| `application.port.in` | Contratos de los casos de uso que invocan los adaptadores de entrada | Tipos propios, dominio y contratos reactivos |
| `application.port.out` | Capacidades externas necesarias para los casos de uso | Expresar necesidades del negocio sin exponer SQL, repositorios Spring ni filas |
| `application` | Implementar casos de uso, coordinar puertos y delegar reglas al dominio | Depende del dominio y contratos propios. Se admite Reactor para componer resultados |
| `infrastructure.graphql` | Validar la forma de la petición, transformar DTOs, invocar puertos de entrada y traducir errores | Sin acceso directo a persistencia |
| `infrastructure.persistence` | Implementar puertos de salida, mapear modelos y operar con R2DBC | Filas, consultas y repositorios Spring Data permanecen aquí |
| `infrastructure.config` | Conectar implementaciones y configurar transacciones y frameworks cuando haga falta | Sin decisiones de negocio |

`OsirisApplication` arranca Spring desde la raíz del monolito. La configuración de
infraestructura construye los casos de uso por constructor. Una transacción necesaria
para varias escrituras debe abarcar la operación completa en una misma cadena
reactiva. Aplicar el operador transaccional desde infraestructura, manteniendo
el núcleo independiente de Spring.

## Casos de uso de incidentes · Hito 1B

`IncidentService` recibe `IncidentRepositoryPort` y un `Clock` por constructor.
Los puertos de entrada separan la gestión de incidentes del ciclo de análisis.

- `IncidentOperations` crea, consulta por UUID y lista. La consulta de un ID válido
  ausente emite `IncidentNotFoundException`. Un UUID nulo es un argumento inválido.
  El listado devuelve un `Flux` que puede estar vacío. El estado nulo omite el
  filtro. Se eligió un límite de 1 a 100 y un desplazamiento desde cero según la
  sección 6 de la especificación. El repositorio filtra antes de paginar con orden estable.
- `AnalysisOperations` inicia, completa, marca el fallo o reintenta explícitamente.
  Cada operación delega la transición en `Incident`. Si el dominio la rechaza,
  la cadena termina antes de escribir.

Las operaciones son diferidas. Crear o cambiar estado devuelve un `Mono<Incident>`
que emite únicamente tras completarse la escritura. Cada suscripción ejecuta la
operación de nuevo. No aplicar reintentos automáticos a comandos.

### Contrato de concurrencia optimista

1. Cada lectura del puerto de salida entrega una instancia independiente del
   incidente mutable y su versión en `VersionedIncident`. La versión pertenece
   al contrato de persistencia y queda fuera del dominio y los puertos de entrada.
2. El servicio aplica la operación a esa instancia y pasa la versión leída a
   `updateStatus`. El adaptador comprueba ID y versión, escribe el estado y la
   fecha de actualización e incrementa la versión en una operación atómica.
3. Si dos operaciones leen la misma versión, solo la primera escritura puede
   completarse. Una expresión de tabla común cuenta las filas de `UPDATE ... RETURNING`.
   Si son cero, la misma sentencia comprueba la existencia del ID en su instantánea.
   Un ID ausente produce `IncidentNotFoundException` y un ID presente produce
   `IncidentConflictException`. Esta distinción sustituye la decisión provisional de 1B.
4. El servicio propaga el error sin volver a leer ni escribir. Se descarta la
   instancia modificada. El solicitante debe consultar el estado actual antes
   de decidir otra acción. El adaptador no debe compartir instancias mutables
   entre solicitudes.

### Persistencia del Hito 1C

`IncidentPersistenceAdapter` usa `DatabaseClient` con parámetros enlazados.
Cada escritura es una sentencia. No requiere una transacción adicional de
lectura y escritura. Una clave duplicada genera conflicto. Los demás errores
de acceso a datos se encapsulan en `IncidentPersistenceException` conservando la causa.

`IncidentRowMapper` invoca `Incident.restore` para conservar UUID, estado y fechas
en una instancia nueva. La fábrica de creación siempre genera un UUID, por lo que
no sirve para reconstrucción. Ambas rutas comparten validaciones de campos y fechas.
El reloj UTC de la aplicación usa microsegundos, la precisión de TIMESTAMPTZ.

La clave primaria cubre búsquedas y actualizaciones por UUID. El listado ordena
por `created_at DESC, id DESC` para desempatar fechas. Un índice cubre ese orden
global y otro antepone `status` para consultas filtradas. La versión comienza en
cero y se mantiene fuera del modelo de dominio. La columna `service` admite 120
caracteres según la sección 7 de la especificación.

## Entrada GraphQL · Hito 1D

`IncidentGraphQlController` recibe exclusivamente `IncidentOperations` y
`AnalysisOperations`. Convierte los UUID en la frontera, valida el DTO de
creación y usa el límite máximo del puerto de consulta. El esquema restringe
los estados y exige los argumentos obligatorios. `IncidentResponse.from` proyecta
el dominio sin exponer versiones de persistencia. Las fechas conservan la
precisión del instante mediante ISO 8601.

`IncidentGraphQlErrors` traduce las excepciones de los resolvers y normaliza
los errores de documento y variables previos a la ejecución. Usa mensajes
controlados y un identificador de ejecución. Los registros de esta traducción
omiten argumentos, consultas, causas y mensajes internos. El [README](../README.md)
documenta el contrato de errores.

## Límites verificables

`ArchitectureTests` revisa las clases de producción. Detecta paquetes ajenos a las
tres capas de incidentes, dependencias externas del núcleo, JDBC en el núcleo,
acceso de GraphQL a persistencia y ciclos entre paquetes. La lista permitida de
dependencias del dominio también excluye anotaciones de frameworks presentes en el bytecode.

Los adaptadores de persistencia se nombran `*Adapter` e implementan una interfaz
de `application.port.out`. La regla usa ese sufijo para distinguirlos de mappers,
filas y repositorios técnicos. Revisar el nombre y la semántica del puerto en cada
cambio. Al incorporar otra funcionalidad, extender las reglas de capas a su raíz.
