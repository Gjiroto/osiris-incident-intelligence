---
name: qa-efficient
description: Diseña, ejecuta e informa pruebas concisas de OSIRIS según el cambio realizado. Usar al agregar funcionalidad, corregir fallos y cerrar hitos.
---

# QA eficiente — OSIRIS
1. Vincula cada cambio a un criterio de aceptación de la sección 14 o del hito correspondiente.
2. Selecciona pruebas focalizadas según `docs/TESTING_STRATEGY.md`. Incluye ArchitectureTests al modificar paquetes o dependencias.
3. Si hay cambios transversales o cierre de hito, ejecuta pruebas de integración y suite completa cuando sea viable.
4. Prioriza casos negativos: datos inválidos, incidente inexistente, estado incorrecto y fallos de infraestructura.
5. Nunca silencies fallos ni afirmes ejecuciones que no ocurrieron.
6. Reduce logs verbosos en el informe final; incluye comando, resultado y breve causa de los fallos.
7. Para cambios del stack verifica WebFlux, la ConnectionFactory R2DBC y el estado r2dbc de Actuator con PostgreSQL. Distingue el arranque sin red de una comprobación real. Prueba Flyway solo en un destino autorizado.
8. Actualiza `docs/PROGRESS.md` cuando se comprueben los criterios de cierre.
