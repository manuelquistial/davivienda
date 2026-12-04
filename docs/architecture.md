# Arquitectura — Buscador y Visor de Documentos Técnicos

Documento de decisiones de arquitectura (ADR-style). Cada elección incluye: **contexto**, **decisión**, **por qué**, **alternativas descartadas** y **trade-offs**.

**Stack backend fijado:** Java + **Spring Boot 3** (Java 21).

---

## 1. Visión general

Sistema web para **cargar**, **procesar de forma asíncrona**, **indexar**, **buscar** (full-text ≤ 1 s, sin `LIKE`) y **visualizar** documentos técnicos (TXT, PDF, Markdown), con **notificación en tiempo real** cuando el estado pasa a `INDEXADO` o `ERROR`.

Principio rector: **alineación con un stack enterprise bancario (Spring)** cumpliendo SLAs y restricciones de la prueba, con diseño Senior (hexagonal, asincronía real, FTS indexado y camino de escalado explícito).

```mermaid
flowchart LR
  subgraph FE["Frontend — React + Vite"]
    UI[Upload / Search / Viewer]
    SSEClient[EventSource SSE]
  end

  subgraph BE["Backend — Spring Boot 3"]
    API[REST Controllers]
    Worker[AMQP Listener / Worker]
    Hub[SseEmitter Hub]
  end

  subgraph Data["Persistencia, cola e índice"]
    PG[(PostgreSQL<br/>sistema de registro + FTS)]
    RQ[(RabbitMQ)]
    FS[(Object storage local<br/>volumen Docker)]
  end

  UI -->|multipart upload| API
  UI -->|GET search / detail| API
  API -->|publica IndexDocumentJob| RQ
  API -->|persiste PROCESANDO| PG
  API -->|guarda archivo| FS
  RQ -->|consume job| Worker
  Worker -->|extrae texto| FS
  Worker -->|actualiza + indexa FTS| PG
  Worker -->|emite evento| Hub
  Hub -->|document.status| SSEClient
  SSEClient --> UI
```

### Flujo asíncrono de carga e indexación

```mermaid
sequenceDiagram
  participant U as Usuario
  participant FE as Frontend
  participant API as Spring Boot API
  participant Q as RabbitMQ
  participant W as Worker Listener
  participant PG as PostgreSQL
  participant SSE as SseEmitter Hub

  U->>FE: Sube archivo + metadatos
  FE->>API: POST /documents (multipart)
  API->>PG: INSERT status=PROCESANDO
  API->>Q: Publica IndexDocumentJob
  API-->>FE: 202 { id, status: PROCESANDO }
  FE->>SSE: GET /documents/events (EventSource)

  Q->>W: Consume mensaje
  W->>PG: Lee documento + path
  W->>W: Extrae texto (PDF/MD/TXT)
  alt OK
    W->>PG: UPDATE content + tsvector + status=INDEXADO
    W->>SSE: emit document.status INDEXADO
  else Error
    W->>PG: UPDATE status=ERROR + message
    W->>SSE: emit document.status ERROR
  end
  SSE-->>FE: event document.status
  FE->>U: Toast / badge reactivo
```

---

## 2. Estilo arquitectónico

### Decisión: **Hexagonal (Ports & Adapters) sobre Spring Boot**

| Capa | Responsabilidad | En Spring |
|------|-----------------|-----------|
| **Domain** | Entidad `Document`, estados (`PROCESANDO` \| `INDEXADO` \| `ERROR`), reglas de formato/tamaño | POJOs / records, sin anotaciones de framework |
| **Application** | Casos de uso: `UploadDocument`, `SearchDocuments`, `GetDocument`, `ProcessDocument` | `@Service` de aplicación (orquestación) |
| **Ports** | `DocumentRepository`, `SearchPort`, `FileStoragePort`, `TextExtractorPort`, `DocumentEventsPort`, `JobPublisherPort` | Interfaces Java |
| **Adapters in** | REST, SSE | `@RestController`, `SseEmitter` |
| **Adapters out** | JPA/JDBC + PostgreSQL FTS, disco local, Apache PDFBox, AMQP, hub SSE | `@Repository`, `@Component`, `RabbitTemplate` |

### Por qué hexagonal y no otra

