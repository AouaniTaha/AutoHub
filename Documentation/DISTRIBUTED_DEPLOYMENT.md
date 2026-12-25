# Distributed Deployment Guide - AutoHub

## Overview
This guide explains how to deploy the AutoHub microservices across multiple machines, where each team member runs their assigned microservice in Docker containers, accessible online.

---

## Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                    DISTRIBUTED ARCHITECTURE                   │
├─────────────────────────────────────────────────────────────┤
│                                                               │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐      │
│  │  Machine 1   │  │  Machine 2   │  │  Machine 3   │      │
│  │  Taha        │  │  Mohamed Ali │  │  Emir        │      │
│  │  User (8081) │  │  Vehicle     │  │  Listings    │      │
│  │  Docker      │  │  (8082)      │  │  (8083)      │      │
│  └──────────────┘  └──────────────┘  └──────────────┘      │
│                                                               │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐      │
│  │  Machine 4   │  │  Machine 5   │  │  Machine 6   │      │
│  │  Adem        │  │  Oussama     │  │  Oussema     │      │
│  │  Appoint.    │  │  Garage      │  │  Order       │      │
│  │  (8084)      │  │  (8085)      │  │  (8086)      │      │
│  │  Docker      │  │  Docker      │  │  Payment     │      │
│  └──────────────┘  └──────────────┘  │  (8087)      │      │
│                                       └──────────────┘      │
│                                                               │
│  ┌──────────────────────────────────────────────────────┐   │
│  │  SHARED INFRASTRUCTURE (Cloud or Dedicated Machine)  │   │
│  │  ┌──────────┐  ┌──────────┐  ┌──────────┐          │   │
│  │  │ Eureka   │  │ Gateway  │  │ RabbitMQ │          │   │
│  │  │ 8761/8762│  │ 8090     │  │ 5672     │          │   │
│  │  └──────────┘  └──────────┘  └──────────┘          │   │
│  │  ┌──────────┐  ┌──────────┐                         │   │
│  │  │ Keycloak │  │ Databases│                         │   │
│  │  │ 8180     │  │ (each MS)│                         │   │
│  │  └──────────┘  └──────────┘                         │   │
│  └──────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────┘
```

---

## Team Member Assignments

| Member | Machine | Service | Port | Public IP |
|--------|---------|---------|------|------------|
| Taha Aouini | Machine 1 | User | 8081 | TBD |
| Mohamed Ali Abidi | Machine 2 | Vehicle | 8082 | TBD |
| Emir Kefi | Machine 3 | Listings | 8083 | TBD |
| Adem Brinsi | Machine 4 | Appointement | 8084 | TBD |
| Oussama Belgacem | Machine 5 | Garage | 8085 | TBD |
| Oussema Trabelsi | Machine 6 | Order + Payment | 8086, 8087 | TBD |

---

## Prerequisites for Each Team Member

### 1. Get Public IP or Domain

Each member needs a way to make their service accessible online:

**Option A: Public IP with Port Forwarding**
1. Find your public IP: https://whatismyip.com
2. Configure port forwarding on your router:
   - Forward port 8081 to your machine (for User service)
   - Forward port 8082 to your machine (for Vehicle service)
   - etc.

**Option B: Dynamic DNS Service**
1. Use services like:
   - no-ip.com (free)
   - duckdns.org (free)
   - dyndns.com (paid)
2. Get a domain like: `yourname.duckdns.org`
3. Configure port forwarding

**Option C: Cloud Deployment**
1. Deploy your service to cloud (AWS EC2, GCP, Azure)
2. Use cloud public IP

### 2. Install Docker

```bash
# Windows/Mac
# Download from https://docker.com

# Linux
curl -fsSL https://get.docker.com -o get-docker.sh
sudo sh get-docker.sh
```

### 3. Install PostgreSQL (for services that need it)

```bash
# Ubuntu/Debian
sudo apt update
sudo apt install postgresql postgresql-contrib

# Windows
# Download from https://postgresql.org/download/windows/
```

### 4. Firewall Configuration

Open required ports:
```bash
# Linux (UFW)
sudo ufw allow 8081/tcp
sudo ufw allow 8082/tcp
# ... etc for your service port

# Windows Firewall
# Add inbound rule for your service port
```

---

## Step-by-Step Deployment

### Step 1: Configure Environment Variables

Each member should:

1. Copy the template `.env` file for their service:
   - User: `Backend/User/.env.user`
   - Vehicle: `Backend/Vehicle/.env.vehicle`
   - etc.

2. Update the values:
   ```bash
   # Example for User service
   MY_PUBLIC_IP=your-public-ip-or-domain
   MY_PUBLIC_PORT=8081
   EUREKA_1_URL=http://shared-eureka-ip:8761/eureka
   EUREKA_2_URL=http://shared-eureka-ip:8762/eureka
   # ... other values
   ```

3. Update the shared `.env.distributed` file with all team members' IPs

### Step 2: Build Docker Image

Each member builds their service image:

```bash
cd Backend/[YourService]
docker build -t autohub/[your-service]:latest .
```

Example for User service:
```bash
cd Backend/User
docker build -t autohub/user:latest .
```

### Step 3: Run Container with Environment Variables

```bash
docker run -d \
  --name autohub-[service] \
  -p [PORT]:[PORT] \
  --env-file .env.[service] \
  autohub/[service]:latest
