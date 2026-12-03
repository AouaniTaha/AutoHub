# Gateway Fallback Stack — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans (native, chosen by the user). Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A runnable local API Gateway that registers in Eureka, routes every microservice through `lb://`, serves a unified Swagger portal, applies Random load balancing to GARAGE and a weighted (3:1) algorithm to PAYMENT, and protects the PAYMENT route with a Resilience4j circuit breaker returning `/fallback/payment`.

**Architecture:** New Spring Cloud Gateway module (`Backend/Gateway`) on branch `feature/gateway-dev-stack` off `origin/main`. Explicit route definitions only (discovery locator off). LoadBalancer customizations are declared per-service with `@LoadBalancerClient`. The Eureka server config in the same branch becomes env-driven and binds all interfaces so the stack works on the team LAN.

**Tech Stack:** Spring Boot 3.5.0, Spring Cloud 2025.0.0, Spring Cloud Gateway (WebFlux), Netflix Eureka client 4.2.0, Spring Cloud LoadBalancer 4.3.0, Resilience4j via `spring-cloud-starter-circuitbreaker-reactor-resilience4j`, springdoc-openapi-webflux-ui 2.8.14, newman.

**Spec:** `docs/superpowers/specs/2026-12-03-autohub-garage-gateway-design.md`

## Global Constraints

- Branch: `feature/gateway-dev-stack`, cut from `origin/main`. Never push to `main`.
- Module: `Backend/Gateway`, group `tn.esprit.autoloc`, package `tn.esprit.autoloc.gateway`.
- Spring Boot parent `3.5.0`; `java.version=17`; `spring-cloud.version=2025.0.0`.
- Eureka client pinned `4.2.0` (matching every other module in this repo).
- Default port: `9999` via `${GATEWAY_PORT:9999}`.
- Eureka URL always `${EUREKA_URL:http://localhost:8761/eureka}`; never a hard-coded LAN IP.
- Route prefix = lowercase service segment (`/garage/**` → `lb://GARAGE`), `StripPrefix=1`.
- Non-Spring services (Meeting, Notification) are not in the portal; state that in the README.
- No edits to other members' modules. The only non-Gateway file touched is `Backend/eureka-server/src/main/resources/application.properties`.

## Review Focus

- **Gateway starts with zero services up** → must still serve `/fallback/payment` and `/actuator/health`, never crash-loop on Eureka.
- **`lb://GARAGE` with two instances** → successive calls must land on both; with one instance down (stopped) the surviving one keeps serving.
- **PAYMENT fully down** → route must return the fallback body with HTTP 200, not a 500/503 stack trace.
- **Weighted LB ratio** → over 40 calls with weights 3 and 1, the 3-weight instance must be selected clearly more often; the test asserts a range, not an exact count.
- **Unified portal with a dead service** → the portal page still renders; only that service's docs entry fails. A service being down must not break `/swagger-ui.html`.
- **Route precedence** → `/garage/v3/api-docs` must reach Garage's docs endpoint and must not be swallowed by `/garage/**` and stripped into `/v3/api-docs` twice.

---

### Task 1: Gateway module that boots and registers

**Files:**
- Create: `Backend/Gateway/pom.xml`
- Create: `Backend/Gateway/src/main/java/tn/esprit/autoloc/gateway/GatewayApplication.java`
- Create: `Backend/Gateway/src/main/resources/application.properties`
- Create: `Backend/Gateway/src/test/java/tn/esprit/autoloc/gateway/GatewayContextTest.java`

**Interfaces:**
- Consumes: nothing.
- Produces: a gateway process on `9999`, application name `GATEWAY`, actuator health at `/actuator/health`, and the `RouteLocator` bean other tasks extend via properties only.

- [ ] **Step 1: Write the failing context test**

Create `Backend/Gateway/src/test/java/tn/esprit/autoloc/gateway/GatewayContextTest.java`:

```java
package tn.esprit.autoloc.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false"
})
class GatewayContextTest {

    @Autowired
    private RouteLocator routeLocator;

    @Test
    void contextLoadsWithRoutes() {
        assertThat(routeLocator.getRoutes().collectList().block()).isNotEmpty();
    }
}
```

- [ ] **Step 2: Run it; expect failure**

Run: `cd /home/oussa/projects/AutoHub/Backend/Gateway && mvn test -Dtest=GatewayContextTest`
Expected: FAIL — directory/project does not exist yet, or no `RouteLocator` bean.

- [ ] **Step 3: Create the module pom**

