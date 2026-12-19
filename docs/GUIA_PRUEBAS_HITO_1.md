# OSIRIS · Guía de pruebas locales del Hito 1

Arranca OSIRIS con **IntelliJ IDEA o PowerShell** y prueba la API desde **GraphiQL, Postman o Insomnia**. Necesitas Java 21, Docker Desktop y PostgreSQL configurado. Al terminar habrás probado las siete operaciones GraphQL, los errores más comunes y la persistencia tras reiniciar la aplicación.

**Si OSIRIS ya está activo**, abre [Actuator](http://127.0.0.1:8080/actuator/health). Si muestra `UP`, elige [Postman o Insomnia](#postman-o-insomnia) o pasa al [paso 3](#3-probar-graphiql-sin-escribir-datos). Para detenerlo, ve al [paso 8](#8-detener-osiris).

**Qué se modifica.** Los pasos 1 a 3 solo comprueban el entorno y consultan datos. Si necesitas compilar, Maven genera archivos en `target/`. Los pasos 4 a 6 guardan un incidente de prueba en la base local y cambian su estado. Usa datos ficticios. No hay borrado desde la API. V1 ya se aplicó en este equipo. Deja Flyway desactivado.

## 1. Preparar el entorno

Abre la terminal integrada de VS Code en la raíz donde están `pom.xml`, `mvnw.cmd` y `.env`. Si usas una ventana de PowerShell independiente, entra en el proyecto.

```powershell
Set-Location 'H:\proyectos\proyecto graphql\osiris-incident-intelligence'
Test-Path .\pom.xml
Test-Path .\.env
java -version
.\mvnw.cmd -v
```

Espera dos valores `True` y Java 21 tanto en Java como en Maven. El Wrapper se encarga de Maven.

Si PowerShell no reconoce Java, en este equipo puedes activar el JDK para la sesión actual. Repite el ajuste en cada terminal que necesite Maven.

```powershell
$env:JAVA_HOME = "$HOME\.jdks\corretto-21.0.12.1"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
java -version
.\mvnw.cmd -v
```

El archivo privado `.env` debe configurar `SPRING_PROFILES_ACTIVE=local`, `DB_HOST=127.0.0.1`, `DB_PORT=5433`, `DB_NAME=osiris_db`, `DB_USERNAME` y `DB_PASSWORD`. Spring lo carga desde la raíz. Si falta, consulta [la configuración del README](../README.md#arrancar-en-powershell). Evita imprimir el archivo o copiar sus credenciales en GraphiQL.

### Comprobar PostgreSQL

Abre Docker Desktop y espera a que el motor esté disponible.

```powershell
docker ps -a --filter "name=^/osiris-postgres$" --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"
```

Si el contenedor existe y aparece como `Exited`, arranca ese mismo contenedor.

```powershell
docker start osiris-postgres
```

Si ya aparece como `Up`, continúa directamente. Si no aparece, detente y revisa el contexto de Docker. No crees otro contenedor con el mismo nombre.

```powershell
docker port osiris-postgres 5432/tcp
docker exec osiris-postgres pg_isready -U osiris_app -d osiris_db
```

Espera `127.0.0.1:5433` y `accepting connections`. La segunda comprobación indica disponibilidad. Actuator y las consultas del paso 3 confirmarán el acceso desde OSIRIS.

## 2. Arrancar OSIRIS

### IntelliJ IDEA

1. Selecciona **File → Open**, elige la raíz del proyecto y acepta la importación Maven. Si el IDE no reconoce el módulo, abre `pom.xml` como proyecto Maven.
2. En **File → Project Structure → Project** selecciona un **JDK 21** como SDK del proyecto. En **Settings → Build, Execution, Deployment → Build Tools → Maven** selecciona el Maven Wrapper del proyecto. Recarga Maven desde la ventana **Maven** y espera a que resuelva las dependencias.
3. Abre [OsirisApplication.java](../src/main/java/com/osiris/incidentintelligence/OsirisApplication.java). Usa el triángulo verde junto a `main` y selecciona **Run 'OsirisApplication.main()'**. Si prefieres crear la configuración antes de iniciar, usa **Run → Edit Configurations → + → Application**.
4. En **Run → Edit Configurations** comprueba los valores siguientes. Si modificas la configuración, pulsa **Apply** y vuelve a ejecutar.

| Campo | Valor |
|---|---|
| Name | `OSIRIS local` |
| Main class | `com.osiris.incidentintelligence.OsirisApplication` |
| JRE / SDK | JDK 21 |
| Use classpath of module | Módulo Maven `incident-intelligence` o su módulo principal `main` |
| Working directory | `$PROJECT_DIR$` (carpeta con `pom.xml` y `.env`) |
| Program arguments | `--spring.profiles.active=local --spring.flyway.enabled=false` |
| Environment variables | Deja las credenciales en `.env`. Elimina valores `DB_*` antiguos que puedan sobrescribirlo. |

Una configuración Java **Application** es suficiente. Si el IDE creó una de tipo
**Spring Boot**, puedes conservarla con la misma clase y directorio. El proyecto
ya importa `.env`, así que no necesitas un plugin adicional.

En **Run** busca el perfil `local`, el inicio de Netty en 8080 y `Started OsirisApplication`.
Usa **Debug** para poner puntos de interrupción en el controlador y **Stop** (cuadrado
rojo) para detener solo OSIRIS. [Referencia de configuración de IntelliJ IDEA](https://www.jetbrains.com/help/idea/run-debug-configuration-application.html).

Si arrancaste desde el IDE, continúa con [Postman o Insomnia](#postman-o-insomnia) o el [paso 3](#3-probar-graphiql-sin-escribir-datos). Evita iniciar dos servidores en el mismo puerto.

### PowerShell

Usa **dos terminales**. Deja la primera para el servidor y usa la segunda para comprobaciones.

En la terminal 1 comprueba si el puerto está ocupado.

```powershell
Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue |
    Select-Object LocalAddress, LocalPort, OwningProcess
```

Si hay un proceso, prueba el paso 3 antes de arrancar otra instancia. Si el puerto está libre, ejecuta desde la raíz.

```powershell
.\mvnw.cmd package -DskipTests
java -jar .\target\incident-intelligence-0.0.1-SNAPSHOT.jar --spring.profiles.active=local --spring.flyway.enabled=false
```

Espera `BUILD SUCCESS` antes de ejecutar el segundo comando. Si ya tienes el JAR actualizado, basta con el segundo. La terminal queda ocupada mientras el servidor está activo. `-DskipTests` agiliza este arranque. El paso 9 ejecuta las pruebas.

En la terminal 2 verifica la salud del servidor.

```powershell
$base = 'http://127.0.0.1:8080'
(Invoke-RestMethod "$base/actuator/health").status
```

Debes obtener `UP`. Si aparece `DOWN` o HTTP 503, revisa Docker y el destino del `.env`. Una respuesta `UP` por sí sola no garantiza que exista la tabla `incidents`.

### Postman o Insomnia

Abre los desplegables **cURL para Postman o Insomnia** de los pasos 3 a 6. Elige un solo cliente por operación. Enviar dos veces una creación genera dos registros.

- **Postman** → **Import** → pega el comando completo → **Import**. Revisa **Body → raw → JSON**.
- **Insomnia** → abre una colección → **+ → cURL** → pega el comando → **Import**. Revisa **Body → JSON**.

Importa primero esta petición y pulsa **Send**. Espera HTTP 200 y `status: UP`.

```bash
curl --request GET 'http://127.0.0.1:8080/actuator/health'
```

Las operaciones GraphQL usan `POST /graphql`. El campo `query` define la operación y los campos de respuesta. Edita los datos en `variables`. Tras crear el incidente, copia `data.createIncident.id` y sustituye `PEGA_AQUI_EL_UUID` en cada petición. Conserva `$id` dentro de la consulta.

Para comenzar sin escribir, usa el listado del paso 3. Después sigue los pasos 4 a 6. Revisa `errors[0].extensions.code` incluso con HTTP 200. Para ejecutar los cURL desde una terminal usa Git Bash.

## 3. Probar GraphiQL sin escribir datos

1. Entra en [GraphiQL](http://127.0.0.1:8080/graphiql).
2. Pega **un bloque de operación a la vez** en el editor izquierdo. Sustituye el contenido anterior.
3. Pulsa el botón ▶ o **Ctrl + Enter**. Lee el panel de respuesta.
4. Cuando veas `$id`, abre **Variables** y pega allí el JSON indicado. No lo pegues en el editor de la operación.

### Consultar el incidente de referencia

```graphql
query Referencia {
  incident(id: "78d89637-ae3c-4c78-82b8-d9a0bd3fba6f") {
    id
    service
    description
    status
    createdAt
    updatedAt
  }
}
```

<details>
<summary>cURL para Postman o Insomnia</summary>

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"query Consultar($id: ID!) { incident(id: $id) { id service description status createdAt updatedAt } }","variables":{"id":"78d89637-ae3c-4c78-82b8-d9a0bd3fba6f"}}'
```

Para recuperar tu propio incidente después del paso 4, cambia `variables.id` por el UUID recibido.

</details>

El registro creado al validar el Hito 1 tenía servicio `osiris-hito1-check` y estado `ANALYZING`. Puede haber cambiado desde entonces. Resérvalo para consultas. Si no existe en tu entorno, crea uno propio en el siguiente paso.

### Listar incidentes

```graphql
query Listar {
  incidents(limit: 10, offset: 0) {
    id
    service
    status
    createdAt
  }
}
```

<details>
<summary>cURL para Postman o Insomnia</summary>

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"query Listar($status: IncidentStatus, $limit: Int, $offset: Int) { incidents(status: $status, limit: $limit, offset: $offset) { id service status createdAt } }","variables":{"status":null,"limit":10,"offset":0}}'
```

Para filtrar, cambia `null` por `"FAILED"` y ajusta `offset` para avanzar.

</details>

Los más recientes aparecen primero. Sin argumentos, el límite es 20 y el desplazamiento es 0. Un resultado `[]` es válido.

### Alternativa desde PowerShell

Puedes consultar el mismo endpoint sin GraphiQL. Usa `POST /graphql` para la API.

```powershell
$body = @{ query = '{ incidents(limit: 5) { id service status } }' } | ConvertTo-Json
$resultado = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8080/graphql' -ContentType 'application/json' -Body $body
$resultado | ConvertTo-Json -Depth 8
```

## 4. Crear tu propio incidente

Ejecuta esta mutación **una sola vez**. Cada ejecución correcta crea otra fila con un UUID distinto.

```graphql
mutation Crear {
  createIncident(input: {
    service: "prueba-manual-pagos"
    description: "Tiempo de espera agotado en una prueba local"
  }) {
    id
    service
    description
    status
    createdAt
    updatedAt
  }
}
```

<details>
<summary>cURL para Postman o Insomnia</summary>

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"mutation Crear($input: CreateIncidentInput!) { createIncident(input: $input) { id service description status createdAt updatedAt } }","variables":{"input":{"service":"pagos-manual","description":"Tiempo de espera agotado en una prueba local"}}}'
```

</details>

Comprueba que `status` sea `PENDING` y que las dos fechas coincidan. Copia el valor de `data.createIncident.id` y guárdalo también fuera del navegador para repetir la consulta tras reiniciar.

En **Variables**, reemplaza el texto entre comillas por el UUID que acabas de recibir. Mantén este JSON durante los pasos 4 a 6.

```json
{
  "id": "PEGA-AQUI-TU-UUID"
}
```

```graphql
query Consultar($id: ID!) {
  incident(id: $id) {
    id
    service
    status
    createdAt
    updatedAt
  }
}
```

Debes recuperar el mismo ID, servicio y estado. Si recibes `INVALID_INPUT`, comprueba que sustituiste el marcador y conservaste los guiones del UUID.

## 5. Recorrer la máquina de estados

Usa exclusivamente el ID creado en el paso 4. Las operaciones registran estados manualmente. En este hito no se ejecuta un analizador automático.

| Orden | Operación | Estado esperado | Versión en PostgreSQL |
|---|---|---|---:|
| 0 | Crear | PENDING | 0 |
| 1 | Iniciar | ANALYZING | 1 |
| 2 | Marcar fallo | FAILED | 2 |
| 3 | Reintentar | ANALYZING | 3 |
| 4 | Completar | COMPLETED | 4 |

### 5.1. Iniciar

```graphql
mutation Iniciar($id: ID!) {
  startIncidentAnalysis(id: $id) { id status updatedAt }
}
```

<details>
<summary>cURL para Postman o Insomnia</summary>

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"mutation Iniciar($id: ID!) { startIncidentAnalysis(id: $id) { id status updatedAt } }","variables":{"id":"PEGA_AQUI_EL_UUID"}}'
```

</details>

**Prueba de error opcional.** Repite ahora la misma mutación. Debe devolver `INVALID_TRANSITION` porque el incidente ya está en análisis. Ejecuta `Consultar` del paso 4 y compara `status` y `updatedAt` con la primera respuesta. Ambos deben mantenerse.

### 5.2. Registrar un fallo

```graphql
mutation MarcarFallo($id: ID!) {
  failIncidentAnalysis(id: $id) { id status updatedAt }
}
```

<details>
<summary>cURL para Postman o Insomnia</summary>

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"mutation Fallar($id: ID!) { failIncidentAnalysis(id: $id) { id status updatedAt } }","variables":{"id":"PEGA_AQUI_EL_UUID"}}'
```

</details>

Aquí `FAILED` es el resultado correcto de una operación exitosa. Comprueba que el incidente aparezca entre los fallidos.

```graphql
query Filtrar {
  incidents(status: FAILED, limit: 10, offset: 0) { id service status }
}
```

Para probar páginas, usa `limit: 1` y compara `offset: 0` con `offset: 1`. Si solo hay un incidente fallido, la segunda página será `[]`.

### 5.3. Reintentar explícitamente

```graphql
mutation Reintentar($id: ID!) {
  retryIncidentAnalysis(id: $id) { id status updatedAt }
}
```

<details>
<summary>cURL para Postman o Insomnia</summary>

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"mutation Reintentar($id: ID!) { retryIncidentAnalysis(id: $id) { id status updatedAt } }","variables":{"id":"PEGA_AQUI_EL_UUID"}}'
```

</details>

El estado debe volver a `ANALYZING`. El reintento solo se admite desde `FAILED`.

### 5.4. Completar

```graphql
mutation Completar($id: ID!) {
  completeIncidentAnalysis(id: $id) { id status createdAt updatedAt }
}
```

<details>
<summary>cURL para Postman o Insomnia</summary>

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"mutation Completar($id: ID!) { completeIncidentAnalysis(id: $id) { id status updatedAt } }","variables":{"id":"PEGA_AQUI_EL_UUID"}}'
```

</details>

Espera `COMPLETED`. La fecha de creación debe coincidir con la original. Intenta `Reintentar` otra vez. El error esperado es `INVALID_TRANSITION` porque `COMPLETED` es terminal. Para repetir todo el recorrido, crea otro incidente.

## 6. Provocar errores controlados

Una petición GraphQL puede responder **HTTP 200 y contener errores**. Revisa `errors[0].extensions.code` y guarda `traceId` para investigar. Ejecuta cada ejemplo por separado. Estas solicitudes deben fallar antes de escribir datos.

### UUID mal formado

```graphql
query IdInvalido {
  incident(id: "abc") { id }
}
```

Espera `INVALID_INPUT`.

### UUID válido que no existe

```graphql
query Ausente {
  incident(id: "00000000-0000-0000-0000-000000000000") { id }
}
```

<details>
<summary>cURL para Postman o Insomnia</summary>

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"query Ausente($id: ID!) { incident(id: $id) { id status } }","variables":{"id":"00000000-0000-0000-0000-000000000000"}}'
```

</details>

Espera `INCIDENT_NOT_FOUND` y `data.incident: null` si ese UUID no está registrado.

### Servicio o descripción vacíos

```graphql
mutation EntradaInvalida {
  createIncident(input: {service: "   ", description: "Prueba"}) { id }
}
```

<details>
<summary>cURL para Postman o Insomnia</summary>

```bash
curl --request POST 'http://127.0.0.1:8080/graphql' \
  --header 'Content-Type: application/json' \
  --data-raw '{"query":"mutation EntradaInvalida($input: CreateIncidentInput!) { createIncident(input: $input) { id } }","variables":{"input":{"service":"   ","description":"Prueba de validacion"}}}'
```

</details>

Espera `INVALID_INPUT`. Para probar la descripción, sustituye el objeto por `{service: "pagos", description: ""}`. El servicio admite hasta 120 caracteres.

### Paginación o estado inválidos

```graphql
query FueraDeRango {
  incidents(limit: 101, offset: 0) { id }
}
```

Espera `INVALID_INPUT`. Prueba también `limit: 0`, `offset: -1` o `status: QUEUED` por separado. En este último caso GraphiQL puede señalar el error antes de enviarlo. Los estados admitidos son `PENDING`, `ANALYZING`, `FAILED` y `COMPLETED`.

### Conflictos de versión y errores internos

Usa estas pruebas automatizadas para provocar `INCIDENT_CONFLICT` y `PERSISTENCE_ERROR` sin alterar datos locales ni interrumpir PostgreSQL.

```powershell
.\mvnw.cmd "-Dtest=IncidentGraphQlTests#mapsConcurrentUpdateConflict+hidesPersistenceDetails" test
```

Se espera que ambas pruebas pasen. Simulan los errores del puerto de persistencia y verifican la respuesta de la API. La carrera entre dos escrituras reales se prueba con PostgreSQL aislado en el paso 9. Repetir una mutación de forma secuencial normalmente produce una transición inválida, no un conflicto concurrente.

## 7. Comprobar PostgreSQL directamente

Paso opcional de solo lectura. Conéctate desde tu cliente SQL habitual a `127.0.0.1:5433`, base `osiris_db`, con el rol de aplicación. Comprueba el destino antes de consultar.

```sql
SELECT current_database(), current_user;

SELECT version, script, success
FROM public.flyway_schema_history
WHERE version = '1';
```

Debe aparecer `V1__create_incidents.sql` con `success = true`. Para inspeccionar tu fila, sustituye el marcador por el mismo UUID del paso 4.

```sql
SELECT id, service, status, version, created_at, updated_at
FROM public.incidents
WHERE id = 'PEGA-AQUI-TU-UUID'::uuid;
```

Tras el recorrido completo se espera `COMPLETED` y versión `4`. La API omite deliberadamente la versión. Las fechas pueden mostrarse en otra zona horaria en el cliente SQL.

## 8. Detener OSIRIS

- **Si lo arrancaste en una terminal**, vuelve a esa terminal y pulsa **Ctrl + C** una vez. Espera a que vuelva el prompt.
- **Si lo arrancaste desde el IDE**, pulsa el botón rojo **Stop** de esa ejecución.
- **Si quedó en segundo plano**, identifica primero el proceso que escucha en 8080. No reutilices un PID de una sesión anterior.

```powershell
$listener = Get-NetTCPConnection -LocalAddress 127.0.0.1 -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue
if ($listener) {
    $app = Get-CimInstance Win32_Process -Filter "ProcessId = $($listener.OwningProcess)"
    $app | Select-Object ProcessId, Name
    if ($app.Name -eq 'java.exe' -and $app.CommandLine -match 'osiris\.jar|incident-intelligence-[\w.-]+\.jar|com\.osiris\.incidentintelligence\.OsirisApplication') {
        Stop-Process -Id $app.ProcessId -Confirm
    } else {
        Write-Warning 'No se identificó OSIRIS. No se detuvo ningún proceso.'
    }
}
```

La última opción fuerza la parada después de pedir confirmación. Úsala solo si reconoces esa ejecución y no hay solicitudes en curso. No cierres todos los procesos Java.

Comprueba que el puerto quedó libre.

```powershell
Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue
```

Si no hay salida, ya no hay un servidor escuchando en ese puerto. PostgreSQL puede seguir encendido. Para verificar la persistencia, repite el paso 2 y la consulta del paso 4 con el **mismo UUID**. El estado guardado debe conservarse.

## 9. Ejecutar las pruebas automatizadas

En IntelliJ usa el triángulo verde junto a una prueba o abre **Maven → Execute Maven Goal** y escribe `verify` o `-Pintegration verify`. La segunda opción necesita Docker.

En PowerShell ejecuta desde la raíz. Para empaquetar en Windows conviene detener primero cualquier proceso que esté usando el JAR de `target`.

| Objetivo | Comando PowerShell |
|---|---|
| Dominio y aplicación | `.\mvnw.cmd "-Dtest=IncidentTests,IncidentServiceTests" test` |
| Arquitectura | `.\mvnw.cmd "-Dtest=ArchitectureTests" test` |
| Controlador y API | `.\mvnw.cmd "-Dtest=IncidentGraphQlControllerTests,IncidentGraphQlTests" test` |
| Suite rápida completa | `.\mvnw.cmd verify` |
| Suite rápida e integración con Docker | `.\mvnw.cmd -Pintegration verify` |

El último comando crea bases efímeras con Testcontainers. Las pruebas incluyen migración V1, escrituras concurrentes y la API sobre HTTP real. No necesitan que el servidor local esté activo.

Como referencia, el cierre del Hito 1 registró **83 pruebas rápidas y 11 de integración**. Busca `BUILD SUCCESS` y revisa los informes en `target/surefire-reports/` y `target/failsafe-reports/`. No sumes dos veces las rápidas si ejecutas ambos comandos.

## 10. Resolver problemas frecuentes

| Síntoma | Comprobación |
|---|---|
| `java` no se reconoce | Ajusta `JAVA_HOME` y `Path` en la terminal actual según el paso 1. |
| Puerto 8080 ocupado | Comprueba si OSIRIS ya está activo. Si pertenece a otra aplicación, no la detengas. |
| GraphiQL devuelve 404 | Revisa el perfil `local` y la ruta `/graphiql`. |
| El navegador falla al abrir `/graphql` | Usa GraphiQL o una solicitud HTTP POST con cuerpo JSON. |
| HTTP 503 o `DOWN` | Comprueba el contenedor, el puerto publicado y la configuración privada. |
| `28P01` | Falló la autenticación. Revisa el rol y la contraseña sin exponerlos ni reinicializar PostgreSQL. |
| `PERSISTENCE_ERROR` con salud `UP` | Verifica el destino, V1 y la tabla con las consultas del paso 7. Si falta algo, detente antes de migrar. |
| `INVALID_TRANSITION` | Consulta primero el estado. Un incidente completado no admite nuevas transiciones. |
| `INCIDENT_CONFLICT` | Recupera el incidente y decide si la operación aún corresponde. No repitas escrituras a ciegas. |

Consulta también el [esquema vigente](../src/main/resources/graphql/schema.graphqls), la [estrategia de pruebas](TESTING_STRATEGY.md) y el [registro de validación](PROGRESS.md).
