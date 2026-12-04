# Uso de Inteligencia Artificial

## Herramientas
- Cursor (Agent / Composer) para arquitectura, código, Docker y documentación.

## Casos de uso
Arquitectura y ADRs, backend hexagonal Spring, frontend React, Compose, tests, docs.

## Validación humana
- FTS con `tsvector`/GIN (sin `LIKE`)
- Flujo `202` → AMQP → SSE
- afterCommit para evitar carrera upload/worker
- UI de producto (sin jerga del enunciado)
- Tests `mvn test` / smoke Compose