| Alternativa | Por qué se descarta |
|-------------|---------------------|
| **Layered clásica Spring (Controller → Service → Repository)** | Es el default de muchos tutoriales; acopla búsqueda, storage y realtime al `@Service`. Más débil al explicar “cómo cambio el motor de búsqueda”. |
| **Clean Architecture “pura” (muchas capas)** | Correcta; en 1 día añade mappers y use-cases excesivos sin beneficio frente a hexagonal modular. |
| **DDD completo (varios bounded contexts)** | Un solo BC: `Documents`. Multi-BC sería over-engineering. |
| **Microservicios** | No cabe en el tiempo ni en un `docker-compose` de demo. |

**Por qué sí hexagonal + Spring:** Spring ya aporta DI; los *ports* evitan que JPA/AMQP/SSE filtren al dominio. En sustentación: “el caso de uso no conoce PostgreSQL ni RabbitMQ”.

---

## 3. Stack — decisiones una a una

### 3.1 Backend: **Java 21 + Spring Boot 3**

**Por qué Spring Boot (y no NestJS / Quarkus / Express)**

- Alineación con el ecosistema típico de **banca / Davivienda**: Spring, JPA, AMQP, seguridad corporativa.
- Ecosistema maduro para exactamente este problema: `multipart`, validación Bean Validation, `SseEmitter`, Spring AMQP, transacciones, Actuator.
- Java 21: virtual threads opcionales para I/O; records y pattern matching para DTOs limpios.
- Sustentación más creíble si el evaluador espera backend enterprise Java.

| Alternativa | Motivo de descarte |
|-------------|-------------------|
| **NestJS / Express** | Excelente DX Full Stack TS; se descarta porque la prioridad explícita es **Java + Spring Boot**. |
| **Quarkus** | Arranque más liviano y nativo; válido, pero Spring Boot tiene más adopción en banca y más material de referencia para el evaluador. |
| **FastAPI** | Rápido de entregar; fuera del stack elegido (Java). |
| **Spring MVC “anémico” sin ports** | Cumple features, pero no demuestra diseño Senior defendible. |

**Módulos Spring previstos:** Web, Validation, Data JPA, AMQP, Actuator. OpenAPI con **springdoc-openapi** para contrato consumible por el frontend.

---

### 3.2 Frontend: **React + Vite + TypeScript**

**Por qué React + Vite (sigue igual)**

- SPA de herramientas: upload, search, viewer — sin necesidad de SSR.
- El enunciado permite React; no obliga a unificar lenguaje con el backend.
- Contratos vía **OpenAPI** (codegen opcional) en lugar de `packages/shared` TS acoplado al backend Java.

| Alternativa | Motivo de descarte |
|-------------|-------------------|
| **Next.js** | SSR no aporta al problema. |
| **Angular** | Válido y enterprise; más verboso para 1 día frente a React + Vite. |

**UI mínima:** React Query, `EventSource` (SSE), `react-markdown` + texto plano; PDF como texto extraído (HU-03) + descarga del original.

---

### 3.3 API: **REST + SSE** (no GraphQL)

**Por qué REST**

- Multipart idiomático (`POST /api/documents`).
- Superficie pequeña; demo con curl/Postman / Swagger UI (springdoc).
- SSE nativo en Spring MVC: `SseEmitter` / `ResponseBodyEmitter`.

| Alternativa | Motivo de descarte |
|-------------|-------------------|
| **GraphQL (incl. Spring GraphQL)** | Overkill para 4–5 operaciones; multipart + subscriptions complican la entrega. |
| **WebFlux reactivo de punta a punta** | Potente; innecesario si el cuello es I/O de archivos y SQL, no un pipeline reactivo masivo. MVC + worker AMQP es más simple de sustentar. |

---

### 3.4 Persistencia + búsqueda: **PostgreSQL + Full-Text Search (`tsvector` + GIN)**

**Modelo**

- Tabla `documents`: metadatos, `status`, `error_message`, `storage_path`, `content_text`, `search_vector tsvector`, timestamps.
- Índice **GIN** sobre `search_vector`.
- Búsqueda con `websearch_to_tsquery` / `plainto_tsquery`, `ts_rank`, `ts_headline`, paginación.
- En Spring: **consultas nativas** (JDBC/`@Query(nativeQuery=true)`) para FTS — no Criteria con `LIKE`.

**Por qué**

1. `LIKE` está **prohibido**; PG FTS está **aceptado** en el enunciado.
2. GIN cumple 400 ms–1 s en volúmenes de demo.
3. Un solo datastore estable para la demo.
4. Encaja con el estándar SQL corporativo.