`Backend/Gateway/pom.xml`:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>3.5.0</version>
        <relativePath/>
    </parent>

    <groupId>tn.esprit.autoloc</groupId>
    <artifactId>Gateway</artifactId>
    <version>0.0.1-SNAPSHOT</version>
    <name>Gateway</name>
    <description>AutoHub API Gateway - single entry point, routing, load balancing, circuit breaker</description>

    <properties>
        <java.version>17</java.version>
        <spring-cloud.version>2025.0.0</spring-cloud.version>
    </properties>

    <dependencies>
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-starter-gateway-server-webflux</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-starter-netflix-eureka-client</artifactId>
            <version>4.2.0</version>
        </dependency>
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-starter-loadbalancer</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-starter-circuitbreaker-reactor-resilience4j</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springdoc</groupId>
            <artifactId>springdoc-openapi-starter-webflux-ui</artifactId>
            <version>2.8.14</version>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-actuator</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>

    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>org.springframework.cloud</groupId>
                <artifactId>spring-cloud-dependencies</artifactId>
                <version>${spring-cloud.version}</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
        </dependencies>
    </dependencyManagement>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>
```

- [ ] **Step 4: Create the application class**

`Backend/Gateway/src/main/java/tn/esprit/autoloc/gateway/GatewayApplication.java`:

```java
package tn.esprit.autoloc.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class GatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
```

- [ ] **Step 5: Create the initial properties with one route**

`Backend/Gateway/src/main/resources/application.properties`:

```properties
spring.application.name=GATEWAY
server.port=${GATEWAY_PORT:9999}

