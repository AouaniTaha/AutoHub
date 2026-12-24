# AutoHub — Garage completion + shareable local Gateway stack

Date: 2026-12-03
Owner of Garage: Oussema Belgacem
Status: awaiting approval

## 1. Intent and why

Two goals, deliberately separated:

1. **Garage (my microservice) is finished and provable** — CRUD verified, documented,
   runnable as two instances, discoverable by Eureka with a reachable IP.
2. **A fallback stack that anyone can run locally** — Eureka + Gateway + the atelier's
   gateway features, so the required screenshots (Postman through the gateway port,
   unified Swagger portal, Random load balancing on 2 instances, a second algorithm,
   circuit breaker fallback) can be produced without waiting on a teammate's machine.

The team runs **one shared Eureka** over LAN. Nobody's LAN IP is known yet, so every
IP/URL in this design comes from an environment variable with a localhost default.
Nothing is hard-coded, and the same branch works alone at home or on the team LAN.

## 2. Facts found (recon)

- Two working copies exist: WSL `/home/oussa/projects/AutoHub` and Windows
  `/mnt/c/Users/oussa/Projects/AutoHub`. Both on `feature/garage-crud`. IntelliJ runs the
  Windows copy; edits must land there.
- **No gateway exists** in `main`, `dev`, `payment`, `feat/order-service`.
- **No springdoc** in any module.
- **No Postman collection** in the repo.
- Garage today: entities, 3 repositories, `GarageController` (CRUD + services + mechanics),
  Actuator, Eureka client on 8085, MySQL password set in the committed file.
- `Backend/eureka-server` hard-codes `eureka.instance.hostname=172.20.10.3` — stale.
- Tooling: node 22, npm/npx (so `npx newman` is the Postman CLI), curl, jq, JDK 17,
  Maven 3.9.9, Spring Cloud 2025.0.0 / Boot 3.5.0 in every module.

## 3. Goals / non-goals

**Goals**
- G1 Garage exposes OpenAPI: `/v3/api-docs`, `/swagger-ui/index.html`.
- G2 Garage runs twice: 8085 and 8086, both registered, no instance-id collision.
- G3 Every external value is an env var: `EUREKA_URL`, `MY_IP`, `SERVER_PORT`.
- G4 Garage answers with `X-Garage-Instance: <port>` so load balancing is provable, not guessed.
- G5 CRUD proven with the Postman CLI against MySQL, printing status codes.
- G6 Gateway routes `/garage/**`, `/payment/**`, `/user/**`, `/vehicle/**`, `/listings/**`,
  `/order/**`, `/appointment/**` via `lb://`.
- G7 Unified Swagger portal on the Gateway listing every Spring service.
- G8 Random load balancing on **GARAGE** (two instances, we control them).
- G9 A second, non-round-robin/non-random algorithm on **PAYMENT** (gateway-side only,
  no edits to the Payment module).
- G10 Circuit breaker on the PAYMENT route with `fallbackUri=/fallback/payment`.
- G11 `/actuator` reachable through the gateway on every routed service.

**Non-goals**
- No edits to teammates' microservice code. Gateway config + Eureka env vars only.
- No push to `main`. Branch pushes only.
- No Keycloak/JWT filtering (different milestone).
- Meeting/Notification OpenAPI (non-Spring) — out of scope; documented as a limitation.
- No Docker/K8s packaging.

## 4. Approaches considered

**A. Gateway inside Garage's module.** Rejected: one process cannot be both a web MVC
service and a reactive gateway, and it would couple my deliverable to the team's.

**B. Single gateway branch off `main`, everyone uses it.** Workable, but it puts my
Garage work and the gateway in one branch, so a `main` PR mixes concerns and one revert
kills both.

**C. Two branches, one purpose each (chosen).**
- `feature/garage-crud` (mine): Garage only — springdoc, dual instance, env vars,
  `X-Garage-Instance`, README, Postman collection.
- `feature/gateway-dev-stack` (new, off `origin/main`): `Backend/Gateway`, env-var Eureka
  server config, unified Swagger, LB configs, circuit breaker, Postman collection for
  the gateway proofs.
