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
