# Quick Start Guide - Distributed Deployment

## 🏗️ Architecture Pattern

**Important**: Each microservice follows this pattern:
- **MS Container** - The Spring Boot microservice
- **DB Container** - Separate database container (PostgreSQL/MySQL/H2)
- **Volume** - Persistent storage for database data

Example for User service:
```
autohub-user (container) → autohub-user-db (container) → user-postgres-data (volume)
```

---

## 🚀 For Each Team Member

### Step 1: Get Your Public IP

```bash
# Check your public IP
curl ifconfig.me
# OR visit: https://whatismyip.com
```

### Step 2: Configure Port Forwarding (Home Network)

1. Access your router: http://192.168.1.1 (or your router IP)
2. Find "Port Forwarding" or "NAT" section
3. Forward your service port to your machine:
   - Taha: Forward 8081 to your machine
   - Mohamed Ali: Forward 8082 to your machine
   - Emir: Forward 8083 to your machine
   - Adem: Forward 8084 to your machine
   - Oussama: Forward 8085, 8086, 8087 to your machine

### Step 3: Update .env File

Edit the root `.env` file with shared infrastructure IPs:
```bash
# If running shared infrastructure on a specific machine
EUREKA_URLS=http://shared-infrastructure-ip:8761/eureka,http://shared-infrastructure-ip:8762/eureka
RABBITMQ_HOST=shared-infrastructure-ip
KEYCLOAK_ISSUER_URI=http://shared-infrastructure-ip:8180/realms/autohub
```

### Step 4: Run Your Service (MS + DB + Volume)

Each docker-compose file automatically:
- Creates a database container
- Creates a volume for persistence
- Creates the microservice container
- Links them together

```bash
# Taha - User Service (User + PostgreSQL DB + Volume)
docker-compose -f docker-compose.user.yml up -d

# Mohamed Ali - Vehicle Service (Vehicle + H2 + Volume)
docker-compose -f docker-compose.vehicle.yml up -d

# Emir - Listings Service (Listings + PostgreSQL DB + Volume)
docker-compose -f docker-compose.listings.yml up -d

# Adem - Appointement Service (Appointement + PostgreSQL DB + Volume)
docker-compose -f docker-compose.appointement.yml up -d

# Oussama - Garage Service (Garage + MySQL DB + Volume)
docker-compose -f docker-compose.garage.yml up -d

# Oussama - Order + Payment Services (2 MS + 2 PostgreSQL DBs + 2 Volumes)
docker-compose -f docker-compose.order-payment.yml up -d
```

### Step 5: Verify

```bash
# Check all containers running (should show MS + DB)
docker ps

# Example output for User service:
# autohub-user-db (PostgreSQL container)
# autohub-user (User service container)

# Check logs
docker logs autohub-user
docker logs autohub-user-db

# Test health endpoint
curl http://localhost:YOUR_PORT/actuator/health

# Test from another machine (use your public IP)
curl http://YOUR_PUBLIC_IP:YOUR_PORT/actuator/health
```

---

## 🏢 For Shared Infrastructure

One team member (or cloud) runs:

```bash
docker-compose -f docker-compose.shared.yml up -d
```

This starts containers with volumes:
- **Eureka Server 1** (8761) + eureka-data volume
- **Eureka Server 2** (8762)
- **RabbitMQ** (5672, 15672) + rabbitmq-data volume
- **Keycloak** (8180) + keycloak-data volume
- **Gateway** (8090)

---

## ✅ Verification Checklist

### Shared Infrastructure
- [ ] RabbitMQ container running: `docker ps | grep rabbitmq`
- [ ] RabbitMQ volume created: `docker volume ls | grep rabbitmq`
- [ ] Keycloak container running: `docker ps | grep keycloak`
- [ ] Keycloak volume created: `docker volume ls | grep keycloak`
- [ ] Eureka dashboards accessible: http://eureka-ip:8761 and :8762
- [ ] Gateway accessible: http://gateway-ip:8090

### Each Team Member
- [ ] Database container running (e.g., autohub-user-db)
- [ ] Database volume created (e.g., user-postgres-data)
- [ ] Microservice container running (e.g., autohub-user)
- [ ] Public IP accessible from outside
- [ ] Port forwarding configured
- [ ] Service registered in Eureka
- [ ] Health endpoint responding

---

## 📊 Container Pattern Summary

| Service | MS Container | DB Container | Volume | DB Type |
|---------|--------------|--------------|--------|---------|
| User | autohub-user | autohub-user-db | user-postgres-data | PostgreSQL |
| Vehicle | autohub-vehicles | - | vehicle-h2-data | H2 (in-memory) |
| Listings | autohub-listings | autohub-listings-db | listings-postgres-data | PostgreSQL |
| Appointement | autohub-appointement | autohub-appointment-db | appointment-postgres-data | PostgreSQL |
| Garage | autohub-garage | autohub-garage-db | garage-mysql-data | MySQL |
| Order | autohub-order | autohub-order-db | order-postgres-data | PostgreSQL |
| Payment | autohub-payment | autohub-payment-db | payment-postgres-data | PostgreSQL |

---

## 🔧 Troubleshooting

### Database Container Not Starting

```bash
# Check database logs
docker logs autohub-user-db

# Check volume exists
docker volume ls | grep user-postgres

# Restart database
docker restart autohub-user-db
```

### Service Can't Connect to Database

```bash
# Verify both containers on same network
docker network inspect autohub-network

# Check database is healthy
docker exec autohub-user-db pg_isready -U autohub -d autohub_user
```

### Volume Not Persisting Data

```bash
# Check volume
docker volume inspect user-postgres-data

# Stop and restart to test persistence
docker-compose -f docker-compose.user.yml down
docker-compose -f docker-compose.user.yml up -d
# Data should still be there
```

---

## 📚 Full Documentation

See [DISTRIBUTED_DEPLOYMENT.md](DISTRIBUTED_DEPLOYMENT.md) for detailed instructions.
