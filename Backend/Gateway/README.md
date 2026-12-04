# AutoHub API Gateway

Single entry point for every AutoHub microservice. Spring Cloud Gateway (WebFlux),
registered in Eureka, routing by service name (`lb://`), one load-balancing policy per
service, and a circuit breaker with a JSON fallback on PAYMENT.

## Start order

1. Eureka server (`Backend/eureka-server`) — port 8761
2. Microservices — Garage 8085 (+ 8086 for the second instance), Payment 8087, …
3. Gateway (`Backend/Gateway`) — port 9999

Everything is env-driven, so the same commands work alone or on the team LAN:

    # the machine hosting Eureka advertises itself; everyone else points at it
    EUREKA_HOST=<eureka-host-ip> mvn spring-boot:run        # in Backend/eureka-server
    EUREKA_URL=http://<eureka-host-ip>:8761/eureka mvn spring-boot:run   # every client

Defaults, which work on a single machine with no env at all:
`EUREKA_HOST=localhost`, `EUREKA_URL=http://localhost:8761/eureka`,
`GATEWAY_PORT=9999`, `SERVER_PORT=8085`.

## Routes

All routes strip the first path segment and forward to the service by its Eureka name.

| Public path | Forwards to | Notes |
|---|---|---|
| `/garage/**` | `lb://GARAGE` | Random load balancing |
| `/payment/**` | `lb://PAYMENT` | Weighted load balancing, circuit breaker |
| `/user/**` | `lb://USER` | default round robin |
| `/vehicle/**` | `lb://VEHICLE` | default round robin |
| `/listings/**` | `lb://LISTINGS` | default round robin |
| `/order/**` | `lb://ORDER` | default round robin |
| `/appointment/**` | `lb://APPOINTMENT` | default round robin |
| `/<svc>/v3/api-docs` | `lb://<SVC>` | rewritten to `/v3/api-docs` |

Example: `GET http://localhost:9999/garage/api/garages` reaches
`http://<garage-instance>:8085/api/garages`.

## Load balancing

- **GARAGE — Random** (`RandomLoadBalancer`). Two instances are expected; the response
  header `X-Garage-Instance` (added by Garage itself) shows which one answered, so the
  distribution is measured rather than assumed.
- **PAYMENT — Weighted random 3:1** (`WeightedServiceInstanceLoadBalancer`). Weight comes
  from the instance metadata key `weight` (default 1); set `eureka.instance.metadata-map.weight`
  on each Payment instance to change the split.
- Every other service keeps the default round robin.

Declared in `config/LoadBalancerPolicies` with `@LoadBalancerClient`.

## Circuit breaker and fallback

The PAYMENT route carries a Resilience4j circuit breaker named `paymentCB`, tuned in
`application.properties` (`resilience4j.circuitbreaker.configs.default.*`, 3 s time limiter).
Its state is visible at `/actuator/circuitbreakers`; it opens after 50 % failures over 5 calls
and stays open for 10 s.

When Payment is unreachable or answers 5xx, the client receives **HTTP 200** with:

    {"status":"DOWN","service":"PAYMENT","message":"Service temporairement indisponible, reessayez plus tard"}

Note on the mechanism: the stock `CircuitBreaker` filter's `fallbackUri` does not dispatch in
this Gateway version, so the response body is produced by `web/PaymentFallbackFilter`, a global
filter that runs outermost. The breaker itself still records and opens normally — both halves
are asserted by tests and visible at `/actuator/circuitbreakers`.

## Unified Swagger portal

    http://localhost:9999/swagger-ui.html

One entry per Spring service (Garage, Payment, User, Vehicle, Listings, Order, Appointment),
each document fetched live through the gateway's own `/<svc>/v3/api-docs` route. A service
that is down only breaks its own entry; the portal page still renders.

**Limitation:** Meeting (Node.js) and Notification (Python) are not Spring services and have
no OpenAPI document, so they are not in the portal. They are still reachable in Eureka and
could be added later behind a hand-written spec.

## Verified

    mvn test                                     # 11 tests, 0 failures
    npx --yes newman run postman/AutoHub-Gateway.postman_collection.json \
      -e postman/local.postman_environment.json  # 8 requests, 15 assertions, 0 failures

Eureka registry with the stack up:

    GATEWAY x1 GATEWAY:9999
    GARAGE  x2 GARAGE:8085, GARAGE:8086

Random load balancing over 20 calls through the gateway:

    X-Garage-Instance: 8085   14
    X-Garage-Instance: 8086    6

Circuit breaker with Payment stopped:

    /actuator/circuitbreakers → paymentCB state OPEN, notPermittedCalls 7
    GET /payment/api/payments → 200 {"status":"DOWN","service":"PAYMENT",...}
