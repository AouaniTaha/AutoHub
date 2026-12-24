# Listings — fonctionnalités ajoutées

Microservice Listings (AutoHub / AutoLoc) : 4 fonctionnalités synchrones (S1–S4) et 3 asynchrones (A1–A3).
**Les valeurs qui dépendent des autres microservices sont à compléter : voir `TODO_VALUES.md`.**

> Le code n'a pas pu être compilé dans l'environnement où il a été écrit (pas d'accès à Maven Central).
> Syntaxe vérifiée avec javac, mais lancez `mvn clean compile` en premier et corrigez les éventuels écarts de version.

## Synchrones (OpenFeign + Eureka, timeouts + circuit breaker)

| # | Endpoint | Appelle | Logique métier |
|---|----------|---------|----------------|
| S1 | `POST /api/listings` (existant, enrichi) | Order (User factice local) | Vendeur actif/rôle/quota/OEM via référentiel local factice + contrôle du taux d'annulation vendeur via `Order` (> 30% bloqué) |
| S2 | `GET /api/listings/for-vehicle/{vehicleId}?categorie=&ville=&page=&size=` | Vehicle | Pièces compatibles avec le véhicule, classées par score (OEM, neuf, stock, même ville) puis prix |
| S3 | `POST /api/listings/cart-check` | Vehicle + Order (User factice local) | Verdict par ligne : compatibilité, stock, doublon de catégorie, auto-achat, pièce déjà commandée. Order est facultatif (mode dégradé) |
| S4 | `GET /api/listings/{id}/trust` | Order + Payment (User factice local) | Score 0–100 + badge FIABLE / STANDARD / A_SURVEILLER (profil local, ventes/annulations Order, litiges/versement Payment, prix vs médiane). Mode dégradé si Order ou Payment est en panne |

Erreurs : 404 (inconnu), 403 (compte inactif / rôle), 409 (quota, stock, incompatibilité de données), 503 (microservice distant indisponible).

### Exemple S3
```json
POST /api/listings/cart-check
{ "buyerId": "u42", "vehicleId": "v7",
  "items": [ {"annonceId": 1, "quantite": 2}, {"annonceId": 5, "quantite": 1} ] }
```

## Asynchrones (RabbitMQ)

| # | Déclencheur | Traitement | Publie |
|---|-------------|------------|--------|
| A1 | Message `order.paid` / `order.cancelled` (Order) | Confirme / libère la réservation de la commande (idempotent). 3 tentatives, puis dead-letter queue `<file>.dlq` | — |
| A2 | Job `@Scheduled` (toutes les minutes) | Libère les réservations RESERVED de plus de 30 min (`listings.reservation.ttl`) | `listings.reservation.expired` |
| A3 | Mouvement de stock (réservation, libération, modification vendeur) | Rupture → annonce masquée ; sous le seuil → alerte vendeur ; retour de stock → alerte acheteurs abonnés | `listings.stock.out`, `listings.stock.low`, `listings.stock.back` |

Abonnement aux alertes : `POST /api/listings/{id}/stock-alerts` `{"buyerId":"u42"}` (uniquement si l'annonce est en rupture) et `DELETE /api/listings/{id}/stock-alerts/{buyerId}`.

### Contrats JSON
```json
// reçu : order.paid / order.cancelled
{ "orderId": "ORD-123" }
// publié : listings.reservation.expired
{ "orderId": "ORD-123", "annonceId": 1, "quantite": 2, "expiredAt": "2026-12-10T14:00:00Z" }
// publié : listings.stock.low
{ "annonceId": 1, "titre": "Filtre à huile", "sellerId": "u9", "stock": 2, "seuil": 3 }
// publié : listings.stock.out
{ "annonceId": 1, "titre": "Filtre à huile", "sellerId": "u9" }
// publié : listings.stock.back
{ "annonceId": 1, "titre": "Filtre à huile", "stock": 10, "buyerIds": ["u42", "u43"] }
```
Les événements sont envoyés **après le commit** de la transaction (`RabbitEventRelay`). Si le broker est coupé à cet instant, l'événement est perdu (log d'erreur) ; une garantie totale demanderait un pattern outbox.

## Changements de modèle (ddl-auto=update)
- `annonce.visible` (boolean, défaut `true`) : si la migration échoue sur une table existante : `ALTER TABLE annonce ADD COLUMN visible boolean NOT NULL DEFAULT true;`
- `reservation.created_at` (nullable) : les anciennes réservations n'expirent jamais automatiquement.
- Nouvelle table `stock_alert`.
- Les recherches (`GET /api/listings`, `/compatible`) ne renvoient plus que les annonces `visible = true`.

## À savoir
- Le job A2 est sûr avec plusieurs instances (profil `instance2`) : verrou pessimiste + relecture du statut.
- Les identifiants `sellerId`, `buyerId`, `vehicleId` sont des `String`, comme `sellerId` dans `Annonce`.
- Les mots de passe PostgreSQL et RabbitMQ sont toujours en clair dans `application.properties` (non modifié) : à passer en variables d'environnement avant de pousser sur Git.