| Alternativa | Por qué no (ahora) | Cuándo sí |
|-------------|--------------------|-----------|
| **Elasticsearch / OpenSearch** | Ops + sync dual en 1 día. | Corpus masivo, relevancy avanzada. Spring Data Elasticsearch como adapter futuro. |
| **Meilisearch** | Segundo proceso y sync. | UX tipo instant-search. |
| **Hibernate Search / Lucene embebido** | Acopla índice al ciclo de vida de la app; ops de índice menos claras que PG o ES. | Apps monolito con búsqueda local. |
| **`LIKE`** | Prohibido y no escala. | Nunca. |

**SLA:** indexación en el worker (no en el GET de search); `ts_headline` acotado; page size bajo; métrica de latencia (filtro/interceptor + Actuator/Micrometer).

**Escalado:** nuevo adapter `SearchPort` → OpenSearch; el dominio no cambia.

---

### 3.5 Cola / procesamiento asíncrono: **RabbitMQ + Spring AMQP**

**Por qué RabbitMQ (y no BullMQ/Redis como broker principal)**

- Idiomático en **Spring enterprise**: `RabbitTemplate`, `@RabbitListener`, ACK/NACK, DLQ, reintentos.
- Desacopla API del worker: el `POST` solo persiste + publica y responde **202**.
- Mensajes durables → mejor historia de resiliencia que `@Async` en memoria.
- Concurrencia configurable en el listener → tema fuerte de sustentación.

| Alternativa | Motivo de descarte |
|-------------|-------------------|
| **Procesar en el request HTTP** | Viola respuesta inmediata (HU-01). |
| **`@Async` / ApplicationEvent in-process** | Válido para spike; no sobrevive reinicios ni escala a varios workers con la misma claridad. |
| **Kafka** | Correcto a gran escala; exceso para la prueba. |
| **Redis como cola (listas/streams)** | Factible; se prefiere AMQP por semántica de mensajería y encaje Spring/banca. Redis queda reservado solo si hace falta pub/sub SSE multi-instancia. |

Cola tipica: `documents.index.q` + exchange; DLQ `documents.index.dlq` para errores permanentes tras N reintentos.

---

### 3.6 Tiempo real: **SSE con `SseEmitter`**

**Por qué SSE**

- Push **unidireccional** `INDEXADO` | `ERROR`.
- `EventSource` en el browser con reconexión automática.
- En Spring MVC: `SseEmitter` por suscriptor; el worker notifica al hub tras indexar.
- Cumple **no polling**.

| Alternativa | Motivo de descarte |
|-------------|-------------------|
| **WebSocket (STOMP/Spring)** | Válido; innecesario sin tráfico cliente→servidor continuo. |
| **GraphQL Subscriptions** | Arrastran stack GraphQL. |
| **Polling** | Prohibido por HU-04. |

**Evento**

```json
{
  "documentId": "uuid",
  "status": "INDEXADO",
  "title": "...",
  "occurredAt": "ISO-8601"
}
```

Multi-instancia: fan-out del evento de estado por **exchange fanout RabbitMQ** (o Redis Pub/Sub) hacia los hubs SSE de cada réplica API.

---

### 3.7 Almacenamiento de archivos: **volumen local + `FileStoragePort`**

- Adapter `LocalDiskStorage` en Docker.
- Evolución a S3 (`S3FileStorage`) sin tocar el caso de uso.
- Allowlist: `txt`, `pdf`, `md`; `MAX_FILE_SIZE_MB` vía configuración Spring.
- Extracción: **Apache PDFBox** (PDF), lectura UTF-8 (TXT/MD).

---

### 3.8 Contratos compartidos (en lugar de monorepo TS)

Con backend Java, `packages/shared` TypeScript **deja de ser el centro**.

| Enfoque | Uso |
|---------|-----|
| **springdoc-openapi** | Fuente de verdad del contrato REST |
| **OpenAPI → tipos TS** (opcional) | Codegen en `frontend/` |
| **`packages/shared` JSON Schema** (opcional) | Solo si se quiere versionar eventos SSE a mano |

Se mantiene la carpeta opcional del enunciado solo si aporta; no se fuerza un monorepo TS+Java acoplado.

---

## 4. Diseño de componentes backend

