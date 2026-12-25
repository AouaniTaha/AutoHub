# DockerHub Setup Guide

## Overview
This document explains how to push Docker images for the AutoHub project to DockerHub and verify the setup.

---

## Prerequisites

1. **DockerHub Account**
   - Sign up at https://hub.docker.com
   - Create a repository for each service or use a single organization

2. **Docker Installed**
   - Verify installation: `docker --version`
   - Docker login required: `docker login`

---

## Step 1: Build Docker Images

### Build All Images Using Docker Compose

```bash
cd AutoHub
docker-compose build
```

This will build images for:
- autohub/eureka-server
- autohub/gateway
- autohub/user
- autohub/vehicles
- autohub/listings
- autohub/appointement
- autohub/garage
- autohub/order
- autohub/payment
- autohub/usernet
- autohub/frontend

### Build Individual Images

If you need to build a specific service:

```bash
# Eureka Server
cd Backend/eureka-server
docker build -t autohub/eureka-server:latest .

# Gateway
cd Backend/Gateway
docker build -t autohub/gateway:latest .

# User Service
cd Backend/User
docker build -t autohub/user:latest .

# Vehicle Service
cd Backend/Vehicle
docker build -t autohub/vehicles:latest .

# Listings Service
cd Backend/Listings
docker build -t autohub/listings:latest .

# Appointement Service
cd Backend/Appointement
docker build -t autohub/appointement:latest .

# Garage Service
cd Backend/Garage
docker build -t autohub/garage:latest .

# Order Service
cd Backend/Order
docker build -t autohub/order:latest .

# Payment Service
cd Backend/Payment
docker build -t autohub/payment:latest .

# UserNet (.NET)
cd Backend/UserNet
docker build -t autohub/usernet:latest .

# Frontend
cd Frontend
docker build -t autohub/frontend:latest .
```

---

## Step 2: Tag Images for DockerHub

### Option A: Using Your Personal DockerHub Username

Replace `<your-username>` with your actual DockerHub username:

```bash
# Tag all images with your username
docker tag autohub/eureka-server:latest <your-username>/autohub-eureka:latest
docker tag autohub/gateway:latest <your-username>/autohub-gateway:latest
docker tag autohub/user:latest <your-username>/autohub-user:latest
docker tag autohub/vehicles:latest <your-username>/autohub-vehicles:latest
docker tag autohub/listings:latest <your-username>/autohub-listings:latest
docker tag autohub/appointement:latest <your-username>/autohub-appointement:latest
docker tag autohub/garage:latest <your-username>/autohub-garage:latest
docker tag autohub/order:latest <your-username>/autohub-order:latest
docker tag autohub/payment:latest <your-username>/autohub-payment:latest
docker tag autohub/usernet:latest <your-username>/autohub-usernet:latest
docker tag autohub/frontend:latest <your-username>/autohub-frontend:latest
```

### Option B: Using a DockerHub Organization

If you have a DockerHub organization:

```bash
# Replace <org-name> with your organization name
docker tag autohub/eureka-server:latest <org-name>/eureka-server:latest
docker tag autohub/gateway:latest <org-name>/gateway:latest
docker tag autohub/user:latest <org-name>/user:latest
docker tag autohub/vehicles:latest <org-name>/vehicles:latest
docker tag autohub/listings:latest <org-name>/listings:latest
docker tag autohub/appointement:latest <org-name>/appointement:latest
docker tag autohub/garage:latest <org-name>/garage:latest
docker tag autohub/order:latest <org-name>/order:latest
docker tag autohub/payment:latest <org-name>/payment:latest
docker tag autohub/usernet:latest <org-name>/usernet:latest
docker tag autohub/frontend:latest <org-name>/frontend:latest
```

---

## Step 3: Login to DockerHub

```bash
docker login
```

Enter your DockerHub username and password when prompted.

**Note**: If using an organization, login with your personal account that has access to the organization.

---

## Step 4: Push Images to DockerHub

### Push All Images

```bash
# Replace <your-username> with your actual DockerHub username
docker push <your-username>/autohub-eureka:latest
docker push <your-username>/autohub-gateway:latest
docker push <your-username>/autohub-user:latest
docker push <your-username>/autohub-vehicles:latest
docker push <your-username>/autohub-listings:latest
docker push <your-username>/autohub-appointement:latest
docker push <your-username>/autohub-garage:latest
docker push <your-username>/autohub-order:latest
docker push <your-username>/autohub-payment:latest
docker push <your-username>/autohub-usernet:latest
docker push <your-username>/autohub-frontend:latest
```

### Push Using Organization

