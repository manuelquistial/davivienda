# Guía de arquitectura DocSearch

Este documento describe el enfoque **hexagonal** con Spring Boot para un buscador de documentación técnica.

## Componentes

- API REST para carga multipart asíncrona
- RabbitMQ para trabajos de indexación
- PostgreSQL Full-Text Search con `tsvector` e índice GIN
- Notificaciones SSE cuando el estado cambia a INDEXADO o ERROR

## Principios

La indexación no bloquea el request HTTP. La búsqueda nunca usa `LIKE`; usa ranking y highlighting nativos de PostgreSQL.
La separación por puertos permite migrar el motor de búsqueda a OpenSearch sin reescribir los casos de uso.