```
backend/
└── src/main/java/com/davivienda/documents/
    ├── DocumentsApplication.java
    ├── domain/
    │   ├── Document.java
    │   ├── DocumentStatus.java
    │   └── ...
    ├── application/
    │   ├── port/in/          # use cases (input ports)
    │   ├── port/out/         # repository, storage, search, events, jobs
    │   └── service/          # implementaciones de casos de uso
    ├── adapter/
    │   ├── in/web/           # controllers REST + SSE
    │   ├── in/messaging/     # @RabbitListener (worker)
    │   └── out/
    │       ├── persistence/  # JPA + native FTS
    │       ├── storage/      # disco local
    │       ├── extraction/   # PDFBox, etc.
    │       └── messaging/    # RabbitTemplate publisher
    └── shared/
        ├── config/
        └── error/            # @ControllerAdvice
```

**Endpoints**

| Método | Ruta | Rol |
|--------|------|-----|
| `POST` | `/api/documents` | Upload multipart → `202` + id |
| `GET` | `/api/documents/search?q=&page=&pageSize=` | FTS + highlight |
| `GET` | `/api/documents/{id}` | Detalle + contenido |
| `GET` | `/api/documents/{id}/file` | Descarga original (opcional) |
| `GET` | `/api/documents/events` | SSE (`text/event-stream`) |

**Estados**

```mermaid
stateDiagram-v2
  [*] --> PROCESANDO: upload aceptado
  PROCESANDO --> INDEXADO: extracción + FTS OK
  PROCESANDO --> ERROR: validación/extracción/indexación falla
  INDEXADO --> [*]
  ERROR --> [*]
```

---

## 5. Frontend — arquitectura de UI

- Features: `upload`, `search`, `viewer`, `notifications`.
- React Query + invalidación al recibir SSE `INDEXADO`.
- Base URL y timeouts vía env (`VITE_API_URL`).
- UX clara para demo; sin design system elaborado.

---

## 6. Escalabilidad

| Presión | Respuesta |
|---------|-----------|
| Más uploads | Más consumidores `@RabbitListener` / réplicas worker |
| Más documentos | GIN + vacuum; luego `SearchPort` → OpenSearch |
| Varias APIs + SSE | Eventos de estado por fanout AMQP hacia cada hub `SseEmitter` |
| Archivos grandes | S3 + límites; procesamiento fuera del request |
| Picos de búsqueda | Read replica PG / cache; motor dedicado después |

**v1 deliberadamente sin:** sharding, Kafka, CQRS completo, multi-tenant.

---

## 7. Calidad, seguridad y operación

- Bean Validation en DTOs de entrada; límites de multipart en `application.yml`.
- `@ControllerAdvice` → errores `{ code, message, details }`.
- Config por env / `application.yml` (sin secrets en repo).
- Tests: unitarios de dominio/casos de uso; `@SpringBootTest` / Testcontainers para search FTS y flujo AMQP.
- `docker-compose.yml`: `api` (Spring Boot), `postgres`, `rabbitmq`, `frontend` (y worker embebido en la misma app vía listener, o perfil `worker` separado).

---

## 8. Resumen ejecutivo de decisiones

| Decisión | Elegido | No elegido (principal) | Razón corta |
|----------|---------|------------------------|-------------|
| Estilo | Hexagonal sobre Spring | Layered anémico / microservicios | Ports claros, sin overkill |
| Backend | **Java 21 + Spring Boot 3** | NestJS / Quarkus / Express | Stack enterprise bancario |
| Frontend | React + Vite | Next.js / Angular | SPA rápida para demo |
| API | REST + springdoc | GraphQL / WebFlux total | Multipart + Swagger simple |
| Realtime | SSE (`SseEmitter`) | WebSocket / polling | Push unidireccional |
| DB + Search | PostgreSQL FTS (GIN) | ES / LIKE | SLA + permitido + 1 store |
| Async | **RabbitMQ + Spring AMQP** | `@Async` / Kafka | Durable, idiomático Spring |
| Files | Disco + Port | S3 directo | Demo simple, evolución S3 |
| Contratos | OpenAPI (springdoc) | `packages/shared` TS acoplado | Backend Java ≠ monorepo TS |

---

## 9. Criterio de éxito arquitectónico (sustentación)

1. Upload responde en ms con `PROCESANDO` (202).
2. Indexación en listener AMQP; UI vía **SSE**, sin polling.
3. Search con **tsvector/GIN**, nunca `LIKE`; latencia en rango pedido.
4. Se explica migración de `SearchPort` a OpenSearch sin reescribir dominio.
5. Se defiende **por qué Spring Boot** (banca, ecosistema, AMQP, `SseEmitter`) frente a Nest/Quarkus en 15 minutos.
