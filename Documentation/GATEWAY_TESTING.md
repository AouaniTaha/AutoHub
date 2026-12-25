# Gateway Testing Guide

## Overview
This document provides step-by-step instructions for testing the API Gateway, including routing, load balancing, and circuit breaker functionality.

---

## 1. Eureka Dashboard Verification

### Step 1: Start Eureka Servers

**First Instance (Port 8761):**
```bash
cd Backend/eureka-server
mvn spring-boot:run
```

**Second Instance (Port 8762):**
```bash
cd Backend/eureka-server
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8762 --spring.profiles.active=instance2
```

### Step 2: Verify Both Instances

Open in browser:
- http://localhost:8761
- http://localhost:8762

### 📸 SCREENSHOT 1: Eureka Dashboard (Instance 1)
> **Location**: Add screenshot here showing Eureka Server 1 dashboard
> **Expected**: All microservices registered with their instance IDs

### 📸 SCREENSHOT 2: Eureka Dashboard (Instance 2)
> **Location**: Add screenshot here showing Eureka Server 2 dashboard
> **Expected**: Same services registered (replica of instance 1)

### 📸 SCREENSHOT 3: Eureka Dashboard - Port Numbers
> **Location**: Add screenshot here with visible port numbers for all services
> **Expected**: Show ports (8081, 8082, 8083, 8084, 8085, 8086, 8087, 8090)

---

## 2. Gateway Routing Tests

### Step 1: Start Gateway

```bash
cd Backend/Gateway
mvn spring-boot:run
```

### Step 2: Start Microservices

Start at least the following services:
- User (8081)
- Vehicle (8082)
- Listings (8083)

### Step 3: Test Routing via Postman

### Test 1: User Service

**Request:**
```http
GET http://localhost:8090/api/users
```

**Headers:**
```
Content-Type: application/json
```

**Expected Response:**
```json
[
  {
    "id": 1,
    "username": "user1",
    "email": "user1@example.com",
    ...
  }
]
```

### 📸 SCREENSHOT 4: Postman Test - User Service via Gateway
> **Location**: Add screenshot here
> **Show**: Request URL (localhost:8090), Response body (200 OK)

### Test 2: Vehicle Service

**Request:**
```http
GET http://localhost:8090/api/vehicles
```

**Expected Response:**
```json
[
  {
    "id": 1,
    "brand": "Toyota",
    "model": "Corolla",
    ...
  }
]
```

### 📸 SCREENSHOT 5: Postman Test - Vehicle Service via Gateway
> **Location**: Add screenshot here
> **Show**: Request URL (localhost:8090), Response body (200 OK)

### Test 3: Listings Service

**Request:**
```http
GET http://localhost:8090/api/listings
```

**Expected Response:**
```json
[
  {
    "id": 1,
    "title": "Moteur Toyota",
    "price": 500.00,
    ...
  }
]
```

### 📸 SCREENSHOT 6: Postman Test - Listings Service via Gateway
> **Location**: Add screenshot here
> **Show**: Request URL (localhost:8090), Response body (200 OK)

### Test 4: Other Services

Test at least one endpoint for each remaining service:
- Payments: `GET http://localhost:8090/api/payments`
- Appointments: `GET http://localhost:8090/api/appointments`
- Orders: `GET http://localhost:8090/api/orders`
- Garages: `GET http://localhost:8090/api/garages`

### 📸 SCREENSHOT 7: Postman Test - All Services Summary
> **Location**: Add screenshot here showing a collection of successful tests
> **Show**: Multiple successful requests via Gateway

---

## 3. Load Balancing Tests

### Step 1: Start Multiple Instances

**Vehicle Service - Instance 1 (Port 8082):**
```bash
cd Backend/Vehicle
mvn spring-boot:run
```

**Vehicle Service - Instance 2 (Port 8087):**
```bash
cd Backend/Vehicle
mvn spring-boot:run -Dspring-boot.run.arguments=--spring.profiles.active=instance2
```