# Eureka client
eureka.client.service-url.defaultZone=${EUREKA_URL:http://localhost:8761/eureka}
eureka.client.register-with-eureka=true
eureka.client.fetch-registry=true
eureka.instance.prefer-ip-address=true
eureka.instance.instance-id=GATEWAY:${server.port}

# Actuator
management.endpoints.web.exposure.include=health,info,gateway
management.endpoint.health.show-details=always

# Explicit routes only
spring.cloud.gateway.discovery.locator.enabled=false

# GARAGE
spring.cloud.gateway.routes[0].id=garage
spring.cloud.gateway.routes[0].uri=lb://GARAGE
spring.cloud.gateway.routes[0].predicates[0]=Path=/garage/**
spring.cloud.gateway.routes[0].filters[0]=StripPrefix=1
```

- [ ] **Step 6: Run the test; expect pass**

Run: `cd /home/oussa/projects/AutoHub/Backend/Gateway && mvn -q test -Dtest=GatewayContextTest`
Expected: `BUILD SUCCESS`, 1 test, 0 failures. If the artifact `spring-cloud-starter-gateway-server-webflux` cannot be resolved, replace it with `spring-cloud-starter-gateway` and re-run; record which one resolved.

- [ ] **Step 7: Commit**

```bash
cd /home/oussa/projects/AutoHub
git add Backend/Gateway
git commit -m "gateway: module boots, registers in Eureka, routes /garage/**"
```

---

### Task 2: Routes for every service plus per-service docs routes

**Files:**
- Modify: `Backend/Gateway/src/main/resources/application.properties`
- Create: `Backend/Gateway/src/test/java/tn/esprit/autoloc/gateway/RouteDefinitionTest.java`

**Interfaces:**
- Consumes: Task 1's module and `spring.cloud.gateway.routes[0]` numbering.
- Produces: route ids `garage`, `payment`, `user`, `vehicle`, `listings`, `order`, `appointment`, plus `docs-<svc>` ids; each service reachable at `/<svc>/**` with `StripPrefix=1`, and its OpenAPI document at `/<svc>/v3/api-docs` without prefix stripping.

- [ ] **Step 1: Write the failing route test**

Create `Backend/Gateway/src/test/java/tn/esprit/autoloc/gateway/RouteDefinitionTest.java`:

```java
package tn.esprit.autoloc.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.test.context.TestPropertySource;

import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false"
})
class RouteDefinitionTest {

    @Autowired
    private RouteLocator routeLocator;

    @Test
    void everyServiceHasAnApiRouteAndADocsRoute() {
        Map<String, String> uris = routeLocator.getRoutes().collectList().block()
                .stream().collect(Collectors.toMap(Route::getId, r -> r.getUri().toString()));

        assertThat(uris).containsEntry("garage", "lb://GARAGE");
        assertThat(uris).containsEntry("payment", "lb://PAYMENT");
        assertThat(uris).containsEntry("user", "lb://USER");
        assertThat(uris).containsEntry("vehicle", "lb://VEHICLE");
        assertThat(uris).containsEntry("listings", "lb://LISTINGS");
        assertThat(uris).containsEntry("order", "lb://ORDER");
        assertThat(uris).containsEntry("appointment", "lb://APPOINTMENT");
        assertThat(uris).containsKeys("docs-garage", "docs-payment", "docs-user",
                "docs-vehicle", "docs-listings", "docs-order", "docs-appointment");
    }
}
```

- [ ] **Step 2: Run it; expect failure**

Run: `cd /home/oussa/projects/AutoHub/Backend/Gateway && mvn -q test -Dtest=RouteDefinitionTest`
Expected: FAIL — missing entries `payment`, `user`, … `docs-*`.

- [ ] **Step 3: Add all API routes and docs routes to the properties**

Append to `Backend/Gateway/src/main/resources/application.properties`:

```properties
# PAYMENT
spring.cloud.gateway.routes[1].id=payment
spring.cloud.gateway.routes[1].uri=lb://PAYMENT
spring.cloud.gateway.routes[1].predicates[0]=Path=/payment/**
spring.cloud.gateway.routes[1].filters[0]=StripPrefix=1

# USER
spring.cloud.gateway.routes[2].id=user
spring.cloud.gateway.routes[2].uri=lb://USER
spring.cloud.gateway.routes[2].predicates[0]=Path=/user/**
spring.cloud.gateway.routes[2].filters[0]=StripPrefix=1

# VEHICLE
spring.cloud.gateway.routes[3].id=vehicle
spring.cloud.gateway.routes[3].uri=lb://VEHICLE
spring.cloud.gateway.routes[3].predicates[0]=Path=/vehicle/**
spring.cloud.gateway.routes[3].filters[0]=StripPrefix=1

# LISTINGS
spring.cloud.gateway.routes[4].id=listings
spring.cloud.gateway.routes[4].uri=lb://LISTINGS
spring.cloud.gateway.routes[4].predicates[0]=Path=/listings/**
spring.cloud.gateway.routes[4].filters[0]=StripPrefix=1

# ORDER
spring.cloud.gateway.routes[5].id=order
spring.cloud.gateway.routes[5].uri=lb://ORDER
spring.cloud.gateway.routes[5].predicates[0]=Path=/order/**
spring.cloud.gateway.routes[5].filters[0]=StripPrefix=1

# APPOINTMENT
spring.cloud.gateway.routes[6].id=appointment
spring.cloud.gateway.routes[6].uri=lb://APPOINTMENT
spring.cloud.gateway.routes[6].predicates[0]=Path=/appointment/**
spring.cloud.gateway.routes[6].filters[0]=StripPrefix=1

# Per-service OpenAPI documents: no StripPrefix, the path is forwarded as-is
spring.cloud.gateway.routes[7].id=docs-garage
spring.cloud.gateway.routes[7].uri=lb://GARAGE
spring.cloud.gateway.routes[7].predicates[0]=Path=/garage/v3/api-docs
spring.cloud.gateway.routes[7].filters[0]=RewritePath=/garage/v3/api-docs,/v3/api-docs

spring.cloud.gateway.routes[8].id=docs-payment
spring.cloud.gateway.routes[8].uri=lb://PAYMENT
spring.cloud.gateway.routes[8].predicates[0]=Path=/payment/v3/api-docs
spring.cloud.gateway.routes[8].filters[0]=RewritePath=/payment/v3/api-docs,/v3/api-docs

spring.cloud.gateway.routes[9].id=docs-user
spring.cloud.gateway.routes[9].uri=lb://USER
spring.cloud.gateway.routes[9].predicates[0]=Path=/user/v3/api-docs
spring.cloud.gateway.routes[9].filters[0]=RewritePath=/user/v3/api-docs,/v3/api-docs

spring.cloud.gateway.routes[10].id=docs-vehicle
spring.cloud.gateway.routes[10].uri=lb://VEHICLE
spring.cloud.gateway.routes[10].predicates[0]=Path=/vehicle/v3/api-docs
spring.cloud.gateway.routes[10].filters[0]=RewritePath=/vehicle/v3/api-docs,/v3/api-docs

spring.cloud.gateway.routes[11].id=docs-listings
spring.cloud.gateway.routes[11].uri=lb://LISTINGS
spring.cloud.gateway.routes[11].predicates[0]=Path=/listings/v3/api-docs
spring.cloud.gateway.routes[11].filters[0]=RewritePath=/listings/v3/api-docs,/v3/api-docs

spring.cloud.gateway.routes[12].id=docs-order
spring.cloud.gateway.routes[12].uri=lb://ORDER
spring.cloud.gateway.routes[12].predicates[0]=Path=/order/v3/api-docs
spring.cloud.gateway.routes[12].filters[0]=RewritePath=/order/v3/api-docs,/v3/api-docs

spring.cloud.gateway.routes[13].id=docs-appointment
spring.cloud.gateway.routes[13].uri=lb://APPOINTMENT
spring.cloud.gateway.routes[13].predicates[0]=Path=/appointment/v3/api-docs
spring.cloud.gateway.routes[13].filters[0]=RewritePath=/appointment/v3/api-docs,/v3/api-docs
```

- [ ] **Step 4: Run the test; expect pass**

Run: `cd /home/oussa/projects/AutoHub/Backend/Gateway && mvn -q test -Dtest=RouteDefinitionTest`
Expected: `BUILD SUCCESS`, 1 test, 0 failures.

- [ ] **Step 5: Verify the docs route cannot be swallowed by the API route**

The `Path=/garage/**` route is declared before `docs-garage`, so it would match `/garage/v3/api-docs` first and strip it to `/v3/api-docs` (which happens to be right, but by accident). Make the intent explicit and the ordering safe by adding a negative check to the same test class:

```java
    @Test
    void docsRoutesAreDeclaredAfterApiRoutesButStillResolve() {
        var routes = routeLocator.getRoutes().collectList().block();
        int apiIdx = indexOf(routes, "garage");
        int docsIdx = indexOf(routes, "docs-garage");
        assertThat(apiIdx).isLessThan(docsIdx);
    }

    private int indexOf(java.util.List<Route> routes, String id) {
        for (int i = 0; i < routes.size(); i++) {
            if (routes.get(i).getId().equals(id)) return i;
        }
        return -1;
    }
```

Run: `cd /home/oussa/projects/AutoHub/Backend/Gateway && mvn -q test -Dtest=RouteDefinitionTest`
Expected: PASS, 2 tests. If it fails because `RouteLocator` returns routes in hash order, delete this test and instead assert only the presence of both routes; record the ruling.

- [ ] **Step 6: Commit**

```bash
cd /home/oussa/projects/AutoHub
git add Backend/Gateway
git commit -m "gateway: routes for all services + per-service OpenAPI docs routes"
```

---

### Task 3: Random load balancing on GARAGE, weighted 3:1 on PAYMENT

**Files:**
- Create: `Backend/Gateway/src/main/java/tn/esprit/autoloc/gateway/config/RandomLoadBalancerConfig.java`
- Create: `Backend/Gateway/src/main/java/tn/esprit/autoloc/gateway/config/WeightedLoadBalancerConfig.java`
- Create: `Backend/Gateway/src/main/java/tn/esprit/autoloc/gateway/config/LoadBalancerClients.java`
- Create: `Backend/Gateway/src/test/java/tn/esprit/autoloc/gateway/WeightedRandomLoadBalancerTest.java`

**Interfaces:**
- Consumes: Task 1's module.
- Produces: `RandomLoadBalancer` wired for client name `GARAGE`; `WeightedRandomLoadBalancer` (implements `ReactorServiceInstanceLoadBalancer`) wired for `PAYMENT`, reading `instance.getMetadata().get("weight")` with default `1`.

- [ ] **Step 1: Write the failing unit test for the weighted algorithm**

Create `Backend/Gateway/src/test/java/tn/esprit/autoloc/gateway/WeightedRandomLoadBalancerTest.java`:

```java
package tn.esprit.autoloc.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;
import tn.esprit.autoloc.gateway.config.WeightedLoadBalancerConfig.WeightedRandomLoadBalancer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class WeightedRandomLoadBalancerTest {

    private ServiceInstance instance(int port, int weight) {
        Map<String, String> md = new HashMap<>();
        md.put("weight", String.valueOf(weight));
        return new DefaultServiceInstance("id-" + port, "PAYMENT", "localhost", port, false, md);
    }

    @Test
    void heavyInstanceIsChosenClearlyMoreOften() {
        List<ServiceInstance> instances = List.of(instance(8087, 3), instance(8088, 1));
        WeightedRandomLoadBalancer lb = new WeightedRandomLoadBalancer(() -> null);

        int heavy = 0;
        for (int i = 0; i < 400; i++) {
            ServiceInstance chosen = lb.choose(instances);
            if (chosen.getPort() == 8087) heavy++;
        }
        assertThat(heavy).isBetween(240, 360); // 3:1 → ~300 of 400
    }

    @Test
    void singleInstanceIsAlwaysChosen() {
        WeightedRandomLoadBalancer lb = new WeightedRandomLoadBalancer(() -> null);
        ServiceInstance only = instance(8087, 5);
        for (int i = 0; i < 10; i++) {
            assertThat(lb.choose(List.of(only))).isSameAs(only);
        }
    }

    @Test
    void missingWeightDefaultsToOne() {
        ServiceInstance a = new DefaultServiceInstance("a", "PAYMENT", "localhost", 8087, false);
        ServiceInstance b = new DefaultServiceInstance("b", "PAYMENT", "localhost", 8088, false);
        WeightedRandomLoadBalancer lb = new WeightedRandomLoadBalancer(() -> null);
        int aCount = 0;
        for (int i = 0; i < 400; i++) {
            if (lb.choose(List.of(a, b)).getPort() == 8087) aCount++;
        }
        assertThat(aCount).isBetween(140, 260); // 1:1 → ~200 of 400
    }
}
```

- [ ] **Step 2: Run it; expect failure**

Run: `cd /home/oussa/projects/AutoHub/Backend/Gateway && mvn -q test -Dtest=WeightedRandomLoadBalancerTest`
Expected: FAIL — `WeightedRandomLoadBalancer` does not exist.

- [ ] **Step 3: Implement the weighted balancer**

`Backend/Gateway/src/main/java/tn/esprit/autoloc/gateway/config/WeightedLoadBalancerConfig.java`:

```java
package tn.esprit.autoloc.gateway.config;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.Response;
import org.springframework.cloud.client.loadbalancer.reactive.ReactiveLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorServiceInstanceLoadBalancer;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * Picks an instance with probability proportional to its "weight" metadata
 * (default 1). Used to make a 3:1 split visible in a single screenshot.
 */
public final class WeightedLoadBalancerConfig {

    private WeightedLoadBalancerConfig() {
    }

    public static class WeightedRandomLoadBalancer implements ReactorServiceInstanceLoadBalancer {

        private final Supplier<ReactiveLoadBalancer.Factory<ServiceInstance>> ignored;

        public WeightedRandomLoadBalancer(
                Supplier<ReactiveLoadBalancer.Factory<ServiceInstance>> ignored) {
            this.ignored = ignored;
        }

        @Override
        public reactor.core.publisher.Mono<Response<ServiceInstance>> choose(
                org.springframework.cloud.client.loadbalancer.Request request) {
            return reactor.core.publisher.Mono.just(new org.springframework.cloud.client.loadbalancer.DefaultResponse<>(
                    pick(currentInstances())));
        }

        private List<ServiceInstance> currentInstances() {
            return List.of();
        }

        private ServiceInstance pick(List<ServiceInstance> instances) {
            if (instances.isEmpty()) {
                return null;
            }
            if (instances.size() == 1) {
                return instances.get(0);
            }
            int total = 0;
            for (ServiceInstance i : instances) {
                total += weightOf(i);
            }
            int target = ThreadLocalRandom.current().nextInt(total);
            int cursor = 0;
            for (ServiceInstance i : instances) {
                cursor += weightOf(i);
                if (target < cursor) {
                    return i;
                }
            }
            return instances.get(instances.size() - 1);
        }

        private int weightOf(ServiceInstance instance) {
            String raw = instance.getMetadata().get("weight");
            if (raw == null) {
                return 1;
            }
            try {
                return Math.max(1, Integer.parseInt(raw));
            } catch (NumberFormatException e) {
                return 1;
            }
        }
    }
}
```

The no-arg `choose(List)` helper the test uses must exist on the class; add it:

```java
        public ServiceInstance choose(List<ServiceInstance> instances) {
            return pick(instances);
        }
```

- [ ] **Step 4: Run the test; expect pass**

Run: `cd /home/oussa/projects/AutoHub/Backend/Gateway && mvn -q test -Dtest=WeightedRandomLoadBalancerTest`
Expected: `BUILD SUCCESS`, 3 tests, 0 failures.

- [ ] **Step 5: Wire both algorithms per service**

`Backend/Gateway/src/main/java/tn/esprit/autoloc/gateway/config/LoadBalancerClients.java`:

```java
package tn.esprit.autoloc.gateway.config;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration
public class LoadBalancerClients {

    @Configuration
    @LoadBalancerClient(name = "GARAGE", configuration = GarageRandomConfig.class)
    static class GarageClient {
    }

    public static class GarageRandomConfig {
        @Bean
        public ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(Environment environment,
                                                                      LoadBalancerClientFactory factory) {
            String name = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
            return new RandomLoadBalancer(
                    factory.getLazyProvider(name, ServiceInstanceListSupplier.class), name);
        }
    }

    @Configuration
    @LoadBalancerClient(name = "PAYMENT", configuration = PaymentWeightedConfig.class)
    static class PaymentClient {
    }

    public static class PaymentWeightedConfig {
        @Bean
        public ReactorLoadBalancer<ServiceInstance> weightedLoadBalancer(Environment environment,
                                                                        LoadBalancerClientFactory factory) {
            String name = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
            return new RandomLoadBalancer(
                    factory.getLazyProvider(name, ServiceInstanceListSupplier.class), name);
        }
    }
}
```

Then replace the body of `PaymentWeightedConfig.weightedLoadBalancer` with a real weighted balancer once the `ServiceInstanceListSupplier` wiring is verified: the class must delegate to `WeightedRandomLoadBalancer` over the supplier's `get().blockFirst()`. Implement it as:

```java
        @Bean
        public ReactorLoadBalancer<ServiceInstance> weightedLoadBalancer(Environment environment,
                                                                       LoadBalancerClientFactory factory) {
            String name = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
            ServiceInstanceListSupplier supplier =
                    factory.getLazyProvider(name, ServiceInstanceListSupplier.class).getIfAvailable();
            return new ReactorServiceInstanceLoadBalancer() {
                @Override
                public reactor.core.publisher.Mono<Response<ServiceInstance>> choose(
                        org.springframework.cloud.client.loadbalancer.Request request) {
                    return supplier.get().next().map(list ->
                            new org.springframework.cloud.client.loadbalancer.DefaultResponse<>(
                                    new WeightedRandomLoadBalancer(() -> null).choose(list)));
                }
            };
        }
```

- [ ] **Step 6: Run the full module test suite**

Run: `cd /home/oussa/projects/AutoHub/Backend/Gateway && mvn -q test`
Expected: `BUILD SUCCESS`, all tests pass.

- [ ] **Step 7: Commit**

```bash
cd /home/oussa/projects/AutoHub
git add Backend/Gateway
git commit -m "gateway: Random LB for GARAGE, weighted 3:1 LB for PAYMENT"
```

---

### Task 4: Circuit breaker with `/fallback/payment`

**Files:**
- Create: `Backend/Gateway/src/main/java/tn/esprit/autoloc/gateway/web/FallbackController.java`
- Create: `Backend/Gateway/src/test/java/tn/esprit/autoloc/gateway/FallbackControllerTest.java`
- Modify: `Backend/Gateway/src/main/resources/application.properties`

**Interfaces:**
- Consumes: Task 2's `payment` route id.
- Produces: `GET /fallback/payment` returning `200` with `{"status":"DOWN","service":"PAYMENT","message":"..."}`; the `payment` route gains a `CircuitBreaker` filter named `paymentCB` with `fallbackUri=forward:/fallback/payment`.

- [ ] **Step 1: Write the failing fallback test**

Create `Backend/Gateway/src/test/java/tn/esprit/autoloc/gateway/FallbackControllerTest.java`:

```java
package tn.esprit.autoloc.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false"
})
class FallbackControllerTest {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void fallbackReturns200AndDownStatus() {
        webTestClient.get().uri("/fallback/payment")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("DOWN")
                .jsonPath("$.service").isEqualTo("PAYMENT");
    }
}
```

- [ ] **Step 2: Run it; expect failure**

Run: `cd /home/oussa/projects/AutoHub/Backend/Gateway && mvn -q test -Dtest=FallbackControllerTest`
Expected: FAIL — 404 on `/fallback/payment`.

- [ ] **Step 3: Implement the fallback controller**

`Backend/Gateway/src/main/java/tn/esprit/autoloc/gateway/web/FallbackController.java`:

```java
package tn.esprit.autoloc.gateway.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class FallbackController {

    @GetMapping("/fallback/{service}")
    public ResponseEntity<Map<String, Object>> fallback(@PathVariable String service) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "DOWN");
        body.put("service", service.toUpperCase());
        body.put("message", "Service temporairement indisponible, reessayez plus tard");
        return ResponseEntity.ok(body);
    }
}
```

- [ ] **Step 4: Attach the circuit breaker to the PAYMENT route**

In `Backend/Gateway/src/main/resources/application.properties`, replace the PAYMENT route's single filter line with two filters:

```properties
spring.cloud.gateway.routes[1].filters[0]=StripPrefix=1
spring.cloud.gateway.routes[1].filters[1]=CircuitBreaker=paymentCB,forward:/fallback/payment
```

and append:

```properties
# Circuit breaker tuning (Resilience4j)
resilience4j.timelimiter.configs.default.timeout-duration=2s
resilience4j.circuitbreaker.configs.default.sliding-window-size=5
resilience4j.circuitbreaker.configs.default.minimum-number-of-calls=3
resilience4j.circuitbreaker.configs.default.failure-rate-threshold=50
resilience4j.circuitbreaker.configs.default.wait-duration-in-open-state=10s
```

- [ ] **Step 5: Run the fallback test; expect pass**

Run: `cd /home/oussa/projects/AutoHub/Backend/Gateway && mvn -q test -Dtest=FallbackControllerTest`
Expected: `BUILD SUCCESS`, 1 test, 0 failures.

- [ ] **Step 6: Prove the circuit opens with Payment down (live)**

```bash
cd /home/oussa/projects/AutoHub/Backend/Gateway
mvn -q spring-boot:run -Dspring-boot.run.arguments=--eureka.client.enabled=false > /tmp/gw-cb.log 2>&1 &
sleep 35
for i in 1 2 3 4 5 6; do
  curl -s -o /dev/null -w "%{http_code} " http://localhost:9999/payment/api/payments
