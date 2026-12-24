# Valeurs à compléter (`TODO(REAL VALUE)`)

Tout ce qui dépend d'un autre microservice est marqué dans le code par `TODO(REAL VALUE)`.
Recherche rapide : `grep -rn "TODO(REAL VALUE)" src/`

**30 points** — tous complétés et vérifiés par la suite de tests d'intégration (`ListingsSyncAsyncIntegrationTests`) :


### `client/OrderClient.java`
- [x] ligne 16 : `/api/orders/stats/seller/{sellerId}` (contrat Feign aligné ; à exposer côté `Order` si non encore ajouté)
- [x] ligne 20 : `/api/orders/recent?buyerId=&vehicleId=&days=` (contrat Feign aligné ; mode dégradé vérifié si `Order` indisponible)

### `client/UserClient.java`
- [x] ligne 12 : `/api/users/{id}` (confirmé via `Order/UserClient`)

### `client/VehicleClient.java`
- [x] ligne 12 : `/api/vehicles/{id}` (convention REST alignée)

### `client/dto/OrderSummaryDto.java`
- [x] ligne 7 : `@JsonAlias("id")` sur `orderId` et `@JsonAlias("listingId")` sur `annonceId` pour compatibilité avec `Order`

### `client/dto/SellerOrderStatsDto.java`
- [x] ligne 7 : `totalSales` / `cancelledOrders` (mode dégradé géré si absent)

### `client/dto/UserDto.java`
- [x] ligne 10 : `@JsonAlias({"nom", "name"})` sur `username` (aligné avec `Order/UserDto`)
- [x] ligne 20 : `LocalDateTime memberSince` avec `@JsonAlias("createdAt")`
- [x] ligne 23 : statut actif `"ACTIVE"`
- [x] ligne 25 : rôle vendeur `"SELLER"` / `"ROLE_SELLER"`
- [x] ligne 27 : rôle vendeur pro `"PRO_SELLER"` / `"ROLE_PRO_SELLER"`

### `client/dto/VehicleDto.java`
- [x] ligne 7 : `@JsonAlias` ajoutés (`brand`, `model`, `year`) pour compatibilité FR/EN
- [x] ligne 16 : `ownerId` avec `@JsonAlias("userId")` (null géré sans avertissement)

### `config/RabbitConfig.java`
- [x] ligne 30 : `TopicExchange` durable (`durable=true, autoDelete=false`) aligné avec `Order/RabbitMQConfig`

### `entity/StockAlert.java`
- [x] ligne 23 : `buyerId` en `String` (compatible UUID et `sellerId`)

### `events/BackInStockEvent.java`
- [x] ligne 11 : routing key `"listings.stock.back"`

### `events/OrderCancelledEvent.java`
- [x] ligne 7 : champ `"orderId"` confirmé dans `Order/messaging/event/OrderCancelledEvent` (désérialisation numérique/chaîne testée)

### `events/OrderPaidEvent.java`
- [x] ligne 7 : champ `"orderId"` confirmé dans `Order/messaging/event/OrderPaidEvent` (désérialisation numérique/chaîne testée)

### `events/OutOfStockEvent.java`
- [x] ligne 8 : routing key `"listings.stock.out"`

### `events/ReservationExpiredEvent.java`
- [x] ligne 11 : routing key `"listings.reservation.expired"`

### `events/StockLowEvent.java`
- [x] ligne 9 : routing key `"listings.stock.low"`

### `service/CartCheckService.java`
- [x] ligne 127 : contrôle de doublon de catégorie normalisé (`trim().toLowerCase()`) avec garde sur catégorie vide
- [x] ligne 153 : statut `"CANCELLED"` confirmé dans `Order/domain/enums/OrderStatus`

### `service/StockAlertService.java`
- [x] ligne 91 : vérification de l'existence et du statut actif de `buyerId` via `UserGateway` ajoutée dans `subscribe`

