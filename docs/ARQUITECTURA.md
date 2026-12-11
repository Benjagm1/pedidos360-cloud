# Arquitectura Cloud Native — Pedidos360 (100% AWS)

**Pedidos360** es una plataforma cloud-native de gestión de pedidos, inventario, notificaciones y despacho orientada a PyMEs, diseñada bajo arquitectura orientada a eventos (**EDA**) con **Java 21**, **Spring Boot 3.5.7**, **RabbitMQ (clúster HA de 2 nodos)**, **Apache Kafka (clúster de 3 brokers + quórum de 3 Zookeepers)** y servicios administrados de **AWS** (**Amazon Cognito**, **Amazon API Gateway**, **Amazon RDS PostgreSQL** y **Amazon EC2**).

---

## 1. Vista General de Arquitectura en AWS

```mermaid
flowchart TB
    Client["Cliente Web / Móvil PyME"]
    Cognito["Amazon Cognito<br/>User Pool (OAuth2 / OIDC RS256 JWKS)"]
    APIGW["Amazon API Gateway<br/>HTTP API + JWT Authorizer"]

    Client -->|"1. Login / Token JWT"| Cognito
    Client -->|"2. HTTPS + Bearer JWT"| APIGW

    subgraph EC2["Amazon EC2 (Docker Network: pedidos360-net)"]
        BFF["ms-pedidos360-bff :8080<br/>Edge Orchestrator"]

        subgraph CoreMS["Microservicios de Dominio y Soporte"]
            Orders["ms-pedidos360-orders :8081"]
            Catalog["ms-pedidos360-catalog :8082"]
            Notify["ms-pedidos360-notify :8083"]
            Report["ms-pedidos360-report :8084"]
            Audit["ms-pedidos360-audit :8085"]
        end

        subgraph AdminMS["Microservicios de Administración"]
            MQAdmin["ms-pedidos360-mq-admin :8086<br/>(AmqpAdmin)"]
            KafkaAdmin["ms-pedidos360-kafka-admin :8087<br/>(AdminClient)"]
        end

        subgraph MQCluster["Clúster RabbitMQ (2 Nodos)"]
            RMQ1["rabbitmq-1 :5672 / :15672"]
            RMQ2["rabbitmq-2 :5673 / :15673"]
            RMQ2 -. "join_cluster" .-> RMQ1
        end

        subgraph KafkaCluster["Clúster Apache Kafka (3 Brokers + 3 ZK)"]
            ZK["Quórum Zookeeper<br/>zk-1, zk-2, zk-3 :2181"]
            K1["kafka-1 :29092 / :9092"]
            K2["kafka-2 :29092 / :9093"]
            K3["kafka-3 :29092 / :9094"]
            KUI["Kafka-UI :8090"]
            K1 & K2 & K3 --> ZK
            KUI --> K1 & K2 & K3
        end
    end

    RDS[("Amazon RDS PostgreSQL<br/>DB: pedidos360<br/>Esquemas: orders, catalog, notify, report, audit")]

    APIGW -->|"Proxy HTTP :8080"| BFF
    BFF --> Orders & Catalog & Notify & Report & Audit & MQAdmin & KafkaAdmin

    Orders -->|"Publica eventos comando/notificación"| RMQ1
    RMQ1 -->|"Consume + ACK Manual + DLQ"| Notify
    MQAdmin -->|"AmqpAdmin / Mgmt API"| RMQ1

    Orders -->|"Publica eventos dominio y auditoría"| K1
    Catalog -->|"Publica eventos stock"| K1
    K1 -->|"Consumer Group: report"| Report
    K1 -->|"Consumer Group: audit"| Audit
    KafkaAdmin -->|"AdminClient"| K1

    Orders & Catalog & Notify & Report & Audit -->|"JDBC SSL (sslmode=require)"| RDS
```

---

## 2. Catálogo de Microservicios y Mapa de Puertos