```

Example for User service:
```bash
docker run -d \
  --name autohub-user \
  -p 8081:8081 \
  --env-file .env.user \
  autohub/user:latest
```

### Step 4: Verify Service is Accessible

```bash
# Test locally
curl http://localhost:8081/actuator/health

# Test from other machine
curl http://YOUR_PUBLIC_IP:8081/actuator/health
```

### Step 5: Verify Registration in Eureka

1. Open Eureka dashboard: `http://shared-eureka-ip:8761`
2. Verify your service is registered with your public IP

---

## Shared Infrastructure Setup

One team member (or cloud provider) sets up the shared infrastructure:

### Option A: Docker Compose (Recommended)

```bash
cd Backend
docker-compose -f docker-compose.shared.yml up -d
```

### Option B: Cloud Services

Deploy each component to cloud:
- **Eureka**: AWS EC2, GCP Compute Engine, or Azure VM
- **RabbitMQ**: AWS MQ, Google Pub/Sub, or Azure Service Bus
- **Keycloak:**
  - AWS: Use Cognito or deploy Keycloak on EC2
  - GCP: Use Identity Platform or deploy on GKE
  - Azure: Use Azure AD or deploy on AKS

---

## Network Configuration

### Option 1: Public IPs (Simplest)

Each service uses its public IP directly:
- User: `http://user-public-ip:8081`
- Vehicle: `http://vehicle-public-ip:8082`
- etc.

### Option 2: VPN (More Secure)

Set up a VPN using:
- **Tailscale** (recommended - easy setup)
- **WireGuard**
- **OpenVPN**

With VPN, services use internal VPN IPs.

### Option 3: Docker Overlay Network

For Docker containers across machines:

```bash
# On all machines
docker swarm init

# On manager machine
docker network create --driver overlay autohub-net

# Join other machines to swarm
docker swarm join --token <token> manager-ip:2377
```

---

## Docker Compose for Each Service

### User Service (Machine 1)

Create `docker-compose.user.yml`:

```yaml
version: '3.8'

services:
  user-db:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: autohub_user
      POSTGRES_USER: autohub
      POSTGRES_PASSWORD: autohub
    volumes:
      - user-db-data:/var/lib/postgresql/data
    networks:
      - autohub-net

  user:
    build: ./Backend/User
    image: autohub/user:latest
    container_name: autohub-user
    ports:
      - "8081:8081"
    env_file:
      - Backend/User/.env.user
    environment:
      - SPRING_PROFILES_ACTIVE=distributed
    depends_on:
      - user-db
    networks:
      - autohub-net
    restart: unless-stopped

volumes:
  user-db-data:

networks:
  autohub-net:
    driver: bridge
```

Run:
```bash
docker-compose -f docker-compose.user.yml up -d
```

Repeat similar setup for each service on their respective machines.

---

## Testing Distributed Deployment

### 1. Check Eureka Registration

Open Eureka dashboard and verify all services registered:
```
http://shared-eureka-ip:8761
```

Expected services:
- USER - `user-public-ip:8081`
- VEHICLES - `vehicle-public-ip:8082`
- LISTINGS - `listings-public-ip:8083`
- APPOINTMENT - `appointment-public-ip:8084`
- GARAGE - `garage-public-ip:8085`
- ORDER - `order-public-ip:8086`
- PAYMENT - `payment-public-ip:8087`

### 2. Test Gateway Routing

```bash
# Test User service via Gateway
curl http://gateway-public-ip:8090/api/users

# Test Vehicle service via Gateway
curl http://gateway-public-ip:8090/api/vehicles

# Test Listings service via Gateway
curl http://gateway-public-ip:8090/api/listings
```

### 3. Test Direct Service Access

```bash
# From any machine
curl http://user-public-ip:8081/actuator/health
curl http://vehicle-public-ip:8082/actuator/health
curl http://listings-public-ip:8083/actuator/health
```

### 4. Test Inter-Service Communication

Each service should be able to communicate via Eureka discovery:
- Order → User, Listings, Payment
- Listings → Vehicle, Order, Payment
- etc.

---

## Troubleshooting

### Service Not Registering in Eureka

**Problem:** Service doesn't appear in Eureka dashboard

