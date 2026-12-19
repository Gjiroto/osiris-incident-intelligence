# Estrategia de pruebas

Vincular cada prueba a un comportamiento o una frontera. Para el Hito 1,
usar QA-01 a QA-04 de la sección 14 de la especificación. Separar las pruebas
que requieren servicios externos de las que se ejecutan en cualquier equipo con JDK 21.

| Nivel | Qué comprobar | Entorno |
|---|---|---|
| Dominio | Invariantes, límites, igualdad de objetos de valor y errores | JUnit sin Spring |
| Aplicación | Orquestación, ausencia, errores y efectos observables en puertos de salida | Dobles de puertos sin red. Usar StepVerifier para señales reactivas |
| Arquitectura | Dependencias, ciclos y contratos de adaptadores | ArchUnit sobre bytecode de producción |
| Contexto | WebFlux, configuración R2DBC y perfiles | Spring Boot con perfil test y sin conexión externa |
| GraphQL | Esquema, datos, errores y validación de entrada | WebTestClient con contexto local de prueba. Dobles de puertos para pruebas rápidas |
| Persistencia | Migraciones, consultas, mapeo, restricciones, paginación y rollback | PostgreSQL 17 aislado con Flyway y R2DBC |
| GraphQL de extremo a extremo | Operación HTTP y resultado persistido | Perfil de integración con PostgreSQL aislado |

## Suite rápida disponible

Desde la raíz, ejecutar la prueba más cercana al cambio y luego verificar el proyecto.

```powershell
.\mvnw.cmd "-Dtest=ArchitectureTests" test
.\mvnw.cmd "-Dtest=IncidentServiceTests" test
.\mvnw.cmd "-Dtest=IncidentGraphQlControllerTests,IncidentGraphQlTests,ArchitectureTests" test
.\mvnw.cmd "-Dtest=OsirisApplicationTests,LocalGraphQlTests" test
.\mvnw.cmd clean verify
```

En Linux y macOS sustituir `.\mvnw.cmd` por `sh mvnw`. Los informes quedan en
`target/surefire-reports/`. El arranque comprueba la fábrica R2DBC sin abrir
conexiones. Las pruebas GraphQL usan Mockito para aislar el controlador y
HttpGraphQlTester con el puerto de persistencia simulado para verificar el
esquema, las validaciones, el mapeo y los errores, incluido el conflicto.

Las reglas de dominio, aplicación y ambos adaptadores exigen selecciones
no vacías. ArchUnit restringe las dependencias de los controladores y excluye
el puerto de salida del adaptador GraphQL. La suite rápida por
sí sola no acredita operaciones de negocio ni conectividad TCP.

## Integración PostgreSQL desde el Hito 1C

Ejecutar `.\mvnw.cmd -Pintegration clean verify` con Docker disponible. Surefire
ejecuta `*Tests` y Failsafe ejecuta `*IT` en el perfil Maven `integration`.
El perfil falla si faltan las pruebas externas. Los informes de integración
quedan en `target/failsafe-reports/`.

1. Testcontainers inicia PostgreSQL 17.12 con su propia base `osiris_db` y una
   contraseña aleatoria. Las propiedades dinámicas de R2DBC y Flyway usan el
   mismo destino efímero y sustituyen la configuración local.
2. La estrategia de arranque valida la base por JDBC antes de migrar. R2DBC
   comprueba el historial de V1, las restricciones y las operaciones del puerto.
3. StepVerifier comprueba las señales. Dos lecturas de la misma versión compiten
   por actualizar. Se verifica un éxito, un conflicto, la fecha ganadora y un
   único incremento de versión. Cada prueba de persistencia tiene un límite de 20 segundos.
4. `IncidentGraphQlIT` arranca WebFlux en un puerto aleatorio. Envía operaciones
   HTTP reales, comprueba el ciclo con reintento, el estado terminal y las páginas
   filtradas. Una consulta independiente por R2DBC confirma el estado y la versión.
   Cada prueba HTTP tiene un límite de 30 segundos.
5. Testcontainers descarta sus recursos. El contenedor de desarrollo no participa.

Informar comandos, resultados y omisiones. Si falta infraestructura, registrar
la limitación y separar ese resultado del de la suite rápida.