Todos los contenedores comparten la red externa Docker `pedidos360-net`. En producción sobre EC2, **Amazon API Gateway** expone únicamente el punto de entrada hacia `ms-pedidos360-bff` (`8080`), mientras que los puertos administrativos (`15672`, `15673`, `8090`, `9092-9094`) deben restringirse por **Security Group** a la IP del equipo de operaciones.

| Componente / Microservicio | Puerto Host | Puerto Contenedor | Responsabilidad Principal | Persistencia / Broker |
| :--- | :---: | :---: | :--- | :--- |
| `ms-pedidos360-bff` | `8080` | `8080` | Backend-for-Frontend, enrutamiento, agregación y propagación de JWT Cognito | Stateless (HTTP interno) |
| `ms-pedidos360-orders` | `8081` | `8081` | Ciclo de vida de pedidos y despachos (creación, confirmación, despacho, cancelación) | RDS (`orders`), RabbitMQ, Kafka |
| `ms-pedidos360-catalog` | `8082` | `8082` | Gestión de productos, SKUs, precios y reserva/liberación de stock | RDS (`catalog`), Kafka |
| `ms-pedidos360-notify` | `8083` | `8083` | Consumo asíncrono de notificaciones (email/SMS/webhook simulado) con ACK manual y DLQ | RDS (`notify`), RabbitMQ |
| `ms-pedidos360-report` | `8084` | `8084` | Proyecciones analíticas y KPIs de ventas/despachos (CQRS Read Model) | RDS (`report`), Kafka |
| `ms-pedidos360-audit` | `8085` | `8085` | Registro inmutable de trazabilidad y cumplimiento regulatorio de eventos | RDS (`audit`), Kafka |
| `ms-pedidos360-mq-admin` | `8086` | `8086` | Administración programática de colas, DLQs, exchanges y bindings (`AmqpAdmin`) | RabbitMQ Cluster + Mgmt API |
| `ms-pedidos360-kafka-admin` | `8087` | `8087` | Administración programática de tópicos, particiones, retención y Consumer Groups (`AdminClient`) | Apache Kafka Cluster |
| `rabbitmq-1` | `5672`, `15672` | `5672`, `15672` | Nodo primario RabbitMQ 3.13 Management (`rabbit@rabbitmq-1`) | Volumen `pedidos360_rabbitmq_1_data` |
| `rabbitmq-2` | `5673`, `15673` | `5672`, `15672` | Nodo secundario RabbitMQ (`rabbit@rabbitmq-2`), `join_cluster` automático | Volumen `pedidos360_rabbitmq_2_data` |
| `zk-1`, `zk-2`, `zk-3` | `2181`..`2183` | `2181` | Quórum Zookeeper 7.6.1 de 3 nodos (tolerancia a fallo de 1 nodo) | Volúmenes `pedidos360_zk_*` |
| `kafka-1`, `kafka-2`, `kafka-3` | `9092`..`9094` | `9092`..`9094`, `29092` | 3 Brokers Kafka (`RF=3`, `min.insync.replicas=2`, listeners `INTERNAL` y `EXTERNAL`) | Volúmenes `pedidos360_kafka_*` |
| `kafka-ui` | `8090` | `8080` | Consola web Provectus Kafka-UI conectada a los 3 brokers y 3 Zookeepers | Stateless |

---

## 3. Topología de Mensajería — RabbitMQ (2 Nodos HA)

RabbitMQ se utiliza para **mensajería de comandos y notificaciones puntuales** con entrega garantizada, **ACK manual** (`acknowledge-mode=manual`), `default-requeue-rejected=false` y enrutamiento automático a **Dead Letter Queue (DLQ)** ante mensajes venenosos o fallos irrecuperables.

### 3.1 Configuración del Clúster
- **Nodos**: `rabbit@rabbitmq-1` y `rabbit@rabbitmq-2` compartiendo `RABBITMQ_ERLANG_COOKIE`.
- **Unión automática**: `rabbitmq-2` espera a que `rabbitmq-1` pase su healthcheck (`rabbitmq-diagnostics -q check_running`), arranca localmente y ejecuta de forma idempotente `stop_app -> reset -> join_cluster rabbit@rabbitmq-1 -> start_app`.
- **Failover en clientes Spring AMQP**: todos los servicios configuran `spring.rabbitmq.addresses=rabbitmq-1:5672,rabbitmq-2:5672`.

