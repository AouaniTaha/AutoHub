# Container Pattern - AutoHub Distributed Deployment

## 📋 Pattern Summary

As per the professor's requirements, **each component runs in its own container**:

### Standard Pattern for Each Microservice

```
┌─────────────────────────────────────────────┐
│         Docker Network (autohub-network)    │
├─────────────────────────────────────────────┤
│                                             │
│  ┌──────────────┐    ┌──────────────┐       │
│  │ MS Container │    │  DB Container │       │
│  │ (Spring Boot) │    │ (PostgreSQL)  │       │
│  │ Port: 808X   │◄──►│ Port: 5432    │       │
│  └──────────────┘    └──────┬───────┘       │
│                            │                │
│                            ▼                │
│                     ┌──────────────┐        │
│                     │   Volume     │        │
│                     │ (Persistence) │        │
│                     └──────────────┘        │
└─────────────────────────────────────────────┘
```

---

## 🏗️ Container Breakdown by Service

### User Service (Machine 1 - Taha)

| Component | Container Name | Type | Volume |
|-----------|---------------|------|--------|
| Microservice | autohub-user | Spring Boot | - |
| Database | autohub-user-db | PostgreSQL | user-postgres-data |

**Docker Compose:** `docker-compose.user.yml`

```yaml
services:
  user-db:          # Database container
    image: postgres:16-alpine
    volumes:
      - user-postgres-data:/var/lib/postgresql/data  # Volume
  
  user:              # MS container
    build: ./Backend/User
    depends_on:
      user-db:
        condition: service_healthy
```

---

### Vehicle Service (Machine 2 - Mohamed Ali)

| Component | Container Name | Type | Volume |
|-----------|---------------|------|--------|
| Microservice | autohub-vehicles | Spring Boot | vehicle-h2-data |
| Database | H2 (in-memory) | Embedded | vehicle-h2-data |

**Docker Compose:** `docker-compose.vehicle.yml`

---

### Listings Service (Machine 3 - Emir)

| Component | Container Name | Type | Volume |
|-----------|---------------|------|--------|
| Microservice | autohub-listings | Spring Boot | - |
| Database | autohub-listings-db | PostgreSQL | listings-postgres-data |

**Docker Compose:** `docker-compose.listings.yml`

---

### Appointement Service (Machine 4 - Adem)

| Component | Container Name | Type | Volume |
|-----------|---------------|------|--------|
| Microservice | autohub-appointement | Spring Boot | - |
| Database | autohub-appointment-db | PostgreSQL | appointment-postgres-data |

**Docker Compose:** `docker-compose.appointement.yml`

---

### Garage Service (Machine 5 - Oussama)

| Component | Container Name | Type | Volume |
|-----------|---------------|------|--------|
| Microservice | autohub-garage | Spring Boot | - |
| Database | autohub-garage-db | MySQL | garage-mysql-data |

**Docker Compose:** `docker-compose.garage.yml`

---

### Order + Payment Services (Machine 6 - Oussema)

| Component | Container Name | Type | Volume |
|-----------|---------------|------|--------|
| Order MS | autohub-order | Spring Boot | - |
| Order DB | autohub-order-db | PostgreSQL | order-postgres-data |
| Payment MS | autohub-payment | Spring Boot | - |
| Payment DB | autohub-payment-db | PostgreSQL | payment-postgres-data |

**Docker Compose:** `docker-compose.order-payment.yml`

---

### Shared Infrastructure (Dedicated Machine or Cloud)

| Component | Container Name | Type | Volume |
|-----------|---------------|------|--------|
| Eureka Server 1 | autohub-eureka-server | Spring Boot | eureka-data |
| Eureka Server 2 | autohub-eureka-server-2 | Spring Boot | - |
| RabbitMQ | autohub-rabbitmq | Message Broker | rabbitmq-data |
| Keycloak | autohub-keycloak | Auth Server | keycloak-data |
| Gateway | autohub-gateway | API Gateway | - |

**Docker Compose:** `docker-compose.shared.yml`

---

## 📊 Complete Container Summary

### Total Containers

