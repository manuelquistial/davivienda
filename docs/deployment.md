# Despliegue — DocSearch

```bash
docker compose up --build -d
curl -s http://localhost:8088/actuator/health
```

| Servicio | URL host |
|----------|----------|
| UI | http://localhost:3000 |
| API / Swagger | http://localhost:8088/swagger-ui.html |
| RabbitMQ | http://localhost:15672 (`guest`/`guest`) |

```mermaid
flowchart LR
  User[Navegador] --> FE[frontend :3000]
  User --> API[api :8088]
  API --> PG[(postgres :5432)]
  API --> RMQ[[rabbitmq :5672]]
  API --> VOL[(volumen storage)]
```

Volúmenes: `pgdata`, `storage`, `rabbitmq_data`.  
`docker compose down -v` borra datos de demo.
