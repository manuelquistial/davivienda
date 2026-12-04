# Uso de Inteligencia Artificial

## 1. Herramientas utilizadas

- **Cursor (Composer / Agent)**: diseño de arquitectura, generación de esqueleto hexagonal Spring Boot, frontend React, Docker y documentación.
- Sin Copilot ni ChatGPT web como fuente principal de este repositorio.

## 2. Casos de uso de IA

| Etapa | Uso de IA |
|-------|-----------|
| Arquitectura | Comparación NestJS vs Spring Boot, FTS vs Elasticsearch, SSE vs WebSocket; redacción de `architecture.md` |
| Backend | Generación de packages hexagonal, adapters JPA/JDBC FTS, AMQP, `SseEmitter`, extractores |
| Frontend | SPA React + Vite con upload, search, viewer y `EventSource` |
| Infra | `docker-compose`, Dockerfiles, Flyway |
| Tests | Unitarios de dominio y extractor de texto |
| Docs | `README.md`, `ia.md`, justificación de decisiones |

## 3. Prompts clave (ejemplos y refinamiento)

1. **Inicial:** “Analiza la prueba técnica del buscador/visor y propone la mejor arquitectura argumentando cada decisión.”
2. **Refinado:** “Descarta NestJS; elige Java con Spring Boot y actualiza `architecture.md`.”
3. **Implementación:** “Implementa el sistema completo según la arquitectura Spring Boot + PostgreSQL FTS + RabbitMQ + SSE + React.”

Los prompts se refinaron para exigir **alternativas descartadas**, no solo la opción elegida, y para fijar el stack bancario (Spring) sin perder los requisitos del enunciado (sin `LIKE`, sin polling, 202 asíncrono).

## 4. Validación humana

- Se revisó que la búsqueda use **`tsvector` / GIN / `websearch_to_tsquery`**, nunca `LIKE`.
- Se verificó el flujo **upload → 202 PROCESANDO → cola AMQP → indexación → SSE**.
- Se ajustó a mano la separación hexagonal (domain libre de Spring) y la justificación vs NestJS/Quarkus.
- Se validó estructura de entrega del enunciado (`backend/`, `frontend/`, `docs/`, `docker-compose.yml`).
- Tests unitarios y build Maven/npm se usan como control objetivo de los fragmentos generados.