### 3.2 Exchanges, Colas, Routing Keys y DLQ

| Exchange | Tipo | Cola Principal (Durable) | Routing Key | Dead Letter Queue (DLQ) | DLQ Routing Key | Productor | Consumidor |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `pedidos360.events.exchange` | `topic` | `pedidos360.notifications.queue` | `order.notification.#` | `pedidos360.notifications.dlq` | `order.notification.dlq` | `ms-pedidos360-orders` | `ms-pedidos360-notify` |
| `pedidos360.events.exchange` | `topic` | `pedidos360.dispatch.queue` | `order.dispatch.#` | `pedidos360.dispatch.dlq` | `order.dispatch.dlq` | `ms-pedidos360-orders` | `ms-pedidos360-notify` |
| `pedidos360.dlx.exchange` | `direct` | *(recibe descartes por `x-dead-letter-exchange`)* | `order.notification.dlq`, `order.dispatch.dlq` | — | — | RabbitMQ Broker | Operador / `ms-pedidos360-mq-admin` |

---

## 4. Topología de Streaming — Apache Kafka (3 Brokers + 3 Zookeepers)

Apache Kafka actúa como **backbone inmutable de eventos de dominio y auditoría**, permitiendo múltiples consumidores independientes (reportes, auditoría, inventario) con alta durabilidad y replay de eventos.

### 4.1 Garantías de Alta Disponibilidad del Clúster
- **Quórum Zookeeper**: 3 nodos (`zk-1:2181,zk-2:2181,zk-3:2181`).
- **Dual Listeners**:
  - `INTERNAL://kafka-X:29092` para comunicación inter-broker y microservicios dentro de `pedidos360-net`.
  - `EXTERNAL://${EC2_PUBLIC_IP}:9092..9094` para clientes externos autorizados.
- **Durabilidad**:
  - `KAFKA_DEFAULT_REPLICATION_FACTOR=3`
  - `KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR=3`
  - `KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR=3`
  - `KAFKA_MIN_INSYNC_REPLICAS=2`
  - Productores Spring Kafka con `acks=all`, `enable.idempotence=true`, `retries=3`.
  - Consumidores con `ErrorHandlingDeserializer`, `FixedBackOff(2000ms, 3 reintentos)` y redirección automática a **Dead Letter Topic (`.DLT`)**.

### 4.2 Tópicos y Consumer Groups

| Tópico Kafka | Particiones | RF | `min.insync.replicas` | `cleanup.policy` | Retención (`retention.ms`) | Productores | Consumer Groups |
| :--- | :---: | :---: | :---: | :---: | :---: | :--- | :--- |
| `pedidos360.orders.events` | `3` | `3` | `2` | `delete` | `604800000` (7 días) | `ms-pedidos360-orders` | `pedidos360-report-group`, `pedidos360-audit-group`, `pedidos360-catalog-group` |
| `pedidos360.orders.events.DLT` | `3` | `3` | `2` | `delete` | `604800000` (7 días) | `DefaultErrorHandler` | Inspección / Reprocesamiento |
| `pedidos360.catalog.events` | `3` | `3` | `2` | `delete` | `604800000` (7 días) | `ms-pedidos360-catalog` | `pedidos360-audit-group` |
| `pedidos360.dispatch.events` | `3` | `3` | `2` | `delete` | `604800000` (7 días) | `ms-pedidos360-orders` | `pedidos360-report-group`, `pedidos360-audit-group` |
| `pedidos360.audit.logs` | `3` | `3` | `2` | `delete` | `2592000000` (30 días) | Todos los MS de dominio | `pedidos360-audit-group` |

---

## 5. Arquitectura de Seguridad — Amazon Cognito JWT (Defense-in-Depth)