**Listings Service - Instance 1 (Port 8083):**
```bash
cd Backend/Listings
mvn spring-boot:run
```

**Listings Service - Instance 2 (Port 8093):**
```bash
cd Backend/Listings
mvn spring-boot:run -Dspring-boot.run.arguments=--spring.profiles.active=instance2
```

### Step 2: Verify in Eureka

Open http://localhost:8761 and verify:
- 2 instances of `VEHICLES` service
- 2 instances of `LISTINGS` service

### 📸 SCREENSHOT 8: Eureka - Multiple Instances
> **Location**: Add screenshot here
> **Show**: 2 instances of Vehicles (ports 8082, 8087) and 2 instances of Listings (ports 8083, 8093)

### Step 3: Test Random Load Balancing (Vehicles)

Send multiple requests to Vehicle service:
```http
GET http://localhost:8090/api/vehicles
```

Send 10+ requests and observe in the service logs that requests are distributed randomly between the two instances.

### 📸 SCREENSHOT 9: Load Balancing Test - Random
> **Location**: Add screenshot here
> **Show**: Terminal logs from both Vehicle instances showing request distribution

### Step 4: Test FirstAvailable Load Balancing (Listings)

Send multiple requests to Listings service:
```http
GET http://localhost:8090/api/listings
```

Observe that requests always go to the first available instance.

### 📸 SCREENSHOT 10: Load Balancing Test - FirstAvailable
> **Location**: Add screenshot here
> **Show**: Terminal logs showing requests routing to first instance

---

## 4. Circuit Breaker Tests

### Step 1: Verify Circuit Breaker Configuration

Check Gateway configuration includes:
- Resilience4j dependency in pom.xml ✅
- Circuit breaker filters in application.yml ✅
- Fallback endpoints configured ✅

### Step 2: Test Normal Operation

```http
GET http://localhost:8090/api/vehicles
```

**Expected:** 200 OK with vehicle data

### Step 3: Stop Vehicle Service

Stop the Vehicle service process or use:
```bash
# Find and kill the process
```

### Step 4: Test Circuit Breaker Activation

Wait 10-15 seconds for circuit to open, then test:
```http
GET http://localhost:8090/api/vehicles
```

**Expected Response (503 Service Unavailable):**
```json
{
  "status": "SERVICE_UNAVAILABLE",
  "service": "vehicles",
  "message": "Service 'vehicles' is currently unavailable. Please try again later.",
  "timestamp": "2024-12-24T10:30:00Z"
}
```

### 📸 SCREENSHOT 11: Circuit Breaker - Fallback Response
> **Location**: Add screenshot here
> **Show**: Postman request returning 503 with fallback message

### Step 5: Test Listings Circuit Breaker

Stop Listings service and test:
```http
GET http://localhost:8090/api/listings
```

**Expected Response (503):**
```json
{
  "status": "SERVICE_UNAVAILABLE",
  "service": "listings",
  "message": "Service 'listings' is currently unavailable. Please try again later.",
  "timestamp": "2024-12-24T10:35:00Z"
}
```

### 📸 SCREENSHOT 12: Circuit Breaker - Listings Fallback
> **Location**: Add screenshot here
> **Show**: Postman request to listings returning 503

### Step 6: Restart Services and Verify Recovery

Restart Vehicle and Listings services, wait for them to register in Eureka, then test again.

**Expected:** Services return to normal operation (200 OK)

### 📸 SCREENSHOT 13: Circuit Breaker - Recovery
> **Location**: Add screenshot here
> **Show**: Successful requests after service restart

---

## 5. Unified Swagger Documentation

### Step 1: Access Swagger UI

Open in browser:
```
http://localhost:8090/swagger-ui.html
```

### Step 2: Verify All Services Listed

The unified Swagger should show:
- Listings API
- Payments API
- Vehicles API
- Appointments API
- Orders API
- Garages API
- Users API

