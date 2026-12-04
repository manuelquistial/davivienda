# DocSearch — Buscador y visor de documentos técnicos

Aplicación full stack para carga asíncrona, indexación, búsqueda full-text (sin `LIKE`) y visualización de documentos técnicos (TXT, PDF, Markdown), con notificaciones en tiempo real vía SSE.

## Stack

| Capa | Tecnología |
|------|------------|
| Backend | Java 21, Spring Boot 3, Spring AMQP, Spring Data JPA |
| Búsqueda | PostgreSQL Full-Text Search (`tsvector` + GIN) |
| Cola | RabbitMQ |
| Realtime | Server-Sent Events (`SseEmitter`) |
| Frontend | React + Vite + TypeScript |
| Infra | Docker Compose, Flyway |

Arquitectura hexagonal documentada en [`docs/architecture.md`](docs/architecture.md). Uso de IA en [`docs/ia.md`](docs/ia.md).

## Arranque rápido (Docker)

```bash
docker compose up --build
```

- Frontend: http://localhost:3000  
- API / Swagger: http://localhost:8088/swagger-ui.html  
- RabbitMQ UI: http://localhost:15672 (guest/guest)

> Nota: el API se publica en el host como **8088** (8080 suele estar ocupado). El frontend Docker usa el puerto **3000**.

## Desarrollo local

### Dependencias

- JDK 21+ (probado con 22)
- Maven 3.9+
- Node 20+
- PostgreSQL 16 y RabbitMQ (o solo infra vía Compose)

```bash
# Solo infra
docker compose up -d postgres rabbitmq

# Backend
cd backend
export JAVA_HOME=$(/usr/libexec/java_home -v 22)   # macOS ejemplo
mvn spring-boot:run

# Frontend
cd frontend
cp .env.example .env
npm install
npm run dev
```

## API principal

| Método | Ruta | Descripción |
|--------|------|-------------|
| `POST` | `/api/documents` | Multipart upload → `202` + `PROCESANDO` |
| `GET` | `/api/documents/search?q=` | FTS + highlight + paginación |
| `GET` | `/api/documents/{id}` | Detalle / visor |
| `GET` | `/api/documents/{id}/file` | Descarga original |
| `GET` | `/api/documents/events` | SSE `document.status` |

### Ejemplo de carga

```bash
curl -X POST http://localhost:8088/api/documents \
  -F "file=@samples/arquitectura.md" \
  -F "title=Guía de arquitectura" \
  -F "author=Equipo Plataforma" \
  -F "category=Arquitectura" \
  -F "tags=spring,fts,hexagonal" \
  -F "version=1.0"
```

## Variables de entorno

- Backend: copia `backend/.env.example` y exporta las variables (o usa `docker compose`).
- Frontend: copia `frontend/.env.example` → `.env` (`VITE_API_URL`).

## Tests

```bash
cd backend
mvn test
```

Incluye unitarios de dominio/extractor y un test de integración (`DocumentSearchIntegrationTest`) con Testcontainers (PostgreSQL) que valida upload → indexación → FTS (`tsvector`/GIN, sin `LIKE`) y latencia menor a 1 s. Requiere Docker.

## Flujo funcional

1. El cliente sube un archivo con metadatos.
2. La API persiste el documento en `PROCESANDO`, guarda el archivo y publica un job en RabbitMQ; responde de inmediato con `202`.
3. Un listener extrae texto (PDFBox / UTF-8), actualiza `content_text` + `search_vector` y marca `INDEXADO` o `ERROR`.
4. El evento de estado se publica por fanout AMQP y se emite a los clientes SSE.
5. La búsqueda usa `websearch_to_tsquery` + `ts_rank` + `ts_headline` sobre índice GIN.