La seguridad se aplica en **dos capas complementarias**:

1. **Capa Perimetral (Amazon API Gateway)**: JWT Authorizer vinculado al User Pool de Amazon Cognito que rechaza tokens expirados o con firma inválida antes de tocar EC2.
2. **Capa de Microservicio (Spring Security 6 OAuth2 Resource Server)**: cada uno de los 8 microservicios valida criptográficamente el JWT RS256 contra el endpoint JWKS de Cognito (`${COGNITO_ISSUER_URI}/.well-known/jwks.json`) y aplica control de acceso basado en roles (**RBAC**).

### 5.1 Mapeo de Claims de Amazon Cognito
Implementado en el paquete base reutilizable `com.pedidos360.security`:
- **Issuer (`iss`)**: validado estrictamente contra `COGNITO_ISSUER_URI`.
- **Tipo de token (`token_use`)**: acepta `access` o `id` (configurable).
- **App Client (`client_id` / `aud`)**: validación opcional (`COGNITO_VALIDATE_CLIENT_ID=true`) compatible tanto con *Access Tokens* (`client_id`) como con *ID Tokens* (`aud`).
- **Grupos Cognito (`cognito:groups`)**: cada grupo se transforma en `GrantedAuthority` con prefijo `ROLE_` (ej. `ADMIN` -> `ROLE_ADMIN`, `OPERADOR` -> `ROLE_OPERADOR`, `DESPACHADOR` -> `ROLE_DESPACHADOR`, `AUDITOR` -> `ROLE_AUDITOR`, `CLIENTE` -> `ROLE_CLIENTE`).
- **Scopes OAuth2 (`scope` / `scp`)**: cada scope se transforma en `SCOPE_<scope>`.
- **Principal (`Authentication.getName()`)**: prioriza `cognito:username` -> `username` -> `email` -> `sub`.
- **Propagación BFF**: `JwtUserContext.getRawBearerToken()` permite a `ms-pedidos360-bff` reenviar el encabezado `Authorization: Bearer <jwt>` a los microservicios internos.

### 5.2 Matriz de Roles RBAC

| Grupo Cognito | Authority Spring | Permisos Principales |
| :--- | :--- | :--- |
| `ADMIN` | `ROLE_ADMIN` | Acceso total, gestión de catálogo, pedidos, reportes, auditoría y `/api/admin/**` (RabbitMQ + Kafka Admin) |
| `OPERADOR` | `ROLE_OPERADOR` | Creación y gestión de pedidos, consulta de catálogo, notificaciones y reportes |
| `DESPACHADOR` | `ROLE_DESPACHADOR` | Actualización de estado de despacho/entrega y consulta de órdenes asignadas |
| `AUDITOR` | `ROLE_AUDITOR` | Lectura de trazabilidad en `ms-pedidos360-audit` y métricas en `ms-pedidos360-report` |
| `CLIENTE` | `ROLE_CLIENTE` | Consulta de catálogo, creación y seguimiento de sus propios pedidos |

---

## 6. Estrategia de Persistencia — Amazon RDS PostgreSQL

Se utiliza una instancia administrada **Amazon RDS PostgreSQL 16** con cifrado en tránsito (`sslmode=require`) y aislamiento lógico por microservicio mediante **esquemas independientes** dentro de la base `pedidos360`:

| Microservicio | Esquema PostgreSQL | Tablas Principales |
| :--- | :--- | :--- |
| `ms-pedidos360-orders` | `orders` | `orders`, `order_items`, `dispatches` |
| `ms-pedidos360-catalog` | `catalog` | `products`, `categories`, `inventory_movements` |
| `ms-pedidos360-notify` | `notify` | `notification_logs`, `failed_notifications` |
| `ms-pedidos360-report` | `report` | `daily_sales_summary`, `dispatch_metrics` |
| `ms-pedidos360-audit` | `audit` | `audit_events` |

