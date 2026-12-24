# AutoHub Microservices Architecture Documentation

## Overview

This project implements a microservices architecture with:
- **Eureka Server**: Service Discovery (Port 8761)
- **Gateway**: API Gateway with load balancing and circuit breaker (Port 8080)
- **User Service**: User management microservice (Port 8081)
- **Vehicle Service**: Vehicle management microservice (Port 8082)

## Architecture Diagram

```
Client → Gateway (8080) → [Load Balancer] → User Service (8081)
                              ↓
                         [Load Balancer] → Vehicle Service (8082)
                              ↓
                         [Circuit Breaker] → Fallback
                              ↓
                         Eureka Server (8761)
```

## Prerequisites

- Java 17
- Maven 3.x
- PostgreSQL (for Vehicle service)
- Internet connection (for Maven dependencies)

## Service Configuration

### 1. Eureka Server (Port 8761)

**Location**: `Backend/eureka-server`

**Configuration**: `application.properties`
- Port: 8761
- Self-registration: disabled (it's the server)
- Actuator endpoints: health, info, metrics

**Start Command**:
```bash
cd Backend/eureka-server
mvn spring-boot:run
```

**Access**: http://localhost:8761

### 2. Gateway (Port 8080)

**Location**: `Backend/Gateway`

**Configuration**: `application.yml`

**Features**:
- Service Discovery via Eureka
- Load Balancing with custom algorithms
- Circuit Breaker with Resilience4j
- Unified Swagger documentation

**Load Balancing Algorithms**:
- **User Service**: Random algorithm (distributes requests randomly across instances)
- **Vehicle Service**: Least Requests algorithm (routes to the instance with the fewest previous selections since Gateway startup)

**Circuit Breaker Configuration**:
- Sliding window size: 5
- Minimum number of calls: 3
- Failure rate threshold: 50%
- Wait duration in open state: 10s
- Permitted calls in half-open state: 2

**Start Command**:
```bash
cd Backend/Gateway
mvn spring-boot:run
```

**Access**: http://localhost:8080

### 3. User Service (Port 8081)

**Location**: `Backend/User`

**Configuration**: `application.properties`
- Port: 8081
- Service name: `user`
- Eureka client: enabled
- Swagger UI: enabled

**Start Command**:
```bash
cd Backend/User
mvn spring-boot:run
```

**Direct Access**: http://localhost:8081
**Via Gateway**: http://localhost:8080/user/**

### 4. Vehicle Service (Port 8082)

**Location**: `Backend/Vehicle`

**Configuration**: `application.properties`
- Port: 8082
- Service name: `vehicles`
- Eureka client: enabled
- Database: PostgreSQL (autohub_vehicle)
- Swagger UI: enabled

**Database Setup**:
```sql
CREATE DATABASE autohub_vehicle;
```

**Start Command**:
```bash
cd Backend/Vehicle
mvn spring-boot:run
```

**Direct Access**: http://localhost:8082
**Via Gateway**: http://localhost:8080/vehicles/**

## Startup Sequence

1. **Start Eureka Server** (must be first)
   ```bash
   cd Backend/eureka-server
   mvn spring-boot:run
   ```

2. **Start Gateway** (second)
   ```bash
   cd Backend/Gateway
   mvn spring-boot:run
   ```

3. **Start Microservices** (any order)
   ```bash
   # Terminal 1
   cd Backend/User
   mvn spring-boot:run
   
   # Terminal 2
   cd Backend/Vehicle
   mvn spring-boot:run
   ```

## Testing with Postman

### Important: All requests must go through the Gateway (Port 8080)

### Example Endpoints via Gateway:

**User Service Endpoints**:
- GET http://localhost:8080/user/api/users
- POST http://localhost:8080/user/api/users
- GET http://localhost:8080/user/api/users/{id}

**Vehicle Service Endpoints**:
- GET http://localhost:8080/vehicles/api/vehicles
- POST http://localhost:8080/vehicles/api/vehicles
- GET http://localhost:8080/vehicles/api/brands
- GET http://localhost:8080/vehicles/api/models

### Verification Steps:

1. **Check Eureka Dashboard**
   - Open: http://localhost:8761
   - Verify all services are registered with their ports
   - Take a screenshot showing:
     - GATEWAY (8080)
     - USER (8081)
     - VEHICLES (8082)

2. **Test Gateway Routing**
   - Test User service via Gateway:
     ```http
     GET http://localhost:8080/user/api/users
     ```
   - Test Vehicle service via Gateway:
     ```http
     GET http://localhost:8080/vehicles/api/vehicles
     ```
   - Take screenshots of successful responses

## Running Multiple Instances for Load Balancing Tests

### Testing Random Load Balancing (User Service)

1. **Start first User instance** (default port 8081):
   ```bash
   cd Backend/User
   mvn spring-boot:run
   ```

2. **Start second User instance** (port 8083):
   ```bash
   cd Backend/User
   mvn spring-boot:run -Dserver.port=8083
   ```

3. **Start third User instance** (port 8084):
   ```bash
   cd Backend/User
   mvn spring-boot:run -Dserver.port=8084
   ```

4. **Verify in Eureka**: Check that 3 instances of USER service are registered

5. **Test Random Load Balancing**:
   ```http
   GET http://localhost:8080/user/api/users
   ```
   - Send multiple requests
   - Observe that requests are distributed randomly across instances
   - Check logs of each instance to see which one handles each request

### Testing Least Requests Load Balancing (Vehicle Service)

1. **Start first Vehicle instance** (default port 8082):
   ```bash
   cd Backend/Vehicle
   mvn spring-boot:run
   ```

2. **Start second Vehicle instance** (port 8085):
   ```bash
   cd Backend/Vehicle
   mvn spring-boot:run -Dserver.port=8085
   ```

3. **Verify in Eureka**: Check that 2 instances of VEHICLES service are registered

4. **Test Least Requests Load Balancing**:
   ```http
   GET http://localhost:8080/vehicles/api/vehicles
   ```
   - Send multiple requests
   - Observe that requests are routed to the instance with fewer previous selections
   - This algorithm tracks request selections since Gateway startup; it does not measure active connections

## Circuit Breaker Testing

### Setup:

1. Ensure all services are running
2. Gateway is configured with CircuitBreaker on both routes

### Test Circuit Breaker on User Service:

1. **Stop User Service**:
   - Kill the User service process
   - Wait for Eureka to detect the service is down

2. **Test Fallback**:
   ```http
   GET http://localhost:8080/user/api/users
   ```
   - Expected response: 503 Service Unavailable
   - Response body: `{"message": "The requested microservice is temporarily unavailable."}`

3. **Restart User Service**:
   - Start User service again
   - Wait for it to register in Eureka
   - Test again - should work normally

### Test Circuit Breaker on Vehicle Service:

1. **Stop Vehicle Service**
2. **Test Fallback**:
   ```http
   GET http://localhost:8080/vehicles/api/vehicles
   ```
   - Expected response: 503 Service Unavailable
   - Response body: `{"message": "The requested microservice is temporarily unavailable."}`

3. **Restart Vehicle Service**

## Unified Swagger Documentation

### Access Unified Swagger UI:

1. **Open**: http://localhost:8080/swagger-ui.html

2. **Features**:
   - Shows all microservice APIs in one place
   - User service endpoints
   - Vehicle service endpoints
   - Can test endpoints directly from Swagger UI

3. **Take a screenshot** of the unified Swagger portal showing both services

## Port Summary

| Service | Default Port | Description |
|---------|--------------|-------------|
| Eureka Server | 8761 | Service Discovery |
| Gateway | 8080 | API Gateway (Single entry point) |
| User Service | 8081 | User Management |
| Vehicle Service | 8082 | Vehicle Management |
| User Service (Instance 2) | 8083 | For load balancing test |
| User Service (Instance 3) | 8084 | For load balancing test |
| Vehicle Service (Instance 2) | 8085 | For load balancing test |

## Troubleshooting

### Services not registering in Eureka:
- Ensure Eureka Server is running first
- Check Eureka URL in application.properties
- Verify network connectivity

### Gateway not routing:
- Ensure Gateway is registered in Eureka
- Check service names in Gateway configuration match Eureka service names
- Verify load balancer configurations

### Circuit Breaker not triggering:
- Adjust failure rate threshold in Gateway configuration
- Ensure minimum number of calls is reached
- Check Resilience4j configuration

### Database connection issues (Vehicle Service):
- Ensure PostgreSQL is running
- Check database credentials in application.properties
- Verify database exists: `autohub_vehicle`

## Screenshots Required

For your lab session, you need to capture:

1. **Eureka Dashboard**: Showing all registered services with their ports
2. **Postman Test - User Service**: Successful request via Gateway
3. **Postman Test - Vehicle Service**: Successful request via Gateway
4. **Load Balancing Test**: Multiple instances of User service in Eureka
5. **Circuit Breaker Test**: Fallback response when service is down
6. **Unified Swagger UI**: Showing both microservice APIs

## Team Notes

- Each team member should have the same setup
- Use the same port configuration to avoid conflicts
- Test on each member's machine before the session
- Ensure PostgreSQL is installed and configured on all machines
- Document any machine-specific configurations