Teammates can merge C's gateway branch into `dev` as the team's fallback stack, or ignore
it; my Garage PR stays clean and small either way.

**D. Put the gateway in `dev` directly.** Rejected: `dev` is a shared integration branch
and a force-push/deleted remote branch already exists (`origin/develop` deleted). A feature
branch is revertible and reviewable.

## 5. Design

### 5.1 Garage changes (branch `feature/garage-crud`)

`pom.xml`
- add `org.springdoc:springdoc-openapi-starter-webmvc-ui:2.8.14` (version already proven
  in this repo by the Payment module on Boot 3.5).

`application.properties`
```properties
spring.application.name=GARAGE
server.port=${SERVER_PORT:8085}
eureka.client.service-url.defaultZone=${EUREKA_URL:http://localhost:8761/eureka}
eureka.instance.ip-address=${MY_IP:}
eureka.instance.instance-id=${spring.application.name}:${server.port}
eureka.instance.prefer-ip-address=true
```
- Remove the hard-coded LAN IP and MySQL password from the committed file; MySQL
  credentials become `${DB_URL:...}`, `${DB_USER:root}`, `${DB_PASSWORD:}`.
- Keep `application-h2.properties` untouched for offline demos.

`web/InstanceHeaderFilter` (new, ~15 lines): adds `X-Garage-Instance: ${local.server.port}`.
Purpose: makes `grep -c` over N gateway calls a real load-balancing measurement.

`springdoc` config: `springdoc.swagger-ui.path=/swagger-ui.html` default; no custom
`OpenAPI` bean needed.

### 5.2 Gateway module (`Backend/Gateway`, branch `feature/gateway-dev-stack`)

`pom.xml`
- `spring-cloud-starter-gateway-server-webflux` (Gateway 4.3 artifact name for SC 2025.0.0;
  fallback to `spring-cloud-starter-gateway` if resolution fails)
- `spring-cloud-starter-netflix-eureka-client`
- `spring-cloud-starter-loadbalancer`
- `spring-cloud-starter-circuitbreaker-reactor-resilience4j`
- `springdoc-openapi-starter-webflux-ui:2.8.14`

`application.properties`
```properties
spring.application.name=GATEWAY
server.port=${GATEWAY_PORT:9999}
eureka.client.service-url.defaultZone=${EUREKA_URL:http://localhost:8761/eureka}
eureka.instance.ip-address=${MY_IP:}
eureka.instance.instance-id=${spring.application.name}:${server.port}
spring.cloud.gateway.discovery.locator.enabled=false   # explicit routes only
# routes: /garage/**, /payment/**, /user/**, /vehicle/**, /listings/**, /order/**, /appointment/**
#   each: Path=/<svc>/** , lb://<SVC> , StripPrefix=1
# per-service docs route: /<svc>/v3/api-docs -> lb://<SVC>/v3/api-docs
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.swagger-ui.urls[0].name=Garage      ; url=/garage/v3/api-docs
springdoc.swagger-ui.urls[1].name=Payment     ; url=/payment/v3/api-docs
springdoc.swagger-ui.urls[2].name=User        ; url=/user/v3/api-docs
springdoc.swagger-ui.urls[3].name=Vehicle     ; url=/vehicle/v3/api-docs
springdoc.swagger-ui.urls[4].name=Listings    ; url=/listings/v3/api-docs
springdoc.swagger-ui.urls[5].name=Order       ; url=/order/v3/api-docs
springdoc.swagger-ui.urls[6].name=Appointment ; url=/appointment/v3/api-docs
```

`config/RandomLoadBalancerConfig` + `config/PaymentWeightedLoadBalancerConfig`
- `@LoadBalancerClient(name="GARAGE", configuration=RandomLoadBalancerConfig.class)` →
  `RandomLoadBalancer`.