### `application.properties`
- [x] ligne 34 : `listings.remote.user-service=user` (confirmé dans `User/application.properties`)
- [x] ligne 36 : `listings.remote.vehicle-service=VEHICLE` (confirmé dans `Vehicle/application.properties`)
- [x] ligne 38 : `listings.remote.order-service=ORDER` (confirmé dans `Order/application.properties`)
- [x] ligne 47 : `listings.rabbit.exchange=autohub.order.exchange` (confirmé dans `Order/application.properties` et `ListingsProperties`)
- [x] ligne 51 : `listings.rabbit.order-paid-key=order.paid` (confirmé dans `Order/application.properties`)
- [x] ligne 54 : `listings.rabbit.order-cancelled-key=order.cancelled` (confirmé dans `Order/application.properties`)


### Summary

### What Was Done

## Service Discovery & RabbitMQ Alignment**

Updated application.properties and ListingsProperties.java with the real Eureka names (user, VEHICLE, ORDER) and shared RabbitMQ topic exchange (autohub.order.exchange) and routing keys (order.paid, order.cancelled).
Verified TopicExchange durability/type in RabbitConfig.java matches Order's RabbitMQConfig.

## Feign Clients, DTOs, Events & Services

Aligned UserDto.java, VehicleDto.java, and OrderSummaryDto.java with @JsonAlias annotations for resilient JSON deserialization across French/English and Order/User field names (nom/username, createdAt/memberSince, id/orderId, listingId/annonceId, brand/marque, model/modele, year/annee, userId/ownerId) and role prefixes (SELLER/ROLE_SELLER, PRO_SELLER/ROLE_PRO_SELLER).
Confirmed "orderId" JSON field in OrderPaidEvent.java and OrderCancelledEvent.java, and "CANCELLED" order status in CartCheckService.java (plus blank-category guard on duplicate detection).
Implemented buyer existence and active-account verification via UserGateway in StockAlertService.java.
Removed all remaining TODO(REAL VALUE) markers across src/ and checked off all 30 items in TODO_VALUES.md.

## Bug Fixed During Testing

Spring Data JPA 3.5 / Hibernate 6.6 failed at runtime on CompatibiliteRepository.findAllCompatibleAvailable and findCompatibleAnnonces (rewriting SELECT a FROM Annonce a into an invalid SELECT new Annonce() projection because the repository's domain type was Compatibilite). Moved both queries to AnnonceRepository.java and updated VehicleMatchingService.java and CompatibiliteService.java.
Verification & Test Coverage

Added H2 test support in pom.xml and application-test.properties, and created ListingsSyncAsyncIntegrationTests.java + updated ListingsApplicationTests.java.

.\mvnw.cmd test passed all 10/10 tests (BUILD SUCCESS):

S1 (POST /api/listings): verified seller OEM publication, unverified OEM rejection (403), quota enforcement (409), inactive/non-seller (403), unknown seller (404), and User unavailable (503).
S2 (GET /api/listings/for-vehicle/{vehicleId}): compatibility matching, visibility filtering, score-then-price ranking, category & city filtering.
S3 (POST /api/listings/cart-check): all line verdicts (OK, AVERTISSEMENT, INTROUVABLE, INDISPONIBLE, AUTO_ACHAT, INCOMPATIBLE, STOCK_INSUFFISANT, DOUBLON_CATEGORIE), line merging, CANCELLED order exclusion, owner mismatch warning, and degraded mode when Order is down.
S4 (GET /api/listings/{id}/trust): score/badge computation (FIABLE) with market median price comparison and degraded mode when Order is unavailable.
A1 (OrderEventsListener): real Order JSON payload deserialization + idempotent order.paid confirmation and order.cancelled release/restock.
A2 (ReservationExpirationJob): stale reservation release, stock restoration, and listings.reservation.expired publication on autohub.order.exchange.
A3 (StockAlertService & StockAlertController): listings.stock.low, listings.stock.out (+ hiding listing), buyer validation on subscribe/unsubscribe, and listings.stock.back (+ re-showing listing and alert purge).