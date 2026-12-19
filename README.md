# OSIRIS — AI Incident Intelligence

[Guía paso a paso del Hito 1](docs/GUIA_PRUEBAS_HITO_1.md) · Arranque, GraphiQL, errores controlados y parada en PowerShell.

Monolito modular Java 21 con Spring Boot 4.2.0 y Spring for GraphQL 2.1.0.
El Hito 1D expone los siete casos de uso mediante GraphQL sobre WebFlux,
con persistencia reactiva en PostgreSQL y migración inicial Flyway.

[Preparar el entorno](#preparar-el-entorno) · [IntelliJ IDEA](#arrancar-desde-intellij-idea) · [PowerShell](#arrancar-desde-powershell) · [cURL para Postman e Insomnia](#probar-con-postman-o-insomnia)

## Compilar y probar

Usa un JDK 21 con JAVA_HOME configurado y su directorio bin en PATH. El Wrapper
descarga Maven 3.10.2 y las dependencias desde Maven Central en el primer uso.

```powershell
java -version
.\mvnw.cmd -v
.\mvnw.cmd test
.\mvnw.cmd clean verify
```

En Linux o macOS usa `sh mvnw test` y `sh mvnw clean verify`.
El perfil `test` crea el contexto WebFlux y una fábrica R2DBC sin abrir conexiones.
Las pruebas verifican el driver, el gestor transaccional, la ausencia de un DataSource
JDBC y que GraphiQL esté deshabilitado. Al combinar `local` y `test`, WebTestClient
comprueba la redirección de GraphiQL y la introspección. La conectividad real se valida por separado.

Para ejecutar también las pruebas de persistencia, inicia Docker y ejecuta
`.\mvnw.cmd -Pintegration clean verify`. Testcontainers crea un PostgreSQL 17.12
efímero con su propio puerto y credenciales. Failsafe ejecuta los casos `*IT`.
El primer uso requiere descargar las imágenes de PostgreSQL y Ryuk si faltan.

En IntelliJ puedes ejecutar una clase de prueba desde el triángulo verde junto
a su nombre. Para correr toda la suite, abre la ventana **Maven**, selecciona
**Execute Maven Goal** y ejecuta `verify` o `-Pintegration verify` con Docker activo.
Estas pruebas arrancan su propio contexto. No requieren una instancia de OSIRIS en 8080.

## Preparar el entorno

Abre la carpeta que contiene `pom.xml`, `mvnw.cmd` y `src`. Usa un JDK 21 y
PostgreSQL 17. Elige IntelliJ o PowerShell para arrancar el servidor. Si ya
está activo en el puerto 8080, pasa directamente a las pruebas con cURL.

Spring Boot importa `.env` desde el **directorio de trabajo** mediante
`spring.config.import=optional:file:./.env[.properties]`. Conserva el archivo
existente. Si es tu primera instalación, copia `.env.example` como `.env`
desde el explorador del IDE o desde PowerShell.

```powershell
if (-not (Test-Path -LiteralPath .env)) { Copy-Item -LiteralPath .env.example -Destination .env }
```

| Propiedad de `.env` | Valor en desarrollo |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `local` |
| `DB_HOST` | `127.0.0.1` |
| `DB_PORT` | `5433` |
| `DB_NAME` | `osiris_db` |
| `DB_USERNAME`, `DB_PASSWORD` | Credenciales privadas del rol de aplicación |

Usa una asignación por línea, sin `export` ni comillas envolventes. En formato
Java Properties las barras invertidas literales se escriben como `\\`. Git
excluye las variantes privadas de `.env`. Las variables del proceso tienen
prioridad sobre el archivo.

En Docker Desktop comprueba que **osiris-postgres** está en ejecución y que el
puerto 5432 del contenedor está publicado en `127.0.0.1:5433`. Si está detenido,
inicia ese contenedor. La base local del Hito 1 ya tiene V1. Mantén Flyway
desactivado en los arranques habituales. Para otra instalación consulta
[Persistencia y migraciones](#persistencia-y-migraciones).

## Arrancar desde IntelliJ IDEA

1. Selecciona **File → Open**, elige la raíz del proyecto y acepta la importación Maven. Si el IDE no reconoce el módulo, abre `pom.xml` como proyecto Maven.
2. En **File → Project Structure → Project** selecciona un **JDK 21** como SDK del proyecto. En **Settings → Build, Execution, Deployment → Build Tools → Maven** selecciona el Maven Wrapper del proyecto. Recarga Maven desde la ventana **Maven** y espera a que resuelva las dependencias.
3. Abre [OsirisApplication.java](src/main/java/com/osiris/incidentintelligence/OsirisApplication.java). Usa el triángulo verde junto a `main` y selecciona **Run 'OsirisApplication.main()'**. Si prefieres crear la configuración antes de iniciar, usa **Run → Edit Configurations → + → Application**.
4. En **Run → Edit Configurations** comprueba los valores siguientes. Si modificas la configuración, pulsa **Apply** y vuelve a ejecutar.

| Campo | Valor |
|---|---|
| Name | `OSIRIS local` |
| Main class | `com.osiris.incidentintelligence.OsirisApplication` |
| JRE / SDK | JDK 21 |
| Use classpath of module | Módulo Maven `incident-intelligence` o su módulo principal `main` |
| Working directory | `$PROJECT_DIR$` si abriste la raíz, o la ruta de la carpeta que contiene `.env` |
| Program arguments | `--spring.profiles.active=local --spring.flyway.enabled=false` |
| Environment variables | Deja las credenciales en `.env`. Elimina valores `DB_*` antiguos que puedan sobrescribirlo. |

Una configuración Java **Application** es suficiente. Si el IDE creó una de tipo
**Spring Boot**, puedes conservarla con la misma clase y directorio. El proyecto
ya importa `.env`, así que no necesitas un plugin adicional.

En **Run** busca el perfil `local`, el inicio de Netty en 8080 y `Started OsirisApplication`.
Usa **Debug** para poner puntos de interrupción en el controlador y **Stop** (cuadrado
rojo) para detener solo OSIRIS. [Referencia de configuración de IntelliJ IDEA](https://www.jetbrains.com/help/idea/run-debug-configuration-application.html).

## Arrancar desde PowerShell

Desde la raíz, con Java 21 en `JAVA_HOME` y su carpeta `bin` en `Path`, ejecuta:

```powershell
java -version
.\mvnw.cmd -v
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--spring.profiles.active=local --spring.flyway.enabled=false"
```

Si prefieres el JAR, ejecuta estos comandos en lugar de `spring-boot:run`.

```powershell
.\mvnw.cmd package -DskipTests
java -jar .\target\incident-intelligence-0.0.1-SNAPSHOT.jar --spring.profiles.active=local --spring.flyway.enabled=false
```

Deja esa terminal abierta. Para detener OSIRIS pulsa **Ctrl+C**. PostgreSQL
puede seguir en ejecución. Si el puerto está ocupado, comprueba si ya arrancaste
la aplicación en el IDE.

## Probar con Postman o Insomnia

**Comprobación inicial.** Con OSIRIS activo, importa este comando y pulsa **Send**.

```bash
curl --request GET 'http://127.0.0.1:8080/actuator/health'
```

Espera HTTP 200 y `"status": "UP"`. Si falla la conexión, revisa el puerto 8080.
Si obtienes HTTP 503, comprueba Docker y los valores de `.env`. Un error
`28P01` indica un fallo de autenticación. Para revisar el componente R2DBC
puedes añadir temporalmente `--management.endpoint.health.show-components=always`
a los argumentos de arranque local.

### Cómo importar y leer cada solicitud

- **[Postman](https://learning.postman.com/docs/getting-started/importing-and-exporting/importing-curl-commands/)**. Selecciona **Import**, pega un bloque completo desde `curl` y confirma la importación. Abre la petición y revisa **Body → raw → JSON**. También puedes pegar el comando en el campo de URL de una petición HTTP nueva.
- **[Insomnia](https://developer.konghq.com/insomnia/requests/)**. Abre una colección, pulsa **+**, elige **cURL**, pega el bloque y pulsa **Import**. Revisa el cuerpo **JSON** y pulsa **Send**.
- **Terminal**. Los bloques usan sintaxis Bash. En Windows puedes ejecutarlos en Git Bash. Las barras `\` al final de las líneas no son continuaciones de PowerShell. Para importar, copia el bloque directamente desde este README, sin ejecutarlo antes.

Todas las operaciones de negocio usan `POST /graphql` y `Content-Type: application/json`.
El cuerpo contiene `query`, que define la operación y los campos que quieres recibir,
y `variables`, que aporta los valores para `$id`, `$input` u otros argumentos.
Edita **solo los valores de `variables`** en el cuerpo importado. No necesitas enviar
credenciales de PostgreSQL. Si cambias el puerto de OSIRIS, actualiza la URL de cada petición.

Una `query` consulta datos. Una `mutation` puede cambiarlos. Revisa `data` y
`errors` incluso con HTTP 200. Para hacer una prueba de solo lectura, empieza por
el paso 3. Para probar el ciclo completo, ejecuta los pasos 1 a 7 en orden.
**Este recorrido guarda un incidente en tu base local.** Usa datos ficticios.
Si prefieres una base desechable, ejecuta las [pruebas automatizadas](#compilar-y-probar).

### 1. Crear un incidente

Envía una sola vez. Guarda el UUID de `data.createIncident.id` para los pasos siguientes. El estado inicial es `PENDING` y ambas fechas coinciden. Cada envío crea una fila distinta.

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"mutation Crear($input: CreateIncidentInput!) { createIncident(input: $input) { id service description status createdAt updatedAt } }","variables":{"input":{"service":"pagos-manual","description":"Tiempo de espera agotado en una prueba local"}}}'
```

### 2. Consultar por UUID

En el cuerpo JSON importado, sustituye `PEGA_AQUI_EL_UUID` por el ID del paso 1. Conserva las comillas. Repite esta sustitución en cada bloque que tenga `variables.id`. Debes recibir el mismo incidente.

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"query Consultar($id: ID!) { incident(id: $id) { id service description status createdAt updatedAt } }","variables":{"id":"PEGA_AQUI_EL_UUID"}}'
```

### 3. Filtrar y paginar

Devuelve como máximo cinco incidentes `PENDING`, del más reciente al más antiguo. Cambia `offset` a `5` para la página siguiente. Para ver todos los estados, usa `"status": null`. Un resultado `[]` es válido.

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"query Listar($status: IncidentStatus, $limit: Int, $offset: Int) { incidents(status: $status, limit: $limit, offset: $offset) { id service status createdAt } }","variables":{"status":"PENDING","limit":5,"offset":0}}'
```

### 4. Iniciar el análisis

Pasa de `PENDING` a `ANALYZING`. Para probar un error de estado, envía la misma solicitud otra vez **antes del paso 5**. Debe devolver `INVALID_TRANSITION`. Consulta el registro para comprobar que `updatedAt` no cambió.

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"mutation Iniciar($id: ID!) { startIncidentAnalysis(id: $id) { id status updatedAt } }","variables":{"id":"PEGA_AQUI_EL_UUID"}}'
```

### 5. Registrar un fallo

Pasa de `ANALYZING` a `FAILED`. Aquí `FAILED` en `data` significa que la operación tuvo éxito y el fallo quedó registrado.

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"mutation Fallar($id: ID!) { failIncidentAnalysis(id: $id) { id status updatedAt } }","variables":{"id":"PEGA_AQUI_EL_UUID"}}'
```

### 6. Reintentar

Solo se admite desde `FAILED`. El resultado debe ser `ANALYZING`. El reintento requiere una petición explícita.

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"mutation Reintentar($id: ID!) { retryIncidentAnalysis(id: $id) { id status updatedAt } }","variables":{"id":"PEGA_AQUI_EL_UUID"}}'
```

### 7. Completar

Pasa de `ANALYZING` a `COMPLETED`. Repite la consulta del paso 2 y confirma el estado final. Como `COMPLETED` es terminal, volver a ejecutar el paso 6 debe producir `INVALID_TRANSITION`. Para repetir el recorrido crea otro incidente.

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"mutation Completar($id: ID!) { completeIncidentAnalysis(id: $id) { id status updatedAt } }","variables":{"id":"PEGA_AQUI_EL_UUID"}}'
```

### Error de entrada

Espera `INVALID_INPUT` porque el servicio solo contiene espacios. También puedes probar el paso 2 con `"id": "abc"` o el paso 3 con `"limit": 101`.

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"mutation EntradaInvalida($input: CreateIncidentInput!) { createIncident(input: $input) { id } }","variables":{"input":{"service":"   ","description":"Prueba de validacion"}}}'
```

### Incidente inexistente

El UUID tiene formato válido. Si no está registrado, espera `data.incident: null` y el código `INCIDENT_NOT_FOUND`.

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"query Ausente($id: ID!) { incident(id: $id) { id status } }","variables":{"id":"00000000-0000-0000-0000-000000000000"}}'
```

### Alternativa en GraphiQL

En el perfil `local`, abre [GraphiQL](http://127.0.0.1:8080/graphiql) y ejecuta
`{ __typename }` para comprobar que responde `Query`. Para reutilizar un ejemplo,
pega el contenido de `query` en el editor y el objeto de `variables` en el panel
**Variables**. Pulsa ▶. El [esquema](src/main/resources/graphql/schema.graphqls)
describe las operaciones y campos disponibles.

### Interpretar las respuestas

| Mutación | Transición |
|---|---|
| `createIncident(input: CreateIncidentInput!)` | Nuevo → PENDING |
| `startIncidentAnalysis(id: ID!)` | PENDING → ANALYZING |
| `completeIncidentAnalysis(id: ID!)` | ANALYZING → COMPLETED |
| `failIncidentAnalysis(id: ID!)` | ANALYZING → FAILED |
| `retryIncidentAnalysis(id: ID!)` | FAILED → ANALYZING |

Estas mutaciones solo registran transiciones explícitas. El análisis automático
y la mensajería quedan pendientes. No hay mutación genérica de estado.

Los IDs usan UUID con guiones. Servicio y descripción requieren contenido.
El servicio admite hasta 120 caracteres. Las fechas son cadenas ISO 8601 UTC.
Sin estado se consultan todos los incidentes. La página predeterminada tiene
20 resultados y desplazamiento cero, también con valores nulos. El límite
admite 1 a 100 y el desplazamiento debe ser no negativo.

Revisa `errors[].extensions.code` aunque HTTP devuelva 200. Usa `traceId` para
correlacionar el fallo con los registros del servidor.

| Código | Significado |
|---|---|
| `INVALID_INPUT` | Documento o argumentos inválidos |
| `INCIDENT_NOT_FOUND` | ID inexistente. La consulta devuelve además `incident: null` |
| `INVALID_TRANSITION` | Operación incompatible con el estado actual |
| `INCIDENT_CONFLICT` | Conflicto de escritura. Volver a consultar antes de decidir otra acción |
| `PERSISTENCE_ERROR` | Fallo interno de acceso a datos |
| `INTERNAL_ERROR` | Fallo inesperado del servidor |

## Persistencia y migraciones

`DB_HOST`, `DB_PORT` y `DB_NAME` sustituyen a `DB_URL`. Spring construye las URL
`r2dbc:postgresql://` y `jdbc:postgresql://` para el mismo destino. La primera sirve
las solicitudes mediante R2DBC. La segunda se reserva para Flyway durante el arranque.
La inicialización SQL automática está desactivada. Ya no hay validación de esquema por ORM.

Flyway está desactivado por defecto. El indicador de salud comprueba conectividad,
pero el adaptador necesita [V1](src/main/resources/db/migration/V1__create_incidents.sql)
para operar. Antes de migrar, confirma servidor, puerto, permisos y autorización
para modificar la instancia. Comprueba que `SELECT current_database()` devuelve
`osiris_db` y que no hay una tabla `incidents` preexistente sin historial de Flyway.
Usa el siguiente comando únicamente en el destino autorizado.

```powershell
java -jar target/incident-intelligence-0.0.1-SNAPSHOT.jar --spring.flyway.enabled=true
```

Al arrancar, la estrategia de Flyway consulta la base real antes de invocar
`migrate()` y rechaza cualquier nombre distinto de `osiris_db`. El nombre por sí
solo no identifica el servidor. La opción afecta solo a esa ejecución.
Si se exige un rol de migración separado, configura `SPRING_FLYWAY_USER` y
`SPRING_FLYWAY_PASSWORD` únicamente en el entorno autorizado.

## Estructura

Bajo `com.osiris.incidentintelligence.incident`, los archivos `package-info.java`
delimitan `domain`, `application`, `infrastructure.graphql` e `infrastructure.persistence`.
La [arquitectura hexagonal](docs/ARCHITECTURE.md) se verifica con ArchUnit.
Consulta los [estándares de código](docs/CODING_STANDARDS.md) y la
[estrategia de pruebas](docs/TESTING_STRATEGY.md).
Consulta el [avance](docs/PROGRESS.md), la [especificación](docs/OSIRIS_AI_Incident_Intelligence_Proyecto.md)
y las [instrucciones de desarrollo](AGENTS.md).

## Skills incluidas
- `osiris-context`: identificar el alcance y encontrar referencias sin releer todo.
- `spring-graphql`: API schema-first y resolvers Spring.
- `database-engineering`: PostgreSQL, R2DBC y Flyway.
- `qa-efficient`: pruebas focalizadas y criterio de cierre.

Codex descubre skills del repositorio en `.agents/skills/<nombre>/SKILL.md`. Las skills son instrucciones de trabajo, no dependencias de Maven.
