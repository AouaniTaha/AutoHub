# AutoHub
Plateforme distribuée de services et marketplace automobile
enregistrement dans le serveur Eureka
<img width="1917" height="848" alt="image" src="https://github.com/user-attachments/assets/a60becf6-7ff9-4462-a00e-93d81a15e7d2" />

## Membres de l'équipe

- Membre 1 : *Taha Aouini*
- Membre 2 : *Mohamed Ali Abidi*
- Membre 3 : *Emir Kefi*
- Membre 4 : *Adem Brinsi*
- Membre 5 : *Oussama Belgacem*
- Membre 6 : *Oussema Trabelsi*

---

## 📋 Table des matières

- [Architecture](#architecture)
- [Prérequis](#prérequis)
- [Démarrage rapide](#démarrage-rapide)
- [Configuration Eureka](#configuration-eureka)
- [Microservices](#microservices)
- [Actuator & Observabilité](#actuator--observabilité)
- [Gateway & Load Balancing](#gateway--load-balancing)
- [Circuit Breaker](#circuit-breaker)
- [Docker](#docker)
- [Sécurité Keycloak](#sécurité-keycloak)

---

## Architecture

### Microservices Spring Boot
- **Eureka Server** (8761, 8762) - Service Discovery
- **Gateway** (8090) - API Gateway unique
- **User** (8081) - Gestion des utilisateurs
- **Vehicle** (8082) - Gestion des véhicules
- **Listings** (8083) - Annonce de pièces
- **Appointement** (8084) - Rendez-vous garage
- **Garage** (8085) - Gestion des garages
- **Order** (8086) - Gestion des commandes
- **Payment** (8087) - Paiements

### Microservice partagé (technologie différente)
- **UserNet** (8086) - Service .NET/C# pour l'intégration marketplace

---

## Prérequis

- Java 17
- Maven 3.x
- Docker & Docker Compose
- PostgreSQL (pour services qui l'utilisent)
- MySQL (pour Garage)
- .NET 6+ (pour UserNet)

---

## Démarrage rapide

### Option 1: Docker Compose (Recommandé)

```bash
docker-compose up -d
```

Cela lancera:
- 2 instances Eureka Server (8761, 8762)
- RabbitMQ
- Keycloak
- Toutes les bases de données
- Tous les microservices
- Gateway
- Frontend

### Option 2: Démarrage manuel

1. **Démarrer Eureka Server (instance 1)**
```bash
cd Backend/eureka-server
mvn spring-boot:run
```

2. **Démarrer Eureka Server (instance 2)**
```bash
cd Backend/eureka-server
mvn spring-boot:run -Dspring-boot.run.arguments=--spring.profiles.active=instance2 --server.port=8762
```

3. **Démarrer les microservices** (dans des terminaux séparés)
```bash
# User Service
cd Backend/User
mvn spring-boot:run

# Vehicle Service
cd Backend/Vehicle
mvn spring-boot:run

# Listings Service
cd Backend/Listings
mvn spring-boot:run

# Autres services...
```

4. **Démarrer Gateway**
```bash
cd Backend/Gateway
mvn spring-boot:run
```

---

## Configuration Eureka

### Deux instances Eureka

Le projet est configuré pour utiliser **deux instances Eureka** pour la haute disponibilité:

- **Eureka Server 1**: Port 8761
- **Eureka Server 2**: Port 8762

Tous les microservices sont configurés pour s'enregistrer auprès des deux instances:

```properties
eureka.client.service-url.defaultZone=http://localhost:8761/eureka,http://localhost:8762/eureka
```

### Démarrage des instances Eureka

**Instance 1 (port 8761):**
```bash
cd Backend/eureka-server
mvn spring-boot:run
```

**Instance 2 (port 8762):**
```bash
cd Backend/eureka-server
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8762 --spring.profiles.active=instance2
```

### Dashboard Eureka

- **Instance 1**: http://localhost:8761
- **Instance 2**: http://localhost:8762

📸 **Capture d'écran requise**: Prenez une capture du dashboard Eureka montrant tous les services enregistrés.

---

## Microservices

### Instances multiples pour Load Balancing

Pour tester le load balancing, lancez plusieurs instances des services les plus sollicités:

**Vehicle Service (2 instances):**
```bash
# Instance 1 (port 8082)
cd Backend/Vehicle
mvn spring-boot:run

# Instance 2 (port 8087)
cd Backend/Vehicle
mvn spring-boot:run -Dspring-boot.run.arguments=--spring.profiles.active=instance2
```

**Listings Service (2 instances):**
```bash
# Instance 1 (port 8083)
cd Backend/Listings
mvn spring-boot:run

# Instance 2 (port 8093)
cd Backend/Listings
mvn spring-boot:run -Dspring-boot.run.arguments=--spring.profiles.active=instance2
```

📸 **Capture d'écran requise**: Prenez une capture d'Eureka montrant les 2 instances de Vehicle et Listings.

---

## Actuator & Observabilité

Tous les microservices exposent les endpoints Actuator suivants:

### Endpoints disponibles

- `/actuator/health` - État de santé du service
- `/actuator/info` - Informations sur l'application
- `/actuator/metrics` - Métriques JVM et application
- `/actuator/beans` - Liste des beans Spring
- `/actuator/mappings` - Mappings des endpoints
- `/actuator/env` - Variables d'environnement

### Tests des endpoints Actuator

**Health Endpoint:**
```bash
curl http://localhost:8081/actuator/health
```
Réponse attendue:
```json
{
  "status": "UP",
  "components": { ... }
}
```

**Info Endpoint:**
```bash
curl http://localhost:8081/actuator/info
```
Réponse attendue:
```json
{
  "app": {
    "name": "AutoHub User Service",
    "version": "1.0.0"
  }
}
```

**Metrics Endpoint:**
```bash
curl http://localhost:8081/actuator/metrics
```

📸 **Captures d'écran requises**:
1. `/actuator/health` - Pour chaque microservice
2. `/actuator/info` - Pour chaque microservice
3. `/actuator/metrics` - Pour chaque microservice

---

## Gateway & Load Balancing

### Configuration Gateway

Toutes les requêtes doivent passer par la Gateway (port 8090):

| Route | Service | Path |
|-------|---------|------|
| /api/listings/** | Listings | lb://listings |
| /api/vehicles/** | Vehicles | lb://vehicles |
| /api/users/** | User | lb://user |
| /api/payments/** | Payment | lb://PAYMENT |
| /api/appointments/** | Appointement | lb://APPOINTMENT |
| /api/orders/** | Order | lb://ORDER |
| /api/garages/** | Garage | lb://GARAGE |

### Algorithmes de Load Balancing

Le Gateway utilise différents algorithmes de load balancing:

- **Vehicles**: `RandomLoadBalancer` - Distribution aléatoire
- **Listings**: `FirstAvailableLoadBalancer` - Premier disponible (custom)

### Test via Postman

**Exemple de test User Service via Gateway:**
```http
GET http://localhost:8090/api/users
```

**Exemple de test Vehicle Service via Gateway:**
```http
GET http://localhost:8090/api/vehicles
```

📸 **Captures d'écran requises**:
1. Numéros de ports sur Eureka dashboard
2. Test Postman d'un endpoint de chaque MS via Gateway

### Documentation Swagger Unifiée

Accédez à la documentation Swagger centralisée:
```
http://localhost:8090/swagger-ui.html
```

📸 **Capture d'écran requise**: Portail Swagger unifié affichant tous les microservices.

---

## Circuit Breaker

### Configuration Resilience4j

Le Gateway est configuré avec Resilience4j Circuit Breaker:

```yaml
resilience4j:
  circuitbreaker:
    configs:
      default:
        sliding-window-type: COUNT_BASED
        sliding-window-size: 10
        minimum-number-of-calls: 5
        failure-rate-threshold: 50
        wait-duration-in-open-state: 10s
        permitted-number-of-calls-in-half-open-state: 3
```

### Services protégés

- **Listings Service** - Fallback: `/fallback/listings`
- **Vehicles Service** - Fallback: `/fallback/vehicles`

### Test du Circuit Breaker

1. Assurez-vous que tous les services sont actifs
2. Testez un endpoint via Gateway:
```http
GET http://localhost:8090/api/vehicles
```
3. Arrêtez le Vehicle Service
4. Testez à nouveau:
```http
GET http://localhost:8090/api/vehicles
```
5. Réponse attendue (503):
```json
{
  "status": "SERVICE_UNAVAILABLE",
  "service": "vehicles",
  "message": "Service 'vehicles' is currently unavailable. Please try again later.",
  "timestamp": "2024-01-01T12:00:00Z"
}
```
6. Redémarrez le Vehicle Service
7. Vérifiez que le service fonctionne à nouveau

📸 **Capture d'écran requise**: Réponse du fallback après arrêt d'un microservice.

---

## Docker

### Dockerfile

Chaque microservice a son propre Dockerfile:
- `Backend/eureka-server/Dockerfile`
- `Backend/Gateway/Dockerfile`
- `Backend/User/Dockerfile`
- `Backend/Vehicle/Dockerfile`
- `Backend/Listings/Dockerfile`
- `Backend/Appointement/Dockerfile`
- `Backend/Garage/Dockerfile`
- `Backend/Order/Dockerfile`
- `Backend/Payment/Dockerfile`
- `Backend/UserNet/Dockerfile`
- `Frontend/Dockerfile`

### Docker Compose

Le fichier `docker-compose.yml` configure:
- Réseau partagé: `autohub-network`
- Volumes pour persistance des données
- Ordre de démarrage avec health checks
- Communication inter-services
- Bases de données (PostgreSQL, MySQL)
- RabbitMQ
- Keycloak

### Build et Push sur DockerHub

```bash
# Build des images
docker-compose build

# Tagging pour DockerHub (remplacez <votre-username>)
docker tag autohub/eureka-server:latest <votre-username>/autohub-eureka:latest
docker tag autohub/gateway:latest <votre-username>/autohub-gateway:latest
# ... faire de même pour tous les services

# Push sur DockerHub
docker push <votre-username>/autohub-eureka:latest
docker push <votre-username>/autohub-gateway:latest
# ... faire de même pour tous les services
```

### Lancement avec Docker Compose

```bash
docker-compose up -d
```

Vérifiez que tous les conteneurs sont actifs:
```bash
docker-compose ps
```

---

## Sécurité Keycloak

### Configuration Keycloak

Keycloak est configuré avec:
- **Realm**: autohub
- **Admin**: admin / admin
- **Port**: 8180

### Dashboard Keycloak

```
http://localhost:8180/admin
```

### Configuration des microservices

Chaque microservice Spring Boot est configuré comme Resource Server OAuth2:

```properties
spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:8180/realms/autohub
spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8180/realms/autohub/protocol/openid-connect/certs
```

### Classes de configuration

Chaque service a une `SecurityConfig` qui:
- Convertit les rôles Keycloak en rôles Spring
- Configure le JWT validation
- Propage le token dans les appels asynchrones

### Obtention d'un token

```bash
curl -X POST http://localhost:8180/realms/autohub/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "client_id=autohub-client" \
  -d "username=user" \
  -d "password=password" \
  -d "grant_type=password"
```

### Test avec token

```bash
curl http://localhost:8090/api/users \
  -H "Authorization: Bearer <votre-token>"
```

---

## Documentation Supplémentaire

- [Gateway Testing Guide](Documentation/GATEWAY_TESTING.md) - Instructions détaillées pour tester le Gateway
- [DockerHub Setup Guide](Documentation/DOCKERHUB_SETUP.md) - Guide pour pousser les images sur DockerHub
- [Microservices Architecture](Documentation/MICROSERVICES_ARCHITECTURE.md) - Architecture détaillée des microservices
- [Deployment Guide](Documentation/DEPLOYMENT_GUIDE.md) - Guide de déploiement

---

## Déploiement Distribué (Multi-Machine)

Pour un déploiement où chaque membre de l'équipe exécute son microservice sur sa propre machine:

### Architecture

- **Machine 1 (Taha)**: User Service (8081)
- **Machine 2 (Mohamed Ali)**: Vehicle Service (8082)
- **Machine 3 (Emir)**: Listings Service (8083)
- **Machine 4 (Adem)**: Appointement Service (8084)
- **Machine 5 (Oussama)**: Garage Service (8085)
- **Machine 6 (Oussema)**: Order (8086) + Payment (8087)

**Infrastructure partagée** (sur une machine ou cloud):
- Eureka Server (8761, 8762)
- Gateway (8090)
- RabbitMQ (5672)
- Keycloak (8180)

### Instructions Rapides

**Chaque membre de l'équipe:**

1. Configurer le fichier `.env` à la racine avec les IPs de l'infrastructure partagée
2. Lancer votre service (incluant son conteneur DB + volume):
   ```bash
   docker-compose -f docker-compose.user.yml up -d
   ```

**Pattern important**: Chaque service suit ce modèle:
- **Conteneur MS** - Le microservice Spring Boot
- **Conteneur DB** - Base de données séparée (PostgreSQL/MySQL/H2)
- **Volume** - Stockage persistant pour les données

Exemple: `autohub-user` (MS) + `autohub-user-db` (PostgreSQL) + `user-postgres-data` (volume)

**Pour l'infrastructure partagée:**

```bash
docker-compose -f docker-compose.shared.yml up -d
```

### Documentation Complète

Voir [Documentation/DISTRIBUTED_DEPLOYMENT.md](Documentation/DISTRIBUTED_DEPLOYMENT.md) pour:
- Configuration détaillée
- Port forwarding
- Dynamic DNS
- Tests de connectivité
- Dépannage

---

## Dépannage

### Services ne s'enregistrent pas dans Eureka
- Vérifiez que Eureka Server est démarré en premier
- Vérifiez les URLs Eureka dans application.properties
- Vérifiez la connectivité réseau

### Gateway ne route pas
- Vérifiez que Gateway est enregistré dans Eureka
- Vérifiez que les noms de services correspondent
- Vérifiez la configuration du load balancer

### Circuit Breaker ne se déclenche pas
- Ajustez le seuil de taux d'échec
- Vérifiez que le nombre minimum d'appels est atteint
- Consultez les logs Resilience4j

---

## Captures d'écran requises pour validation

Pour la séance de validation, préparez les captures suivantes:

1. ✅ **Dashboard Eureka** - Tous les services enregistrés avec leurs ports
2. ✅ **Endpoints Actuator** - `/actuator/health`, `/actuator/info`, `/actuator/metrics` pour chaque MS
3. ✅ **Test Gateway Postman** - Test d'un endpoint de chaque MS via Gateway (port 8090)
4. ✅ **Load Balancing** - 2 instances de Vehicle et Listings dans Eureka
5. ✅ **Circuit Breaker** - Réponse fallback après arrêt d'un MS
6. ✅ **Swagger Unifié** - Portail Swagger avec tous les MS
7. ✅ **Instances Eureka** - 2 instances Eureka fonctionnelles

---