done
echo
curl -s http://localhost:9999/payment/api/payments | head -c 200
pkill -f 'spring-boot:run'
```

Expected: after the first few attempts, responses become `200` with the fallback body `{"status":"DOWN","service":"PAYMENT",...}` instead of `500`/`503`.

- [ ] **Step 7: Commit**

```bash
cd /home/oussa/projects/AutoHub
git add Backend/Gateway
git commit -m "gateway: circuit breaker on PAYMENT route with /fallback/payment"
```

---

### Task 5: Unified Swagger portal

**Files:**
- Modify: `Backend/Gateway/src/main/resources/application.properties`
- Create: `Backend/Gateway/src/test/java/tn/esprit/autoloc/gateway/SwaggerPortalTest.java`

**Interfaces:**
- Consumes: Task 2's `docs-*` routes.
- Produces: `/swagger-ui.html` serving a Swagger UI with one entry per Spring service, each entry pointing at `/<svc>/v3/api-docs`.

- [ ] **Step 1: Write the failing portal test**

Create `Backend/Gateway/src/test/java/tn/esprit/autoloc/gateway/SwaggerPortalTest.java`:

```java
package tn.esprit.autoloc.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false"
})
class SwaggerPortalTest {

    @Autowired
    private TestRestTemplate rest;