```bash
# Replace <org-name> with your organization name
docker push <org-name>/eureka-server:latest
docker push <org-name>/gateway:latest
docker push <org-name>/user:latest
docker push <org-name>/vehicles:latest
docker push <org-name>/listings:latest
docker push <org-name>/appointement:latest
docker push <org-name>/garage:latest
docker push <org-name>/order:latest
docker push <org-name>/payment:latest
docker push <org-name>/usernet:latest
docker push <org-name>/frontend:latest
```

---

## Step 5: Verify Images on DockerHub

1. Go to https://hub.docker.com
2. Login to your account
3. Navigate to your repositories
4. Verify all images are listed:
   - autohub-eureka
   - autohub-gateway
   - autohub-user
   - autohub-vehicles
   - autohub-listings
   - autohub-appointement
   - autohub-garage
   - autohub-order
   - autohub-payment
   - autohub-usernet
   - autohub-frontend

### 📸 SCREENSHOT: DockerHub Repositories
> **Location**: Add screenshot here
> **Show**: All 11 repositories visible in your DockerHub account

---

## Step 6: Update docker-compose.yml for DockerHub Images

### Original docker-compose.yml (using local builds)

The current docker-compose.yml uses local builds:
```yaml
eureka-server:
  build:
    context: ./eureka-server
  image: autohub/eureka-server:latest
```

### Updated docker-compose.yml (using DockerHub images)

Replace build sections with image references:

```yaml
eureka-server:
  image: <your-username>/autohub-eureka:latest
  # Remove build section

gateway:
  image: <your-username>/autohub-gateway:latest
  # Remove build section

user:
  image: <your-username>/autohub-user:latest
  # Remove build section

vehicles:
  image: <your-username>/autohub-vehicles:latest
  # Remove build section

listings:
  image: <your-username>/autohub-listings:latest
  # Remove build section

# ... continue for all services
```

### Create docker-compose-hub.yml

Create a new file `docker-compose-hub.yml` that uses DockerHub images:

```yaml
networks:
  autohub-network:
    driver: bridge

volumes:
  rabbitmq-data:
  keycloak-data:
  vehicle-postgres-data:
  user-postgres-data:
  appointment-postgres-data:
  garage-mysql-data:
  listings-postgres-data:
  order-postgres-data:
  payment-postgres-data:

services:
  rabbitmq:
    image: rabbitmq:3.13-management-alpine
    # ... rest of configuration

  keycloak:
    image: quay.io/keycloak/keycloak:26.0
    # ... rest of configuration

  eureka-server:
    image: <your-username>/autohub-eureka:latest
    # ... rest of configuration (remove build section)

  gateway:
    image: <your-username>/autohub-gateway:latest
    # ... rest of configuration (remove build section)

  user:
    image: <your-username>/autohub-user:latest
    # ... rest of configuration (remove build section)

  vehicles:
    image: <your-username>/autohub-vehicles:latest
    # ... rest of configuration (remove build section)

  listings:
    image: <your-username>/autohub-listings:latest
    # ... rest of configuration (remove build section)

  # ... continue for all services
```

---

## Step 7: Test DockerHub Images

### Pull and Run from DockerHub

```bash
# Pull specific image
docker pull <your-username>/autohub-eureka:latest

# Run image directly
docker run -p 8761:8761 <your-username>/autohub-eureka:latest
```

### Run Full Stack from DockerHub

```bash
docker-compose -f docker-compose-hub.yml up -d
```

This will:
1. Pull all images from DockerHub
2. Start all services
3. Verify everything works

### 📸 SCREENSHOT: Docker Compose Pull
> **Location**: Add screenshot here
> **Show**: Terminal showing docker-compose pulling images from DockerHub

### 📸 SCREENSHOT: Running Services
> **Location**: Add screenshot here
> **Show**: docker-compose ps showing all services running

---

## Step 8: Automated Build Script

### Create build-and-push.sh