- `@LoadBalancerClient(name="PAYMENT", configuration=PaymentWeightedLoadBalancerConfig.class)`
  → `WeightedRandomLoadBalancer` (custom, ~40 lines) weighting `instance.metadata.weight`.
  Chosen over `zone-preference` because distribution is visible in one screenshot (3:1)
  instead of needing two zones.
- Everything else keeps the default round robin.

`web/FallbackController`
- `GET /fallback/payment` → `200 {"status":"DOWN","service":"PAYMENT","message":"Payment indisponible, réessayez"}`.

Route filter on PAYMENT
- `CircuitBreaker(name=paymentCB, fallbackUri=forward:/fallback/payment)` with
  `TimeLimiterConfig.timeoutDuration=2s`, `slidingWindowSize=5`, `failureRateThreshold=50`,
  `waitDurationInOpenState=10s`.

`eureka-server/application.properties` (same branch)
```properties
eureka.instance.hostname=${EUREKA_HOST:localhost}
server.address=0.0.0.0
```
- Keeps the dashboard self-links correct on LAN, and makes the server bind all interfaces.

### 5.3 Swagger portal mechanics

Gateway serves `/swagger-ui.html`; each entry is fetched through the gateway's own docs
route, so the portal works with or without the target service's CORS. Non-Spring services
are explicitly absent and that is stated in the README.

### 5.4 Postman CLI artefacts (committed, both branches)

`postman/AutoHub.postman_collection.json` folders:
1. `garage-direct` — POST/GET/PUT/DELETE/PATCH-ish on 8085 (real MySQL).
2. `garage-via-gateway` — same calls on 9999 `/garage/...`.
3. `lb-distribution` — 20 GETs to `/garage/api/garages`, captures `X-Garage-Instance`.
4. `crud-services-mechanics` — nested resources.
5. `circuit-breaker` — `/payment/api/...` expecting the fallback body.
6. `swagger-portal` — asserts portal HTML 200 and each `/v3/api-docs` 200.

Runner: `npx newman run ... -e postman/local.postman_environment.json --reporters cli`.
Report is captured as text for the README/answer, satisfying "imprim écran" with
reproducible evidence.

### 5.5 Verification matrix (run after the last edit, not between edits)

| Check | Command | Expected |
|---|---|---|
| Garage compiles | `mvn -q -f Backend/Garage/pom.xml compile` | BUILD SUCCESS |
| Garage 2 instances | `SERVER_PORT=8085/8086` | both `registration status: 204` |
| OpenAPI | `curl -s :8085/v3/api-docs \| jq .info.title` | `AutoHub Garage` |
| CRUD MySQL | newman folder 1 | 201/200/204 |
| Routing | newman folder 2 on :9999 | same statuses |
| Random LB | newman folder 3 | both 8085 and 8086 appear |
| Weighted LB | 20 calls `/payment/...` | ratio ≈ 3:1 when both up |
| Circuit breaker | stop Payment, call route | 200 fallback JSON |
| Unified portal | `curl :9999/swagger-ui.html` + each docs URL | 200 each |

### 5.6 Risks

- **SPRINGDOC/Boot 3.5 mismatch** → 2.8.14 already runs in this repo (Payment); if not,
  fall back to 2.7.0 and re-verify `/v3/api-docs`.
- **Gateway artifact rename** in SC 2025.0.0 → try `...-gateway-server-webflux`, else the
  legacy starter; decided by the build, not by guessing.
- **Payment not runnable locally** → PAYMENT route, weighted LB and CB config ship as
  config; distribution proof then needs the teammate's instances. CB proof still works
  (no instances → 503 → fallback).
- **Shared LAN unknown** → all URLs env-driven; README gives the exact `EUREKA_URL`,
  `MY_IP` values to set when the team meets.
- **Two copies of the repo** → edits go to the Windows copy (IntelliJ's), then synced
  to the branch; verification runs in WSL where the tooling lives.

## 6. Left to the builder

- Exact Resilience4j property keys once the starter is resolved.
- Route list trimmed to services that actually exist at run time.
- Whether `X-Garage-Instance` also wants a response-time value (not needed for the proof).
