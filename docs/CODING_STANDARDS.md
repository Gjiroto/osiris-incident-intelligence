# Estándares de código

## Diseño y legibilidad

- Usar nombres Java en inglés coherentes con el vocabulario de la funcionalidad.
  Nombrar los casos de uso con verbos y los conceptos del dominio con sustantivos.
- Dar a cada tipo una razón clara para cambiar. Mantener métodos pequeños, con un
  nivel de abstracción y una responsabilidad reconocible.
- Preferir composición e inyección por constructor. Hacer explícitas las dependencias
  obligatorias y conservarlas en campos finales.
- Extraer una interfaz cuando represente un puerto o una abstracción útil. Mantener
  contratos pequeños para cada consumidor. Toda implementación debe respetar la
  cardinalidad, los errores y las garantías del contrato.
- Eliminar duplicación de una misma regla. Evitar jerarquías anticipadas, clases
  genéricas de utilidades y abstracciones creadas solo por similitud de código.

## Dominio y adaptadores

Modelar identidad cuando sea relevante. Usar objetos de valor inmutables para
conceptos con semántica propia. Proteger invariantes al crear o modificar un objeto.
Evitar estados inválidos y expresar los fallos de negocio con tipos del dominio.

Separar validación de formato, reglas de negocio y restricciones de base de datos.
Los adaptadores traducen entre representaciones. Los controladores delegan en
puertos de entrada. Mantener DTOs y modelos R2DBC dentro de sus adaptadores.
Seguir las [reglas de paquetes](ARCHITECTURE.md).

## Reactividad

- Usar `Mono<T>` para cero o un elemento, `Mono<Void>` para finalización y
  `Flux<T>` para secuencias. Definir cuándo corresponde ausencia y cuándo error.
- Transformar con `map` y componer operaciones asíncronas con `flatMap`. Preservar
  el orden cuando sea parte del contrato y limitar concurrencia y tamaño de página.
- Devolver la cadena a Spring. Evitar `block()`, `subscribe()` manual, esperas
  síncronas y E/S bloqueante en el event loop. No ocultar errores con resultados vacíos.
- Usar R2DBC para solicitudes. Aplicar transacciones reactivas cuando haya una
  garantía de atomicidad. JDBC queda reservado para Flyway al arrancar.

Antes de entregar, revisar que los cambios respeten el alcance, protejan credenciales
y tengan pruebas de comportamiento según la [estrategia](TESTING_STRATEGY.md).