> **Nota RDS**: Antes del primer despliegue, crear la base `pedidos360` y los esquemas en RDS:
> ```sql
> CREATE SCHEMA IF NOT EXISTS orders;
> CREATE SCHEMA IF NOT EXISTS catalog;
> CREATE SCHEMA IF NOT EXISTS notify;
> CREATE SCHEMA IF NOT EXISTS report;
> CREATE SCHEMA IF NOT EXISTS audit;
> ```

---

## 7. Catálogo de Endpoints REST

Todas las respuestas REST siguen el sobre estándar `ApiResponseDTO<T>`:
```json
{
  "ok": true,
  "statusCode": 200,
  "message": "Operación ejecutada exitosamente.",
  "data": {},
  "count": 1
}
```

### 7.1 `ms-pedidos360-bff` (`:8080`)
- `GET /api/v1/bff/me` — Retorna perfil y roles del usuario autenticado desde el JWT de Cognito.
- `GET /api/v1/bff/dashboard` — Agrega resumen de pedidos recientes, stock bajo y métricas de despacho.
- `ALL /api/v1/bff/orders/**` -> Proxy con propagación JWT hacia `ms-pedidos360-orders:8081`.
- `ALL /api/v1/bff/catalog/**` -> Proxy hacia `ms-pedidos360-catalog:8082`.
- `ALL /api/v1/bff/notifications/**` -> Proxy hacia `ms-pedidos360-notify:8083`.
- `ALL /api/v1/bff/reports/**` -> Proxy hacia `ms-pedidos360-report:8084`.
- `ALL /api/v1/bff/audit/**` -> Proxy hacia `ms-pedidos360-audit:8085`.
- `ALL /api/v1/bff/admin/rabbit/**` -> Proxy (`ROLE_ADMIN`) hacia `ms-pedidos360-mq-admin:8086`.
- `ALL /api/v1/bff/admin/kafka/**` -> Proxy (`ROLE_ADMIN`) hacia `ms-pedidos360-kafka-admin:8087`.

### 7.2 `ms-pedidos360-orders` (`:8081`)
- `POST /api/v1/orders` — Crea un pedido, reserva stock y publica eventos en RabbitMQ y Kafka.
- `GET /api/v1/orders` — Lista pedidos (con filtros por estado y cliente).
- `GET /api/v1/orders/{id}` — Obtiene detalle de un pedido e ítems.
- `PATCH /api/v1/orders/{id}/status` — Transiciona estado (`CREATED -> CONFIRMED -> DISPATCHED -> DELIVERED / CANCELLED`).
- `POST /api/v1/orders/{id}/dispatch` — Registra guía de despacho y emite evento `order.dispatch.created`.

### 7.3 `ms-pedidos360-catalog` (`:8082`)
- `GET /api/v1/catalog/products` — Lista productos activos con stock disponible.
- `GET /api/v1/catalog/products/{id}` — Obtiene detalle de un producto.
- `POST /api/v1/catalog/products` — Crea producto (`ROLE_ADMIN`, `ROLE_OPERADOR`).
- `PUT /api/v1/catalog/products/{id}` — Actualiza información de producto.
- `PATCH /api/v1/catalog/products/{id}/stock` — Ajusta o reserva stock y publica evento en `pedidos360.catalog.events`.

### 7.4 `ms-pedidos360-notify` (`:8083`)
- `GET /api/v1/notifications` — Lista historial de notificaciones despachadas.
- `GET /api/v1/notifications/order/{orderId}` — Consulta notificaciones asociadas a un pedido.
- `POST /api/v1/notifications/test` — Publica una notificación de prueba (incluye flag para simular fallo y verificar enrutamiento a DLQ).

### 7.5 `ms-pedidos360-report` (`:8084`)
- `GET /api/v1/reports/summary` — Resumen global de ventas, ticket promedio y pedidos por estado.
- `GET /api/v1/reports/daily?from=YYYY-MM-DD&to=YYYY-MM-DD` — Serie diaria de ventas y despachos.

