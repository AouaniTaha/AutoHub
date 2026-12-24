# .NET User service integrations

`UserNet` is the .NET 8 user service. It communicates with Spring services through
the configured `Gateway:Url` and publishes/consumes JSON events using RabbitMQ.
It registers as `USER` in Eureka so existing Spring clients can resolve it; run
it in place of the Spring User instance on port 8081.
The supplied gateway OpenAPI document currently has no paths; the URLs below
follow the Spring controller contracts present in this repository.

## Synchronous workflows

- `GET /api/marketplace/listings?categorie=&etat=&prixMax=&ville=&page=0&size=10`
  browses Listings and omits entries whose available stock is zero.
- `POST /api/marketplace/users/{userId}/cart/items` adds a listing to the
  persistent .NET cart after checking seller ownership, current price, and stock.
- `GET /api/marketplace/users/{userId}/cart` reads the cart;
  `PUT .../cart/items/{listingId}` changes quantity and
  `DELETE .../cart/items/{listingId}` removes a line.
- `POST /api/marketplace/users/{userId}/cart/checkout` re-reads every listing,
  checks stock and price again, then submits `POST /api/orders` to Order with
  the current listing snapshots. The cart is cleared after Order accepts it.
- `POST /api/marketplace/users/{userId}/vehicles` creates a vehicle through
  Vehicle; `POST /api/marketplace/users/{userId}/listings` creates a spare-part
  listing through Listings. The service supplies the owning user ID rather than
  accepting it from the request body.
- The existing dashboard and seller-reputation endpoints aggregate live
  Vehicle, Order, and Listings responses. Downstream errors are not replaced
  with empty/default data.

Vehicle creation body:

```json
{
  "vin": "VIN-TEST-1001",
  "licensePlate": "TEST-1001",
  "mileage": 12000,
  "price": 18500,
  "color": "Blue",
  "modelId": 1
}
```

Listing creation body:

```json
{
  "titre": "Filtre à huile",
  "categorie": "Moteur",
  "etat": "NEUF",
  "type": "OEM",
  "prix": 25.50,
  "stock": 10,
  "ville": "Tunis"
}
```

Add a listing to the cart:

```json
{
  "listingId": 1,
  "quantity": 2
}
```

## Asynchronous RabbitMQ workflows

`UserEventPublisher` publishes plain JSON messages to the durable topic exchange
`autohub.events`:

- `user.catalog.item.created` after a successful vehicle or listing creation.
- `user.order.created` after Order accepts checkout.

The .NET consumers also process `vehicle.status.changed`, `payment.completed`,
and `payment.failed`, recording audit entries and notifications. The consumer
bindings use separate routing keys so none overwrite another.

The API Gateway must route `/api/listings`, `/api/vehicles`, and `/api/orders`
to their corresponding Spring services. The REST call to a Spring service and the RabbitMQ publication are not one
distributed transaction. A broker failure is returned as an error; it does not
roll back a vehicle, listing, or order already accepted by its owning service.
Checkout clears the cart before publishing the order event to avoid silently
submitting the same cart twice on a client retry.

The service creates/backfills each user's shared UUID and creates `CartItems`
idempotently at startup. The cart table references the local `Users` table.
Configure the MySQL connection, Gateway URL, Eureka, and RabbitMQ settings in
`appsettings.json` or environment-specific configuration before starting the
service.
