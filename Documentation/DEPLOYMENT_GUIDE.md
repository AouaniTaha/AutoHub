# AutoHub team deployment guide

## Architecture

```text
Clients -> Gateway (8080) -> Eureka-discovered instances
                  |          User (Random)
                  |          Vehicles (Least Requests)
                  |          other registered services (default load balancing)
                  +-> CircuitBreaker -> /fallback/ms (503)

Services -> Config Server (8888) for shared configuration
Services -> Eureka (8761) for registration and discovery
```

The Gateway creates routes from Eureka registrations. The URL format is
`http://<gateway-host>:8080/<lowercase-eureka-service-id>/<service-path>`.
For example: `/user/api/users/status`, `/vehicles/api/vehicles`, and
`/usernet/api/users`. The service ID prefix is stripped before forwarding.
No route needs a machine IP or a per-service entry in the Gateway config.

## Network requirement for different computers

Eureka discovery does not provide a network tunnel. All team computers must
join one private VPN/overlay network that provides reachable, stable DNS names.
The Gateway must be able to reach every service hostname and listening port
registered in Eureka. Team members' clients need to reach only the Gateway.
Allow VPN traffic to Eureka `8761`, Config Server `8888`, Gateway `8080`, and
the service ports from the Gateway host to service hosts. Do not publish these
ports to the public internet.

Use DNS names in configuration instead of IPs. If the VPN offers no DNS, add
the VPN names to each computer's hosts file or use its stable VPN addresses.
Closed firewalls, symmetric NAT, or separate VPNs still prevent communication;
Eureka cannot solve those network conditions.

## Start infrastructure on the coordinator computer

Install Docker Desktop. In a PowerShell terminal, set the VPN DNS names of the
coordinator and start Eureka plus Config Server:

```powershell
cd Backend
$env:EUREKA_SERVER_HOST = 'autohub-hub'
$env:CONFIG_SERVER_HOST = 'autohub-hub'
docker compose -f docker-compose.infra.yml up --build -d
```

The dashboard is `http://autohub-hub:8761`; Config Server is
`http://autohub-hub:8888`. The shared Spring configuration is stored in
`Backend/config-server/src/main/resources/config-repo` and packaged/mounted
with the project; it does not depend on a teammate's local Git checkout.

## Configure and start a Java service on any team computer

In the IntelliJ run configuration for each Spring service, set:

```text
EUREKA_URL=http://autohub-hub:8761/eureka
CONFIG_SERVER_URL=http://autohub-hub:8888
EUREKA_INSTANCE_HOSTNAME=autohub-user-pc
EUREKA_PREFER_IP_ADDRESS=false
```

Replace `autohub-user-pc` with the VPN DNS name of that service's computer.
Use the same Eureka and Config Server URLs on every machine. For additional
instances of one service, use a unique port per process (for example
`USER_PORT=8083` or `VEHICLE_PORT=8085`). Each instance registers itself in
Eureka, and the Gateway sees it without a route/config edit.

Vehicle also requires a PostgreSQL database reachable from every Vehicle
instance. Set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` in each Vehicle run
configuration. Use the shared database hostname, not `localhost`, when the DB
runs on another machine. User's RabbitMQ integration can be pointed at a shared
broker with `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, and
`RABBITMQ_PASSWORD`.

For the .NET `UserNet` service, configure environment keys
`EUREKA__CLIENT__SERVICEURL=http://autohub-hub:8761/eureka/`,
`EUREKA__INSTANCE__HOSTNAME=autohub-user-pc`,
`EUREKA__INSTANCE__PREFERIPADDRESS=false`, and
`ASPNETCORE_URLS=http://0.0.0.0:8081`. It registers under `USERNET`, routed by
the Gateway as `/usernet/**`.

## Run the full local stack on one computer

```powershell
cd Backend
docker compose up --build -d --scale user=2 --scale vehicles=2
```

This starts the infrastructure, PostgreSQL, Gateway, and two User and Vehicle
containers. To scale more instances, change the `--scale` values. Compose
restarts failed containers, but it does not reschedule a failed computer's
work to another computer. For node-level automatic failover, deploy the services
to an orchestrator such as Kubernetes or Docker Swarm and run redundant Eureka,
Gateway, and database infrastructure as well.

## Verify and demonstrate

- Eureka dashboard: `http://autohub-hub:8761`; check registered service IDs,
  hostnames, and ports.
- Gateway health: `http://autohub-gateway:8080/actuator/health`.
- User request: `GET http://autohub-gateway:8080/user/api/users/status`.
- Vehicle request: `GET http://autohub-gateway:8080/vehicles/api/vehicles`.
- UserNet request: `GET http://autohub-gateway:8080/usernet/api/users`.
- Unified Swagger UI: `http://autohub-gateway:8080/swagger-ui.html`.

Import `Backend/Gateway/postman/AutoHub-Gateway.postman_collection.json` into
Postman and set its `gateway` variable to the Gateway VPN DNS name. These checks
use port `8080` for service API requests; the service ports are used by the
Gateway for internal forwarding.

To demonstrate the circuit breaker, stop every instance of a service, wait for
Eureka to remove stale registrations, then call that service through Gateway.
The fallback returns HTTP 503 at `/fallback/ms`. Restart an instance and wait
for Eureka registration before retrying.

To add a Spring service, give it Eureka Client and Config Client dependencies,
set `spring.config.import=configserver:${CONFIG_SERVER_URL}`, and add a
`<service-id>.properties` file to `config-repo`. It becomes routable after it
registers with Eureka. To show another OpenAPI document in the unified Swagger
menu, add its Gateway URL under `springdoc.swagger-ui.urls` in
`gateway.properties`.