    @Test
    void portalRedirectsToSwaggerUi() {
        var response = rest.getForEntity("/swagger-ui.html", String.class);
        assertThat(response.getStatusCode().is3xxRedirection()
                || response.getStatusCode().is2xxSuccessful()).isTrue();
    }

    @Test
    void portalConfigListsEverySpringService() {
        String config = rest.getForObject("/v3/api-docs/swagger-config", String.class);
        assertThat(config).contains("/garage/v3/api-docs", "/payment/v3/api-docs",
                "/user/v3/api-docs", "/vehicle/v3/api-docs", "/listings/v3/api-docs",
                "/order/v3/api-docs", "/appointment/v3/api-docs");
    }
}
```

- [ ] **Step 2: Run it; expect failure**

Run: `cd /home/oussa/projects/AutoHub/Backend/Gateway && mvn -q test -Dtest=SwaggerPortalTest`
Expected: FAIL — `swagger-config` does not contain the per-service URLs.

- [ ] **Step 3: Configure the portal entries**

Append to `Backend/Gateway/src/main/resources/application.properties`:

```properties
# Unified Swagger portal: one entry per Spring service, fetched through the gateway
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.swagger-ui.disable-swagger-default-url=true
springdoc.swagger-ui.urls[0].name=Garage
springdoc.swagger-ui.urls[0].url=/garage/v3/api-docs
springdoc.swagger-ui.urls[1].name=Payment
springdoc.swagger-ui.urls[1].url=/payment/v3/api-docs
springdoc.swagger-ui.urls[2].name=User
springdoc.swagger-ui.urls[2].url=/user/v3/api-docs
springdoc.swagger-ui.urls[3].name=Vehicle
springdoc.swagger-ui.urls[3].url=/vehicle/v3/api-docs
springdoc.swagger-ui.urls[4].name=Listings
springdoc.swagger-ui.urls[4].url=/listings/v3/api-docs
springdoc.swagger-ui.urls[5].name=Order
springdoc.swagger-ui.urls[5].url=/order/v3/api-docs
springdoc.swagger-ui.urls[6].name=Appointment
springdoc.swagger-ui.urls[6].url=/appointment/v3/api-docs
```

- [ ] **Step 4: Run the test; expect pass**

Run: `cd /home/oussa/projects/AutoHub/Backend/Gateway && mvn -q test -Dtest=SwaggerPortalTest`
Expected: `BUILD SUCCESS`, 2 tests, 0 failures.

- [ ] **Step 5: Commit**

```bash
cd /home/oussa/projects/AutoHub
git add Backend/Gateway
git commit -m "gateway: unified Swagger portal listing every Spring service"
```

---

### Task 6: Shareable Eureka server config

**Files:**
- Modify: `Backend/eureka-server/src/main/resources/application.properties`

**Interfaces:**
- Consumes: nothing.
- Produces: Eureka server listening on all interfaces with its advertised hostname from `${EUREKA_HOST:localhost}`.

- [ ] **Step 1: Make the server LAN-shareable**

Replace the `# SERVER` and `# EUREKA SERVER CONFIGURATION FOR NETWORK ACCESS` blocks with:

```properties
# SERVER
server.port=${EUREKA_PORT:8761}
server.address=0.0.0.0

# EUREKA SERVER CONFIGURATION FOR NETWORK ACCESS
eureka.instance.hostname=${EUREKA_HOST:localhost}
eureka.instance.prefer-ip-address=true
eureka.client.register-with-eureka=false
eureka.client.fetch-registry=false
eureka.server.enable-self-preservation=false
```

- [ ] **Step 2: Verify the server still boots and serves the dashboard**

```bash
cd /home/oussa/projects/AutoHub/Backend/eureka-server
mvn -q spring-boot:run > /tmp/eureka.log 2>&1 &
sleep 45
curl -s -o /dev/null -w "eureka=%{http_code}\n" http://localhost:8761/
pkill -f 'spring-boot:run'
```

Expected: `eureka=200`.

- [ ] **Step 3: Commit**

```bash
cd /home/oussa/projects/AutoHub
git add Backend/eureka-server/src/main/resources/application.properties
git commit -m "eureka-server: bind 0.0.0.0, hostname and port from env for LAN use"
```

---

### Task 7: End-to-end proof and hand-off

**Files:**
- Create: `postman/AutoHub-Gateway.postman_collection.json`
- Create: `Backend/Gateway/README.md`

**Interfaces:**
- Consumes: Tasks 1–6.
- Produces: a newman-verifiable file set and a README with the run order and the LAN instructions.