**Solutions:**
1. Check Eureka URLs in `.env` file
2. Verify Eureka is accessible:
   ```bash
   curl http://shared-eureka-ip:8761/eureka
   ```
3. Check service logs:
   ```bash
   docker logs autohub-user
   ```
4. Verify firewall allows outbound connections

### Services Can't Communicate

**Problem:** Service A can't call Service B

**Solutions:**
1. Verify both services registered in Eureka
2. Check service names match exactly (case-sensitive)
3. Test direct connection:
   ```bash
   curl http://service-b-public-ip:port/actuator/health
   ```
4. Check network connectivity between machines

### Public IP Not Accessible

**Problem:** Service not accessible from outside

**Solutions:**
1. Verify port forwarding configured on router
2. Check firewall allows inbound connections
3. Test from external network (use mobile data)
4. Verify public IP hasn't changed (use dynamic DNS)

### RabbitMQ Connection Issues

**Problem:** Services can't connect to RabbitMQ

**Solutions:**
1. Verify RabbitMQ is running:
   ```bash
   curl http://rabbitmq-public-ip:15672
   ```
2. Check RabbitMQ firewall allows connections
3. Verify credentials in `.env` files
4. Check RabbitMQ management UI for connection errors

---

## Security Considerations

### 1. Use HTTPS (Recommended)

For production, use HTTPS with SSL certificates:
- Let's Encrypt (free)
- Cloudflare SSL
- AWS Certificate Manager

### 2. Secure Database Connections

- Use strong passwords
- Enable SSL for database connections
- Restrict database access to specific IPs

### 3. Keycloak Security

- Use strong admin password
- Enable HTTPS for Keycloak
- Configure proper realms and clients
- Use secure token validation

### 4. Network Security

- Use VPN for internal communication
- Configure firewall rules
- Use security groups (cloud)
- Monitor access logs

---

## Monitoring

### Health Checks

Each service exposes Actuator endpoints:
```bash
curl http://service-ip:port/actuator/health
curl http://service-ip:port/actuator/metrics
```

### Centralized Monitoring

Consider using:
- Prometheus + Grafana
- ELK Stack (Elasticsearch, Logstash, Kibana)
- Datadog
- New Relic

---

## Backup and Recovery

### Database Backups

Each service should backup its database:

```bash
# PostgreSQL backup
pg_dump -U autohub autohub_user > backup.sql

# Restore
psql -U autohub autohub_user < backup.sql
```

### Container Backup

```bash
# Export container
docker export autohub-user > user-container.tar

# Import container
docker import user-container.tar autohub-user:latest
```

---

## Scaling

### Horizontal Scaling

To add more instances of a service:

1. Build additional container
2. Use different port
3. Register with same service name in Eureka
4. Load balancer will distribute traffic

Example - Second User instance:
```bash
docker run -d \
  --name autohub-user-2 \
  -p 8088:8081 \
  --env-file .env.user \
  -e SERVER_PORT=8088 \
  autohub/user:latest
```

---

## Cost Optimization

### Cloud Costs

- Use spot instances for non-critical services
- Auto-scale based on traffic
- Use reserved instances for long-running services
- Monitor and optimize resource usage

### Alternative: Free Tier Cloud Providers

- Oracle Cloud Free Tier (always free)
- AWS Free Tier (12 months)
- GCP Free Tier ($300 credit)
- Azure Free Tier (12 months)

---

## Checklist for Each Team Member

Before going live, verify:

- [ ] Public IP or domain configured
- [ ] Port forwarding configured (if using home network)
- [ ] Docker installed and running
- [ ] Service database created and accessible
- [ ] `.env` file configured with correct values
- [ ] Docker image built successfully
- [ ] Container running and accessible locally
- [ ] Service accessible from public IP
- [ ] Service registered in Eureka
- [ ] Health endpoint responding
- [ ] Logs show no errors
- [ ] Firewall configured correctly

---

## Emergency Procedures

### Service Down

1. Check container status:
   ```bash
   docker ps
   docker logs autohub-[service]
   ```

2. Restart container:
   ```bash
   docker restart autohub-[service]
   ```

3. If restart fails, rebuild:
   ```bash
   docker-compose -f docker-compose.[service].yml up -d --build
   ```

### Eureka Down

1. If one Eureka instance down, other should handle
2. Restart failed instance:
   ```bash
   docker restart autohub-eureka
   ```

3. Check peer configuration in application.properties

### Database Down

1. Check database service status
2. Verify database connection string
3. Check database logs
4. Restore from backup if needed

---

## Support

For issues:
1. Check logs: `docker logs <container-name>`
2. Check Eureka dashboard
3. Test direct connections
4. Verify network connectivity
5. Contact team lead for infrastructure issues

---

**Note:** This is a distributed deployment setup. Each team member is responsible for their service's availability. Coordinate with the team for infrastructure maintenance and updates.