### 7.6 `ms-pedidos360-audit` (`:8085`)
- `GET /api/v1/audit/events` — Consulta eventos de auditoría paginados (`ROLE_ADMIN`, `ROLE_AUDITOR`).
- `GET /api/v1/audit/events/entity/{entityId}` — Trazabilidad completa de una entidad/pedido por ID.

### 7.7 `ms-pedidos360-mq-admin` (`:8086`) — Requiere `ROLE_ADMIN`
- `GET /api/admin/rabbit/queues` — Lista colas, mensajes, consumidores y configuración DLQ.
- `POST /api/admin/rabbit/queues` — Crea cola durable + DLQ vinculada mediante `AmqpAdmin`.
- `DELETE /api/admin/rabbit/queues/{name}?deleteDlq=false` — Elimina cola (y opcionalmente su DLQ).
- `GET /api/admin/rabbit/exchanges` — Lista exchanges del clúster.
- `POST /api/admin/rabbit/exchanges` — Declara exchange (`direct`, `topic`, `fanout`, `headers`).
- `DELETE /api/admin/rabbit/exchanges/{name}` — Elimina exchange.
- `POST /api/admin/rabbit/bindings` — Crea binding cola-exchange con routing key.
- `DELETE /api/admin/rabbit/bindings` — Remueve binding cola-exchange.

### 7.8 `ms-pedidos360-kafka-admin` (`:8087`) — Requiere `ROLE_ADMIN`
- `GET /api/admin/kafka/topics` — Lista tópicos con particiones, réplicas y configuraciones.
- `POST /api/admin/kafka/topics` — Crea tópico especificando particiones, factor de replicación y `retention.ms`.
- `GET /api/admin/kafka/topics/{name}` — Describe particiones, líderes, ISR y configs del tópico.
- `PUT /api/admin/kafka/topics/{name}/config` — Actualiza `retention.ms`, `cleanup.policy` y/o incrementa particiones.
- `DELETE /api/admin/kafka/topics/{name}` — Elimina un tópico del clúster.
- `GET /api/admin/kafka/consumer-groups` — Lista Consumer Groups con estado, miembros, offsets y lag.
- `GET /api/admin/kafka/consumer-groups/{groupId}` — Inspecciona detalle de asignaciones y lag de un Consumer Group.

---

## 8. Guía Rápida de Despliegue en Amazon EC2

### 8.1 Preparación de Red y Variables
```bash
# 1. Crear red Docker compartida
docker network create pedidos360-net

# 2. Copiar plantilla de variables y completar credenciales AWS (EC2, RDS, Cognito)
cp infra/.env.example infra/.env
nano infra/.env
```

### 8.2 Levantar Capas en Orden
```bash
# Capa 1: Clúster RabbitMQ (2 nodos con join_cluster automático)
docker compose --env-file infra/.env -f infra/mq/compose.yml up -d

# Verificar clúster RabbitMQ (deben aparecer rabbit@rabbitmq-1 y rabbit@rabbitmq-2 en running_nodes)
docker exec pedidos360_rabbitmq_1 rabbitmqctl cluster_status

# Capa 2: Clúster Apache Kafka (3 Zookeepers + 3 Brokers + Kafka-UI)
docker compose --env-file infra/.env -f infra/kafka/compose.yml up -d

# Verificar brokers Kafka activos
docker exec pedidos360_kafka_1 kafka-broker-api-versions --bootstrap-server kafka-1:29092,kafka-2:29092,kafka-3:29092 | grep -E "kafka-[1-3]:29092"

# Capa 3: Compilar y levantar los 8 microservicios Spring Boot
docker compose --env-file infra/.env -f infra/apps/compose.yml up -d --build
```

### 8.3 Consolas de Verificación
- **RabbitMQ Management (Nodo 1)**: `http://<EC2_PUBLIC_IP>:15672`
- **RabbitMQ Management (Nodo 2)**: `http://<EC2_PUBLIC_IP>:15673`
- **Kafka UI**: `http://<EC2_PUBLIC_IP>:8090`
- **Swagger UI por Microservicio**: `http://<EC2_PUBLIC_IP>:808X/doc/swagger-ui.html`
