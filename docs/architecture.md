# Arquitectura — DocSearch

Decisiones de diseño (ADR-lite): qué se eligió, por qué, y qué se descartó.

**Stack:** Java 21 + Spring Boot 3 · React + Vite · PostgreSQL FTS · RabbitMQ · SSE  
**Operación:** [`deployment.md`](deployment.md) · **IA:** [`ia.md`](ia.md)

---

## 1. Vista general del sistema

```mermaid
flowchart LR
  subgraph FE["Frontend — React"]
    UI[Buscar / Subir / Leer]
    SSEClient[EventSource]
  end

  subgraph BE["Backend — Spring Boot"]
    API[REST]
    Worker[Listener AMQP]
    Hub[Hub SSE]
  end

  subgraph Data["Datos"]
    PG[(PostgreSQL + FTS)]
    RQ[[RabbitMQ]]
    FS[(Archivos)]
  end

  UI -->|upload / search / detail| API
  API -->|job afterCommit| RQ
  API --> PG
  API --> FS
  RQ --> Worker
  Worker --> FS
  Worker --> PG
  Worker -->|status event| RQ
  RQ --> Hub
  Hub -->|document.status| SSEClient
  SSEClient --> UI
```

---

## 2. Flujo de carga e indexación

```mermaid
sequenceDiagram
  participant U as Usuario
  participant FE as Frontend
  participant API as Spring Boot
  participant PG as PostgreSQL
  participant Q as RabbitMQ
  participant W as Worker
  participant Hub as SSE Hub

  U->>FE: Sube archivo + metadatos
  FE->>API: POST /api/documents
  API->>PG: INSERT PROCESANDO
  API-->>FE: 202 + id
  Note over API,Q: afterCommit
  API->>Q: IndexDocumentJob
  FE->>Hub: GET /api/documents/events

  Q->>W: consume
  W->>PG: lee documento
  W->>W: extrae texto
  alt OK
    W->>PG: content + tsvector + INDEXADO
    W->>Q: status INDEXADO
  else Error
    W->>PG: ERROR
    W->>Q: status ERROR
  end
  Q->>Hub: fanout
  Hub-->>FE: document.status
  FE->>U: Disponible / Error
```

---

## 3. Estados del documento

```mermaid
stateDiagram-v2
  [*] --> PROCESANDO: upload 202
  PROCESANDO --> INDEXADO: extracción + FTS OK
  PROCESANDO --> ERROR: fallo
  INDEXADO --> [*]
  ERROR --> [*]
```

---

## 4. Hexagonal (puertos y adaptadores)

```mermaid
flowchart TB
  REST[REST / SSE] --> UC[Casos de uso]
  LISTEN[RabbitListener] --> UC
  UC --> DOM[Domain Document]
  UC --> REP[DocumentRepository]
  UC --> SEARCH[SearchPort]
  UC --> STORE[FileStoragePort]
  UC --> EXT[TextExtractorPort]
  UC --> JOBS[JobPublisherPort]
  UC --> EVENTS[DocumentEventsPort]

  REP --> PG[(PostgreSQL)]
  SEARCH --> PG
  STORE --> DISK[Disco / volumen]
  EXT --> PDF[PDFBox / UTF-8]
  JOBS --> RMQ[[RabbitMQ]]
  EVENTS --> RMQ
```

El dominio no conoce JPA, Rabbit ni el filesystem. Así se puede cambiar el motor de búsqueda (p. ej. a OpenSearch) sin reescribir los casos de uso.

---

## 5. Despliegue (Compose)

```mermaid
flowchart LR
  User[Navegador] --> FE[frontend :3000]
  User --> API[api :8088]
  FE -. VITE_API_URL .-> API
  API --> PG[(postgres)]
  API --> RMQ[[rabbitmq]]
  API --> VOL[(storage)]
```

Detalle operativo: [`deployment.md`](deployment.md).

---

## 6. Decisiones clave (resumen)

| Tema | Elegido | Descartado | Motivo |
|------|---------|------------|--------|
| Estilo | Hexagonal | Microservicios / layered anémica | Puertos claros, sin overkill |
| Backend | Spring Boot | Nest / Quarkus | Encaje enterprise |
| Search | PostgreSQL FTS + GIN | `LIKE` / ES día 1 | Permitido, estable, ≤ 1 s |
| Async | RabbitMQ | Sync en el request | `202` inmediato |
| Realtime | SSE | Polling / WS innecesario | Push unidireccional |
| Versión | Auto (`1.0` o del filename) | Pedírsela al usuario | Metadato sí; fricción no |

---

## 7. Escalabilidad

| Presión | Respuesta |
|---------|-----------|
| Más uploads | Más consumidores AMQP |
| Más documentos | Tune GIN → adapter OpenSearch |
| Varias APIs + SSE | Fanout de estado ya previsto |
| Archivos grandes | `FileStoragePort` → S3 |
