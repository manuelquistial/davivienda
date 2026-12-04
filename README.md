# DocSearch

Aplicación web para gestionar documentación técnica: subir archivos (TXT, PDF o Markdown), indexarlos en segundo plano y encontrarlos con búsqueda de texto completo — incluyendo metadatos y contenido — con tiempos de respuesta bajos. 

---

## Cómo está hecho

| Pieza | Elección |
|-------|----------|
| API | Java 21, Spring Boot 3 |
| UI | React + Vite + TypeScript |
| Datos y búsqueda | PostgreSQL 16 (full-text con `tsvector` + GIN) |
| Cola | RabbitMQ |
| Tiempo real | Server-Sent Events |
| Empaquetado | Docker Compose |

El backend sigue una arquitectura hexagonal (puertos y adaptadores): el dominio no conoce JPA, Rabbit ni el disco.

**Flujo en corto:** el cliente sube un archivo y recibe de inmediato un id con estado `PROCESANDO`. Un worker consume el job, extrae texto, actualiza el índice y emite un evento; el navegador lo recibe por SSE y pasa el documento a `INDEXADO` (o `ERROR`) sin refrescar ni hacer polling.

---

## Arranque rápido

Necesitas Docker Desktop (o Engine + Compose v2). Puertos libres en el host: `3000`, `8088`, `5432`, `5672`, `15672`.

```bash
git clone <url-del-repo>
cd davivienda
docker compose up --build -d
```

Espera a que el API responda sano:

```bash
curl -s http://localhost:8088/actuator/health
# {"status":"UP"}
```

| Qué | Dónde |
|-----|--------|
| Interfaz | http://localhost:3000 |
| Swagger | http://localhost:8088/swagger-ui.html |
| RabbitMQ UI | http://localhost:15672 (`guest` / `guest`) |

La API se publica en el **8088** y la UI en el **3000** para no chocar con servicios locales habituales en 8080/5173.

```bash
docker compose down       # para contenedores
docker compose down -v    # además borra datos (DB, archivos, broker)
```

---

## Probar el flujo

1. Abre http://localhost:3000.
2. Sube un TXT, PDF o Markdown con título, autor, categoría y versión.
3. En unos segundos el estado debería pasar a `INDEXADO` (toast / badge).
4. Busca un término del documento: verás fragmentos resaltados y el tiempo de la consulta.
5. Abre el resultado en el visor.

Desde terminal (ajusta la ruta del archivo):

```bash
curl -X POST http://localhost:8088/api/documents \
  -F "file=@./mi-documento.md" \
  -F "title=Guía de arquitectura" \
  -F "author=Equipo Plataforma" \
  -F "category=Arquitectura" \
  -F "tags=spring,fts,hexagonal" \
  -F "version=1.0"

curl -s "http://localhost:8088/api/documents/search?q=hexagonal&page=0&pageSize=5"
```

---

## API

| Método | Ruta | Qué hace |
|--------|------|----------|
| `POST` | `/api/documents` | Sube archivo + metadatos → `202` con id y `PROCESANDO` |
| `GET` | `/api/documents/search?q=&page=&pageSize=` | Búsqueda full-text, highlight y paginación |
| `GET` | `/api/documents/{id}` | Detalle para el visor |
| `GET` | `/api/documents/{id}/file` | Descarga del original |
| `GET` | `/api/documents/events` | Stream SSE (`document.status`) |

Contrato interactivo: Swagger en `/swagger-ui.html`.

---

## Desarrollo local

**Infra** (Postgres + RabbitMQ):

```bash
docker compose up -d postgres rabbitmq
```

**Backend** (JDK 21+, Maven 3.9+):

```bash
cd backend
export JAVA_HOME=$(/usr/libexec/java_home -v 22)   # ejemplo macOS
export PATH="$JAVA_HOME/bin:$PATH"
# Variables: ver backend/.env.example
mvn spring-boot:run
# http://localhost:8080
```

**Frontend** (Node 20+):

```bash
cd frontend
cp .env.example .env
# Si el API corre en local: VITE_API_URL=http://localhost:8080
npm install
npm run dev
# http://localhost:5173
```

### Variables relevantes

Backend (`backend/.env.example`): `DATABASE_*`, `RABBITMQ_*`, `STORAGE_PATH`, `SEARCH_LANGUAGE`, `MAX_FILE_SIZE`, `CORS_ORIGINS`.

Frontend (`frontend/.env.example`): `VITE_API_URL` — URL del API **desde el navegador**. En Compose se fija en build-time a `http://localhost:8088`; si la cambias, hay que reconstruir la imagen del frontend.

---

## Tests

```bash
cd backend && mvn test
```

Incluye pruebas de dominio/extractor y una de integración con Testcontainers (PostgreSQL) que ejercita carga → indexación → búsqueda. Hace falta Docker.

```bash
cd frontend && npm run build
```

---

## Estructura del repo

```text
backend/          API Spring Boot + worker AMQP
frontend/         SPA React
docker-compose.yml
```

---

## Si algo falla

| Síntoma | Qué mirar |
|---------|-----------|
| Puerto ocupado | Ajusta el mapping en `docker-compose.yml` o libera el puerto |
| API no llega a `UP` | `docker compose logs api postgres rabbitmq` |
| Queda en `PROCESANDO` | Logs del `api` (extracción / cola) |
| La UI no habla con el API | `VITE_API_URL` y rebuild del frontend |
| CORS / SSE | Origen de la UI en `CORS_ORIGINS` |