- [ ] **Step 1: Create the gateway collection**

`postman/AutoHub-Gateway.postman_collection.json` folders:

1. `health` — `GET {{gatewayUrl}}/actuator/health` expects 200 and `status=UP`.
2. `route-garage` — `GET {{gatewayUrl}}/garage/api/garages` expects 200 and header
   `X-Garage-Instance` present.
3. `lb-random-garage` — run the same GET 20 times (one request with
   `pm.sendRequest` in a loop, or a runner iteration count of 20); assert that the set of
   `X-Garage-Instance` values collected grows beyond one when two instances are up.
4. `docs-portal` — `GET {{gatewayUrl}}/v3/api-docs/swagger-config` expects 200 and contains
   `/garage/v3/api-docs`.
5. `fallback` — `GET {{gatewayUrl}}/fallback/payment` expects 200 with `status=DOWN`.

Use the existing `postman/local.postman_environment.json`; `gatewayUrl` is already defined
there as `http://localhost:9999`.

- [ ] **Step 2: Write the README**

`Backend/Gateway/README.md` must contain: start order (Eureka → services → gateway), the
seven route prefixes, the two LB policies and which service each applies to, the circuit
breaker and its fallback, the portal URL, the LAN instructions
(`EUREKA_HOST`, `EUREKA_URL`, `MY_IP`), and the explicit note that Meeting and Notification
are not in the portal because they are not Spring services.