```bash
#!/bin/bash

# Configuration
DOCKERHUB_USERNAME="<your-username>"
IMAGE_PREFIX="${DOCKERHUB_USERNAME}/autohub"

# Colors for output
GREEN='\033[0;32m'
RED='\033[0;31m'
NC='\033[0m' # No Color

echo "========================================="
echo "AutoHub DockerHub Build and Push Script"
echo "========================================="
echo ""

# Login to DockerHub
echo "🔐 Logging in to DockerHub..."
docker login

# Function to build and push
build_and_push() {
    local service_name=$1
    local service_path=$2
    local image_name="${IMAGE_PREFIX}-${service_name}:latest"

    echo ""
    echo "📦 Building ${service_name}..."
    cd "${service_path}"
    docker build -t "${image_name}" .

    if [ $? -eq 0 ]; then
        echo -e "${GREEN}✅ Build successful for ${service_name}${NC}"
    else
        echo -e "${RED}❌ Build failed for ${service_name}${NC}"
        return 1
    fi

    echo "📤 Pushing ${service_name} to DockerHub..."
    docker push "${image_name}"

    if [ $? -eq 0 ]; then
        echo -e "${GREEN}✅ Push successful for ${service_name}${NC}"
    else
        echo -e "${RED}❌ Push failed for ${service_name}${NC}"
        return 1
    fi

    cd - > /dev/null
}

# Build and push all services
echo ""
echo "========================================="
echo "Building and Pushing All Services"
echo "========================================="

build_and_push "eureka" "Backend/eureka-server"
build_and_push "gateway" "Backend/Gateway"
build_and_push "user" "Backend/User"
build_and_push "vehicles" "Backend/Vehicle"
build_and_push "listings" "Backend/Listings"
build_and_push "appointement" "Backend/Appointement"
build_and_push "garage" "Backend/Garage"
build_and_push "order" "Backend/Order"
build_and_push "payment" "Backend/Payment"
build_and_push "usernet" "Backend/UserNet"
build_and_push "frontend" "Frontend"

echo ""
echo "========================================="
echo -e "${GREEN}✅ All services built and pushed!${NC}"
echo "========================================="
```

### Usage

```bash
chmod +x build-and-push.sh
./build-and-push.sh
```

---

## Step 9: DockerHub Repository Description

For each repository on DockerHub, add a description:

### Example Description for autohub-eureka

```
AutoHub Eureka Server - Service Discovery

Part of the AutoHub microservices architecture for automotive marketplace.

Tags:
- latest: Latest stable version

Usage:
docker pull <your-username>/autohub-eureka:latest
docker run -p 8761:8761 <your-username>/autohub-eureka:latest
```

### Example Description for autohub-gateway

```
AutoHub API Gateway

Single entry point for all AutoHub microservices with:
- Load balancing (Random, FirstAvailable)
- Circuit breaker (Resilience4j)
- Unified Swagger documentation
- CORS configuration

Tags:
- latest: Latest stable version

Usage:
docker pull <your-username>/autohub-gateway:latest
docker run -p 8090:8090 <your-username>/autohub-gateway:latest
```

---

## Step 10: Verification Checklist

Before submitting, verify:

- [ ] All 11 images built successfully
- [ ] All 11 images tagged with DockerHub username
- [ ] All 11 images pushed to DockerHub
- [ ] Images visible on DockerHub website
- [ ] docker-compose-hub.yml created
- [ ] docker-compose-hub.yml tested successfully
- [ ] Each repository has description on DockerHub
- [ ] Team members can pull and run images

---

## Step 11: Team Collaboration

### Sharing DockerHub Access

**Option 1: Personal Account**
- Share your DockerHub username with team
- Team members can pull images without account

**Option 2: Organization Account**
- Create organization on DockerHub
- Add team members as collaborators
- All members can push to organization repos

### Team Member Pull Instructions

```bash
# Pull specific image
docker pull <your-username>/autohub-eureka:latest

# Or use docker-compose
docker-compose -f docker-compose-hub.yml pull
```

---

## Troubleshooting

### Authentication Failed

```bash
# Logout and login again
docker logout
docker login
```

### Image Already Exists

```bash
# Force push with different tag
docker tag autohub/eureka-server:latest <your-username>/autohub-eureka:v1.0
docker push <your-username>/autohub-eureka:v1.0
```

### Push Too Slow

```bash
# Use Docker buildkit for faster builds
export DOCKER_BUILDKIT=1
docker build -t <your-username>/autohub-eureka:latest .
```

### Image Not Found

```bash
# Verify image exists locally
docker images | grep autohub

# Verify image exists on DockerHub
# Check https://hub.docker.com
```

---

## Best Practices

1. **Use Semantic Versioning**
   - Tag images with version numbers: `v1.0.0`, `v1.1.0`
   - Keep `latest` for the most recent stable release

2. **Multi-stage Builds**
   - Already implemented in Dockerfiles
   - Reduces final image size

3. **Scan for Vulnerabilities**
   ```bash
   docker scan <your-username>/autohub-eureka:latest
   ```

4. **Use .dockerignore**
   - Already present in project
   - Excludes unnecessary files from build context

5. **Automate with CI/CD**
   - GitHub Actions
   - GitLab CI
   - Jenkins

---

## Summary

After completing this guide, you should have:

✅ All 11 Docker images built
✅ All images pushed to DockerHub
✅ docker-compose-hub.yml for pulling from DockerHub
✅ Verification that images can be pulled and run
✅ Team access to DockerHub repositories
✅ Documentation for team members

---

**Note**: Replace `<your-username>` with your actual DockerHub username throughout this document.