### 📸 SCREENSHOT 14: Unified Swagger UI
> **Location**: Add screenshot here
> **Show**: Complete Swagger portal with all 7 microservice APIs visible

### Step 3: Test an Endpoint from Swagger

1. Expand one of the service sections (e.g., Vehicles)
2. Click on an endpoint (e.g., GET /api/vehicles)
3. Click "Try it out"
4. Click "Execute"

### 📸 SCREENSHOT 15: Swagger - Endpoint Test
> **Location**: Add screenshot here
> **Show**: Swagger UI with executed endpoint and response

---

## 6. Summary Checklist

Before validation session, ensure you have:

- [ ] SCREENSHOT 1: Eureka Dashboard Instance 1
- [ ] SCREENSHOT 2: Eureka Dashboard Instance 2
- [ ] SCREENSHOT 3: Eureka with Port Numbers
- [ ] SCREENSHOT 4: Postman - User Service via Gateway
- [ ] SCREENSHOT 5: Postman - Vehicle Service via Gateway
- [ ] SCREENSHOT 6: Postman - Listings Service via Gateway
- [ ] SCREENSHOT 7: Postman - All Services Summary
- [ ] SCREENSHOT 8: Eureka - Multiple Instances
- [ ] SCREENSHOT 9: Load Balancing - Random
- [ ] SCREENSHOT 10: Load Balancing - FirstAvailable
- [ ] SCREENSHOT 11: Circuit Breaker - Vehicle Fallback
- [ ] SCREENSHOT 12: Circuit Breaker - Listings Fallback
- [ ] SCREENSHOT 13: Circuit Breaker - Recovery
- [ ] SCREENSHOT 14: Unified Swagger UI
- [ ] SCREENSHOT 15: Swagger Endpoint Test

---

## 7. Port Summary Reference

| Service | Port 1 | Port 2 | Purpose |
|---------|--------|--------|---------|
| Eureka Server | 8761 | 8762 | Service Discovery |
| Gateway | 8090 | - | API Gateway |
| User | 8081 | - | User Management |
| Vehicle | 8082 | 8087 | Vehicle Management |
| Listings | 8083 | 8093 | Parts Listings |
| Appointement | 8084 | - | Appointments |
| Garage | 8085 | - | Garage Services |
| Order | 8086 | - | Order Management |
| Payment | 8087 | - | Payment Processing |
| UserNet | 8086 | - | .NET Integration |
| Keycloak | 8180 | - | Authentication |
| RabbitMQ | 5672 | 15672 | Message Broker |

---

## 8. Troubleshooting

### Gateway returns 404
- Verify service is registered in Eureka
- Check service name matches exactly (case-sensitive)
- Verify route path pattern in Gateway config

### Circuit Breaker not triggering
- Increase number of requests to meet minimum threshold
- Check failure rate threshold configuration
- Wait for sliding window to fill

### Load Balancing not working
- Verify multiple instances are registered in Eureka
- Check load balancer configuration in Gateway
- Verify service names match exactly

### Swagger not showing all services
- Verify Gateway routes are configured
- Check that downstream services have SpringDoc configured
- Verify services are accessible via Gateway

---

## 9. Test Scripts

### Quick Test Script (curl)

```bash
#!/bin/bash

echo "Testing Gateway Routing..."

# Test User Service
echo "1. Testing User Service..."
curl -i http://localhost:8090/api/users

# Test Vehicle Service
echo "2. Testing Vehicle Service..."
curl -i http://localhost:8090/api/vehicles

# Test Listings Service
echo "3. Testing Listings Service..."
curl -i http://localhost:8090/api/listings

# Test Circuit Breaker Fallback
echo "4. Testing Circuit Breaker Fallback..."
curl -i http://localhost:8090/fallback/vehicles

echo "Tests completed!"
```

Save as `test-gateway.sh` and run:
```bash
chmod +x test-gateway.sh
./test-gateway.sh
```

---

**Note**: Replace all placeholder screenshots with actual captures from your testing session.