**Per Machine:**
- Machine 1: 2 containers (user + user-db)
- Machine 2: 1 container (vehicles, H2 embedded)
- Machine 3: 2 containers (listings + listings-db)
- Machine 4: 2 containers (appointement + appointment-db)
- Machine 5: 2 containers (garage + garage-db)
- Machine 6: 4 containers (order + order-db + payment + payment-db)
- Shared Infra: 5 containers (eureka-1 + eureka-2 + rabbitmq + keycloak + gateway)

**Total:** 18 containers across 7 machines

### Total Volumes

- user-postgres-data
- vehicle-h2-data
- listings-postgres-data
- appointment-postgres-data
- garage-mysql-data
- order-postgres-data
- payment-postgres-data
- rabbitmq-data
- keycloak-data
- eureka-data

**Total:** 10 volumes

---

## 🔧 Key Features of This Pattern

### 1. Database Isolation
Each microservice has its own database container:
- Prevents conflicts between services
- Allows independent scaling
- Easier backup/restore per service

### 2. Data Persistence
Each database has its own volume:
- Data survives container restarts
- Data survives container deletion
- Easy backup with volume snapshots

### 3. Health Checks
Database containers have health checks:
```yaml
healthcheck:
  test: ["CMD-SHELL", "pg_isready -U autohub -d autohub_user"]
  interval: 5s
  timeout: 5s
  retries: 10
```

### 4. Dependency Management
MS containers wait for DB to be healthy:
```yaml
depends_on:
  user-db:
    condition: service_healthy
```

### 5. Network Communication
All containers on same network can communicate:
- MS connects to DB by container name
- Services connect to each other via Eureka

---

## 🚀 Deployment Commands

### Each Team Member

```bash
# Run MS + DB + Volume
docker-compose -f docker-compose.[service].yml up -d

# Check containers
docker ps

# Expected output (example for User):
# CONTAINER ID   IMAGE                  STATUS
# abc123         autohub-user:latest    Up 2 minutes
# def456         postgres:16-alpine     Up 2 minutes

# Check volumes
docker volume ls

# Expected output:
# DRIVER    VOLUME NAME
# local     user-postgres-data
```

### Stop and Clean

```bash
# Stop containers (data preserved in volumes)
docker-compose -f docker-compose.[service].yml down

# Stop and remove volumes (data deleted)
docker-compose -f docker-compose.[service].yml down -v
```

---

## 📝 Verification Steps

### 1. Verify Database Container

```bash
# Check database is running
docker ps | grep db

# Check database is healthy
docker exec autohub-user-db pg_isready -U autohub -d autohub_user

# Should output: autohub_user is accepting connections
```

### 2. Verify Volume Exists

```bash
docker volume ls | grep postgres-data

# Should show: user-postgres-data
```

### 3. Verify MS Container

```bash
docker ps | grep autohub-user

# Check logs
docker logs autohub-user

# Test health endpoint
curl http://localhost:8081/actuator/health
```

### 4. Verify Data Persistence

```bash
# Add some data via API
curl -X POST http://localhost:8081/api/users -d '{"username":"test"}'

# Stop containers
docker-compose -f docker-compose.user.yml down

# Start again
docker-compose -f docker-compose.user.yml up -d

# Data should still be there
curl http://localhost:8081/api/users
```

---

## 🎯 Why This Pattern?

### Advantages

1. **Modularity**: Each component is independent
2. **Scalability**: Scale MS independently from DB
3. **Isolation**: DB issues don't affect other services
4. **Persistence**: Volumes ensure data survives
5. **Testing**: Easy to test with fresh DB containers
6. **Backup**: Can backup/restore individual databases

### Matches Professor's Requirements

✅ Each MS in a container
✅ Each database in a container
✅ Each component in a container
✅ Volumes for persistence
✅ Matches original Backend/docker-compose.yml pattern

---

## 📚 Related Documentation

- [DISTRIBUTED_DEPLOYMENT.md](DISTRIBUTED_DEPLOYMENT.md) - Full deployment guide
- [QUICK_START_DISTRIBUTED.md](QUICK_START_DISTRIBUTED.md) - Quick start
- [DOCKERHUB_SETUP.md](DOCKERHUB_SETUP.md) - DockerHub guide
