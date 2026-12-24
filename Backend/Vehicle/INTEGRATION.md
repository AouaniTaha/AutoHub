# Vehicle integrations

## HTTP endpoints

- `POST /api/vehicles/{id}/publish` verifies the owner through Eureka-discovered User and publishes a draft.
- `GET /api/vehicles/{id}/compatible-parts?etat=&prixMax=` queries Listings and sorts by price then condition.
- `POST /api/vehicles/{id}/reserve` accepts `{"buyerId": 2, "depositAmount": 500}` and coordinates Order and Payment with compensation.
- `POST /api/vehicles/{id}/inspection` books the earliest available Garage slot through Appointment.
- `POST /api/vehicles/{id}/withdraw` withdraws a draft or published vehicle.

## RabbitMQ

Lifecycle changes publish JSON messages to the durable `autohub.events` topic exchange with routing key `vehicle.status.changed`. Vehicle consumes `payment.completed`, `payment.failed`, and `order.cancelled` from `vehicle.integration.events`; rejected messages are routed to `vehicle.integration.events.dead`. Expired reservations are released by the scheduled scan and publish `vehicle.reservation.expired`.

Configure `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, and `RABBITMQ_PASSWORD`. The compose files start RabbitMQ with a non-guest user; provide `RABBITMQ_PASSWORD` before starting them. `VEHICLE_MAX_PUBLISHED` defaults to 5, `VEHICLE_RESERVATION_DURATION` defaults to 24 hours, and `VEHICLE_RESERVATION_EXPIRY_SCAN_MS` defaults to 60 seconds.

## Eureka and downstream contracts

Configure `EUREKA_HOST` or `EUREKA_URL` for the registry, `EUREKA_INSTANCE_IP_ADDRESS` when the service must advertise a specific machine address, and `MY_IP` when an explicit host component is needed in the Eureka instance ID. Otherwise the container/host name is used. Feign clients use Eureka service IDs.

The provided gateway OpenAPI document currently has no paths. The downstream request/response DTOs in Vehicle therefore follow the endpoint and entity fields described in the integration requirements and must be aligned if those service contracts differ.