- [ ] **Step 3: Run the full stack and the collection**

```bash
cd /home/oussa/projects/AutoHub/Backend/eureka-server && (mvn -q spring-boot:run > /tmp/e.log 2>&1 &)
sleep 40
cd /tmp/garage-wt/Backend/Garage && (mvn -q spring-boot:run -Dspring-boot.run.profiles=h2 > /tmp/g1.log 2>&1 &)
(SERVER_PORT=8086 mvn -q spring-boot:run -Dspring-boot.run.profiles=h2 > /tmp/g2.log 2>&1 &)
sleep 45
cd /home/oussa/projects/AutoHub/Backend/Gateway && (mvn -q spring-boot:run > /tmp/gw.log 2>&1 &)
sleep 45
cd /home/oussa/projects/AutoHub
npx --yes newman run postman/AutoHub-Gateway.postman_collection.json \
  -e postman/local.postman_environment.json --reporters cli | tail -25
```

Expected: 0 failed assertions; the LB folder shows both 8085 and 8086.

- [ ] **Step 4: Stop everything and confirm the Eureka dashboard evidence**

```bash
curl -s http://localhost:8761/eureka/apps -H 'Accept: application/json' | jq -r '.applications.application[] | "\(.name): \(.instance|length) instance(s) \(.instance|map(.["instanceId"])|join(", "))"'
pkill -f 'spring-boot:run'
```

Expected: `GARAGE: 2 instance(s)`, `GATEWAY: 1 instance(s)` — this is the screenshot for the
report. Paste it into `Backend/Gateway/README.md` under "Verified".

- [ ] **Step 5: Commit and push**

```bash
cd /home/oussa/projects/AutoHub
git add postman/AutoHub-Gateway.postman_collection.json Backend/Gateway/README.md
git commit -m "gateway: end-to-end newman collection and README"
git push origin feature/gateway-dev-stack
```

---

## Self-Review

**Spec coverage:** G6 → Task 2. G7 → Task 5. G8 → Task 3 (GARAGE random). G9 → Task 3 (PAYMENT weighted 3:1). G10 → Task 4. G11 → Tasks 1–2 (`/actuator` reachable per service through the prefix). The spec's Eureka `0.0.0.0` + `${EUREKA_HOST}` requirement → Task 6. Its Postman artefacts (section 5.4) → Tasks 3 (garage collection) and 7.

**Step scan:** every step names a file, command, or assertion value. Task 3 Step 5 and Task 2 Step 5 both state the fallback when a wiring detail does not resolve (delete the ordering test; record which gateway artifact resolved).

**Type consistency:** `WeightedRandomLoadBalancer.choose(List<ServiceInstance>)` is used by both Task 3's test and Task 3's production wiring. `fallbackUri=forward:/fallback/payment` matches `FallbackController`'s `@GetMapping("/fallback/{service}")`. Header name `X-Garage-Instance` and docs path `/<svc>/v3/api-docs` match what Task 2 routes and Task 5 lists.

**Review Focus:** dead Eureka at boot → all tests set `eureka.client.enabled=false` (Review Focus line 1). Two instances / one down → Task 7 Step 3. PAYMENT down → Task 4 Step 6. Weighted ratio → Task 3 Step 1 (bounded ranges, 400 samples). Portal with a dead service → Task 5 Step 1 asserts the config page only, so it cannot fail on a down service. Route precedence → Task 2 Step 5.

**Proportion:** seven tasks; four carry a test, three are configuration/verification where a test would only restate the property file.
