# AutoHub — Garage microservice

Garage, services & tarifs, horaires, mécaniciens et qualifications.

| Élément | Valeur |
| --- | --- |
| Port | `8085` |
| Nom Eureka | `GARAGE` |
| Base de données | MySQL — `autohub_garage` |
| Stack | Spring Boot 3.5 + Spring Cloud 2025.0 + Actuator |

## Démarrage

1. Démarrer MySQL (XAMPP/WAMP) sur le port `3306`.
2. Démarrer le serveur Eureka (`Backend/eureka-server`).
3. Lancer Garage :

```bash
mvn spring-boot:run
```

Vérifier :
- http://localhost:8085/api/garages
- Dashboard Eureka : http://localhost:8761 → `GARAGE` en `UP`
- Actuator : http://localhost:8085/actuator/health

## Lancer une deuxième instance

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8095
```

## Endpoints exposés

### Garage CRUD

| Méthode | Route | Description |
| --- | --- | --- |
| GET | `/api/garages?ville={v}` | Liste / recherche par ville |
| GET | `/api/garages/{id}` | Détail d'un garage |
| POST | `/api/garages` | Créer un garage |
| PUT | `/api/garages/{id}` | Modifier un garage |
| DELETE | `/api/garages/{id}` | Supprimer un garage |

### ServiceOffer

| Méthode | Route | Description |
| --- | --- | --- |
| GET | `/api/garages/{id}/services` | Catalogue de services |
| POST | `/api/garages/{id}/services` | Créer un service (409 si doublon) |
| PUT | `/api/services/{id}` | Modifier un service |
| DELETE | `/api/services/{id}` | Supprimer un service |

### Mechanic

| Méthode | Route | Description |
| --- | --- | --- |
| GET | `/api/garages/{id}/mechanics` | Liste des mécaniciens |
| POST | `/api/garages/{id}/mechanics` | Ajouter un mécanicien |
| PUT | `/api/mechanics/{id}` | Modifier un mécanicien |
| DELETE | `/api/mechanics/{id}` | Supprimer un mécanicien |
| GET | `/api/mechanics/{id}/qualified?serviceTypeCode=…` | Habilitation (Feign pour Appointment) |

### Actuator (observabilité)

| Route | Description |
| --- | --- |
| `/actuator/health` | Santé du service (db, diskSpace, ping…) |
| `/actuator/info` | Infos du service (nom, version, équipe) |
| `/actuator/metrics` | Liste des métriques disponibles |
| `/actuator/metrics/{name}` | Métrique précise (ex: `jvm.memory.used`, `http.server.requests`) |

## Running

Local (MySQL on localhost, password from env):

    DB_PASSWORD=yourpass mvn spring-boot:run

Offline (in-memory H2, no MySQL, no Eureka):

    mvn spring-boot:run -Dspring-boot.run.profiles=h2

Second instance on port 8086 (both register, unique instance-id):

    SERVER_PORT=8086 DB_PASSWORD=yourpass mvn spring-boot:run

On the team LAN:

    EUREKA_URL=http://<eureka-host-ip>:8761/eureka DB_PASSWORD=yourpass mvn spring-boot:run

Environment variables: SERVER_PORT (8085), EUREKA_URL (http://localhost:8761/eureka),
DB_URL, DB_USER (root), DB_PASSWORD (empty).

OpenAPI: http://localhost:8085/swagger-ui/index.html — raw spec at /v3/api-docs

## Verified

Test suite (no database or Eureka needed):

    mvn test        # 4 tests, 0 failures

End-to-end against a running instance:

    npx --yes newman run ../../postman/AutoHub-Garage.postman_collection.json \
      -e ../../postman/local.postman_environment.json
    # 22 requests, 38 assertions, 0 failures

Two instances, both registered and distinguishable:

    8085=200 8086=200
    X-Garage-Instance: 8085 / 8086

## Intégrations inter-services (synchrone + asynchrone)

### Synchrones (OpenFeign, résolution Eureka + circuit breaker)

| Méthode | Route | Services appelés | Rôle |
| --- | --- | --- | --- |
| GET | `/api/garages/{id}/service-eligibility?vehicleId=` | VEHICLES | Services éligibles pour le véhicule |
| GET | `/api/garages/{id}/service-recommendations?vehicleId=` | VEHICLES | Recommandations d'entretien selon kilométrage |
| POST | `/api/garages/{id}/parts-orders?vehicleId=` | VEHICLES + ORDER | Commande pièce liée à un véhicule |
| POST | `/api/garages/{id}/services/{sid}/bookings?vehicleId=` | VEHICLES + APPOINTMENT | Réservation d'un service |
| GET | `/api/garages/{id}/catalogue?vehicleId=` | VEHICLES + LISTINGS | Pièces compatibles (filtre année local) |
| POST | `/api/garages/{id}/catalogue/orders?vehicleId=` | VEHICLES + LISTINGS + ORDER checkout | Achat + réservation stock + paiement (Saga ORDER→PAYMENT) |

### Asynchrones (RabbitMQ)

| Sens | Événement | Queue / échange | Effet métier |
| --- | --- | --- | --- |
| Consomme | `appointment.completed` | `autohub.appointments` | Enregistre l'intervention dans l'activité du garage (enrichissement via APPOINTMENT) |
| Consomme | `appointment.cancelled` | `autohub.appointments` | Enregistre l'annulation (idempotent par `appointmentId`/`eventId`) |
| Consomme | `listing.changed` | `autohub.order.exchange` | Annule les commandes pièces en cours si l'annonce est retirée/en rupture |
| Publie | `garage.service.updated` | `autohub.events` | Outbox transactionnel sur changement de prix/durée |

Producteur d'événements : outbox (`outbox_messages`) relayée toutes les 2 s par `OutboxRelay`.
Consommateurs idempotents : `processed_events` (clé `eventId`) et contrôle métier.

### Variables d'environnement utiles

`EUREKA_SERVERS`, `MY_IP`, `DB_URL/DB_USER/DB_PASSWORD`, `RABBITMQ_HOST/RABBITMQ_USER/RABBITMQ_PASSWORD`,
`VEHICLE_URL`, `ORDER_URL`, `APPOINTMENT_URL`, `LISTINGS_URL` (vides = résolution Eureka),
`KEYCLOAK_ISSUER_URI`, `SECURITY_ENABLED`.

## Sécurité Keycloak

La sécurité est activée via `SECURITY_ENABLED=true`. Le service est un *resource server* OIDC :

- `SecurityConfig` exige un JWT Keycloak ; les rôles `realm_access.roles` sont convertis en `ROLE_<ROLE>`.
- Endpoints publics : `/actuator/**`, `/v3/api-docs/**`, `/swagger-ui/**`, et GET `/api/garages/**`.
- DELETE garage réservé au rôle `ADMIN` ; les autres mutations exigent un utilisateur authentifié.
- `FeignAuthConfig` propage le jeton Bearer vers les appels synchrones.
- `OutboxWriter` / `OutboxRelay` propagent le jeton dans l'en-tête `Authorization` des messages RabbitMQ ;
  `AsyncTokenContext` le restaure côté consommateur pour les appels Feign induits.

Realm fourni : `keycloak/realm-export.json` (realm `autohub`, client public `autohub-client`,
rôles `CUSTOMER`, `MECHANIC`, `SHOP`, `GARAGE`, `ADMIN`, utilisateurs de test `customer/customer`,
`garage/garage`, `admin/admin`).

## Docker / Docker Compose

- `Backend/Garage/Dockerfile` : build multi-étages (Maven + JRE 17 Alpine).
- `docker-compose.yml` (racine) : `mysql`, `rabbitmq`, `eureka-server`, `keycloak`, `garage`
  sur le réseau `autohub-net`, avec volumes nommés et `depends_on` sur les healthchecks.
- `keycloak/realm-export.json` importé au démarrage (`--import-realm`).

```bash
docker compose up --build -d
# API Garage via Gateway ou directement : http://localhost:8085
# Eureka : http://localhost:8761
# Keycloak : http://localhost:8080 (admin/admin), issuer http://keycloak:8080/realms/autohub
```

Note d'issue OIDC : dans le realm, l'`iss` des jetons est `http://keycloak:8080/realms/autohub`.
Ajoutez `127.0.0.1 keycloak` dans le fichier `hosts` de la machine pour obtenir un jeton avec le même issuer.
