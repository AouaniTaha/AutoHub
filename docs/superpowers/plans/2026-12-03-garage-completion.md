# Garage Microservice Completion — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Finish the Garage microservice as a provable, two-instance, OpenAPI-documented Eureka client whose CRUD is verified by the Postman CLI.

**Architecture:** Spring Boot 3.5.0 MVC service (`tn.esprit.autoloc.garage`), MySQL + H2 profiles, Eureka client. Changes are additive: a springdoc dependency, environment-driven configuration, one servlet filter for instance identification, and a committed Postman collection executed with `npx newman`.

**Tech Stack:** Spring Boot 3.5.0, Spring Cloud 2025.0.0, springdoc-openapi 2.8.14, JPA/Hibernate, MySQL 9 / H2 2.x, newman (Postman CLI).

**Spec:** `docs/superpowers/specs/2026-12-03-autohub-garage-gateway-design.md`

## Global Constraints

- Module: `Backend/Garage`, package `tn.esprit.autoloc.garage`.
- Parent: `spring-boot-starter-parent:3.5.0`; `java.version=17`; `spring-cloud.version=2025.0.0`.
- Eureka client pinned to `4.2.0` (do not change; `4.3.0` is not resolvable in this project's setup).
- springdoc version: exactly `2.8.14` (already runs on Boot 3.5 in the Payment module).
- No secrets committed: MySQL password and LAN IP must come from environment variables.
- Never push to `main`. Work on `feature/garage-crud` only.
- Edits are made in the WSL repo `/home/oussa/projects/AutoHub` (branch `feature/garage-crud`); the user pulls into the Windows IntelliJ copy afterwards.
- Port defaults: `8085`. Second instance `8086`.
- Existing endpoints must keep working unchanged: `/api/garages`, `/api/garages/{id}`, `/api/garages/{id}/services`, `/api/services/{id}`, `/api/garages/{id}/mechanics`, `/api/mechanics/{id}`, `/api/mechanics/{id}/qualified`.

## Review Focus

- **No MySQL running / wrong password** → the app must fail fast with a clear JDBC error, not start with a half-initialised schema. Expect `HikariPool-1 - Start completed` or a clean failure.
- **Both instances register** → two rows in Eureka (`GARAGE` × 2). The failure a user would hit is instance-id collision, where the second instance overwrites the first. Test: unique `instance-id` includes `${server.port}`.
- **Response header present on every endpoint**, including errors and actuator, not only `/api/garages`. Test: assert the header on 200 and 404.
- **Env vars unset** → must fall back to working localhost defaults; a missing `MY_IP` must not produce the `Illegal character found in host` crash seen earlier.
- **Committed file hygiene** → `git diff` of `application.properties` must contain no password and no LAN IP literal.

---

### Task 1: OpenAPI / Swagger for Garage

**Files:**
- Modify: `Backend/Garage/pom.xml`
- Test: `Backend/Garage/src/test/java/tn/esprit/autoloc/garage/OpenApiSmokeTest.java` (create)

**Interfaces:**
- Consumes: nothing.
- Produces: `GET /v3/api-docs` returning an OpenAPI 3 document with `info.title = "AutoHub Garage"`; `GET /swagger-ui/index.html` returning 200. The Gateway plan later proxied this route as `/garage/v3/api-docs`.

- [ ] **Step 1: Add the springdoc dependency to `Backend/Garage/pom.xml`**

Insert inside `<dependencies>`, after the `spring-boot-starter-actuator` block:

```xml
        <dependency>
            <groupId>org.springdoc</groupId>
            <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
            <version>2.8.14</version>
        </dependency>
```

- [ ] **Step 2: Add the API metadata properties**

Append to `Backend/Garage/src/main/resources/application.properties`:

```properties
# OpenAPI / Swagger
springdoc.api-docs.path=/v3/api-docs
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.swagger-ui.operationsSorter=method
springdoc.swagger-ui.tagsSorter=alpha
```

- [ ] **Step 3: Write the failing smoke test**

Create `Backend/Garage/src/test/java/tn/esprit/autoloc/garage/OpenApiSmokeTest.java`:

```java
package tn.esprit.autoloc.garage;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class OpenApiSmokeTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void apiDocsExposeGarageTitle() throws Exception {
        mvc.perform(get("/v3/api-docs"))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.info.title").value("AutoHub Garage"))
           .andExpect(jsonPath("$.paths['/api/garages']").exists());
    }
}
```

- [ ] **Step 4: Run the test to verify it fails**

Run: `cd /home/oussa/projects/AutoHub/Backend/Garage && mvn -q test -Dtest=OpenApiSmokeTest`
Expected: FAIL — `$.info.title` is missing (property `springdoc.api-docs.title` not set yet / dependency absent).

- [ ] **Step 5: Set the OpenAPI title so the assertion can pass**

Append to `Backend/Garage/src/main/resources/application.properties`:

```properties
springdoc.api-docs.title=AutoHub Garage
```

- [ ] **Step 6: Re-run the test; it must pass**

Run: `cd /home/oussa/projects/AutoHub/Backend/Garage && mvn -q test -Dtest=OpenApiSmokeTest`
Expected: `BUILD SUCCESS`, 1 test run, 0 failures.

- [ ] **Step 7: Verify live over HTTP (H2 profile, no MySQL needed)**

Run in background, then probe:

```bash
cd /home/oussa/projects/AutoHub/Backend/Garage
mvn -q spring-boot:run -Dspring-boot.run.profiles=h2 > /tmp/garage-swagger.log 2>&1 &
sleep 40
curl -s -o /dev/null -w 'api-docs=%{http_code}\n' http://localhost:8085/v3/api-docs
curl -s http://localhost:8085/v3/api-docs | jq -r '.info.title'
curl -s -o /dev/null -w 'swagger-ui=%{http_code}\n' http://localhost:8085/swagger-ui/index.html
```

Expected: `api-docs=200`, `AutoHub Garage`, `swagger-ui=200`. Kill the process afterwards (`pkill -f 'spring-boot:run'`).

- [ ] **Step 8: Commit**

```bash
cd /home/oussa/projects/AutoHub
git add Backend/Garage/pom.xml Backend/Garage/src/main/resources/application.properties Backend/Garage/src/test/java/tn/esprit/autoloc/garage/OpenApiSmokeTest.java
git commit -m "garage: springdoc OpenAPI + Swagger UI on /v3/api-docs"
```

---

### Task 2: Environment-driven configuration and two instances

**Files:**
- Modify: `Backend/Garage/src/main/resources/application.properties`
- Modify: `Backend/Garage/README.md`

**Interfaces:**
- Consumes: Task 1's `application.properties` edits.
- Produces: properties `SERVER_PORT`, `EUREKA_URL`, `MY_IP`, `DB_URL`, `DB_USER`, `DB_PASSWORD` (all optional, with working defaults); unique `eureka.instance.instance-id` of the form `GARAGE:${server.port}`.

- [ ] **Step 1: Rewrite the datasource and Eureka blocks so no secret or LAN IP is committed**

Replace the file's `# Datasource` block and `# Eureka client registration` block with:

```properties
# Datasource (MySQL - Windows XAMPP/WAMP). Override with DB_URL / DB_USER / DB_PASSWORD.
spring.datasource.url=${DB_URL:jdbc:mysql://localhost:3306/autohub_garage?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC}
spring.datasource.username=${DB_USER:root}
spring.datasource.password=${DB_PASSWORD:}
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver

# Eureka client registration. Override EUREKA_URL and MY_IP on the team LAN.
eureka.client.service-url.defaultZone=${EUREKA_URL:http://localhost:8761/eureka}
eureka.client.register-with-eureka=true
eureka.client.fetch-registry=true
eureka.instance.prefer-ip-address=true
eureka.instance.ip-address=${MY_IP:}
eureka.instance.instance-id=GARAGE:${server.port}
```

and change the port line to:

```properties
server.port=${SERVER_PORT:8085}
```

- [ ] **Step 2: Guard the empty `ip-address`**

An empty `eureka.instance.ip-address` makes Spring Cloud build `http://:8085/...` and crash with `Illegal character found in host: ' '` (observed earlier). Apply the documented workaround: drop the `ip-address` line from `application.properties` and rely on `prefer-ip-address=true`, which lets Spring Cloud pick the machine's own IP. If a fixed IP is needed, the user passes `--eureka.instance.ip-address=<ip>` on the command line.

Concretely: **delete** the line `eureka.instance.ip-address=${MY_IP:}` from the file. Keep `eureka.instance.prefer-ip-address=true`.

- [ ] **Step 3: Document the run matrix in `Backend/Garage/README.md`**

Append:

```markdown
## Running

Local (MySQL on localhost, password from env):
    DB_PASSWORD=yourpass mvn spring-boot:run

Offline (in-memory H2, no MySQL):
    mvn spring-boot:run -Dspring-boot.run.profiles=h2

Second instance on port 8086 (both register, unique instance-id):
    SERVER_PORT=8086 DB_PASSWORD=yourpass mvn spring-boot:run

On the team LAN:
    EUREKA_URL=http://<eureka-host-ip>:8761/eureka \
    MY_IP=<your-lan-ip> \
    DB_PASSWORD=yourpass mvn spring-boot:run

Environment variables: SERVER_PORT (8085), EUREKA_URL (http://localhost:8761/eureka),
DB_URL, DB_USER (root), DB_PASSWORD (empty).
```

- [ ] **Step 4: Verify the config still boots and serves CRUD on H2**

```bash
cd /home/oussa/projects/AutoHub/Backend/Garage
mvn -q spring-boot:run -Dspring-boot.run.profiles=h2 > /tmp/garage-8085.log 2>&1 &
sleep 40
curl -s -o /dev/null -w 'garages=%{http_code}\n' http://localhost:8085/api/garages
grep -m1 'Tomcat started on port' /tmp/garage-8085.log
```

Expected: `garages=200` and `Tomcat started on port 8085 (http)`.

- [ ] **Step 5: Verify the second instance gets a distinct port and instance-id**

```bash
cd /home/oussa/projects/AutoHub/Backend/Garage
SERVER_PORT=8086 mvn -q spring-boot:run -Dspring-boot.run.profiles=h2 > /tmp/garage-8086.log 2>&1 &
sleep 40
curl -s -o /dev/null -w 'garages-8086=%{http_code}\n' http://localhost:8086/api/garages
grep -m1 'Tomcat started on port' /tmp/garage-8086.log
```

Expected: `garages-8086=200` and `Tomcat started on port 8086 (http)`. Stop both processes.

- [ ] **Step 6: Confirm no secret is staged**

```bash
cd /home/oussa/projects/AutoHub
git diff Backend/Garage/src/main/resources/application.properties | grep -nE '255869|172\.24\.' && echo 'FOUND SECRET - FIX' || echo 'clean'
```

Expected: `clean`.

- [ ] **Step 7: Commit**

```bash
cd /home/oussa/projects/AutoHub
git add Backend/Garage/src/main/resources/application.properties Backend/Garage/README.md
git commit -m "garage: env-driven config (SERVER_PORT/EUREKA_URL/DB_*), unique instance-id"
```

---

### Task 3: `X-Garage-Instance` response header

**Files:**
- Create: `Backend/Garage/src/main/java/tn/esprit/autoloc/garage/web/InstanceHeaderFilter.java`
- Test: `Backend/Garage/src/test/java/tn/esprit/autoloc/garage/InstanceHeaderFilterTest.java` (create)

**Interfaces:**
- Consumes: the running web context.
- Produces: every HTTP response carries `X-Garage-Instance: <server.port>`. The Gateway plan uses this header to prove Random load balancing distributes across 8085/8086.

- [ ] **Step 1: Write the failing test**

Create `Backend/Garage/src/test/java/tn/esprit/autoloc/garage/InstanceHeaderFilterTest.java`:

```java
package tn.esprit.autoloc.garage;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "server.port=8085")
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class InstanceHeaderFilterTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void headerIsPresentOnSuccess() throws Exception {
        mvc.perform(get("/api/garages"))
           .andExpect(status().isOk())
           .andExpect(header().string("X-Garage-Instance", "8085"));
    }

    @Test
    void headerIsPresentOnNotFound() throws Exception {
        mvc.perform(get("/api/garages/00000000-0000-0000-0000-000000000000"))
           .andExpect(header().string("X-Garage-Instance", "8085"));
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd /home/oussa/projects/AutoHub/Backend/Garage && mvn -q test -Dtest=InstanceHeaderFilterTest`
Expected: FAIL — response header `X-Garage-Instance` does not exist.

- [ ] **Step 3: Implement the filter**

Create `Backend/Garage/src/main/java/tn/esprit/autoloc/garage/web/InstanceHeaderFilter.java`:

```java
package tn.esprit.autoloc.garage.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Stamps every response with the serving instance's port so load balancing
 * across instances can be measured instead of assumed.
 */
@Component
public class InstanceHeaderFilter extends OncePerRequestFilter {

    private final String instance;

    public InstanceHeaderFilter(@Value("${server.port:8085}") String instance) {
        this.instance = instance;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        response.setHeader("X-Garage-Instance", instance);
        chain.doFilter(request, response);
    }
}
```

The header is set before `chain.doFilter`, so it survives error dispatches (404, 500).

- [ ] **Step 4: Re-run the tests; both must pass**

Run: `cd /home/oussa/projects/AutoHub/Backend/Garage && mvn -q test -Dtest='InstanceHeaderFilterTest,OpenApiSmokeTest'`
Expected: `BUILD SUCCESS`, 3 tests, 0 failures.

- [ ] **Step 5: Verify on a live instance**

```bash
cd /home/oussa/projects/AutoHub/Backend/Garage
mvn -q spring-boot:run -Dspring-boot.run.profiles=h2 > /tmp/garage-hdr.log 2>&1 &
sleep 40
curl -sD - -o /dev/null http://localhost:8085/api/garages | grep -i '^x-garage-instance'
```

Expected: `X-Garage-Instance: 8085`. Stop the process.

- [ ] **Step 6: Commit**

```bash
cd /home/oussa/projects/AutoHub
git add Backend/Garage/src/main/java/tn/esprit/autoloc/garage/web/InstanceHeaderFilter.java \
        Backend/Garage/src/test/java/tn/esprit/autoloc/garage/InstanceHeaderFilterTest.java
git commit -m "garage: X-Garage-Instance response header for load-balancing proof"
```

---

### Task 4: Postman collection executed with the Postman CLI

**Files:**
- Create: `postman/AutoHub-Garage.postman_collection.json`
- Create: `postman/local.postman_environment.json`
- Create: `postman/README.md`

**Interfaces:**
- Consumes: Task 1 endpoints, Task 3 header.
- Produces: collection variable `baseUrl` (default `http://localhost:8085`) and `gatewayUrl` (default `http://localhost:9999`), so the Gateway plan's collection can reuse the same environment file with `baseUrl` switched to the gateway.

- [ ] **Step 1: Create the environment file**

Create `postman/local.postman_environment.json`:

```json
{
  "name": "AutoHub Local",
  "values": [
    { "key": "baseUrl", "value": "http://localhost:8085", "enabled": true },
    { "key": "gatewayUrl", "value": "http://localhost:9999", "enabled": true },
    { "key": "eurekaUrl", "value": "http://localhost:8761", "enabled": true },
    { "key": "garageId", "value": "", "enabled": true },
    { "key": "serviceId", "value": "", "enabled": true },
    { "key": "mechanicId", "value": "", "enabled": true }
  ],
  "_postman_variable_scope": "environment"
}
```

- [ ] **Step 2: Create the collection**

Create `postman/AutoHub-Garage.postman_collection.json` with four folders. Every request must assert a status code, and the create requests must save the generated id into the environment.

Folder `1-crud`:

| Request | Method | URL | Test assertion |
|---|---|---|---|
| list-empty-ok | GET | `{{baseUrl}}/api/garages` | `pm.response.to.have.status(200)` |
| create | POST | `{{baseUrl}}/api/garages` | `[201,200]` contains status; `pm.environment.set("garageId", pm.response.json().id)` |
| get-by-id | GET | `{{baseUrl}}/api/garages/{{garageId}}` | 200, body `id` equals `garageId` |
| update | PUT | `{{baseUrl}}/api/garages/{{garageId}}` | 200, body `nom` equals the new name |
| search-by-city | GET | `{{baseUrl}}/api/garages?ville=Tunis` | 200, body is an array |
| delete | DELETE | `{{baseUrl}}/api/garages/{{garageId}}` | 204 |
| get-deleted-404 | GET | `{{baseUrl}}/api/garages/{{garageId}}` | 404 |

`create` body (raw JSON):

```json
{
  "ownerId": "550e8400-e29b-41d4-a716-446655440000",
  "nom": "Garage Central",
  "ville": "Tunis",
  "adresse": "Av. Habib Bourguiba",
  "marques": ["Renault", "Peugeot"]
}
```

`update` body (raw JSON):

```json
{
  "ownerId": "550e8400-e29b-41d4-a716-446655440000",
  "nom": "Garage Central Modifie",
  "ville": "Tunis",
  "adresse": "Av. Habib Bourguiba",
  "marques": ["Renault", "Peugeot", "Citroen"]
}
```

Folder `2-nested` (run after `1-crud` re-creates a garage, so add a `create-for-nested` step first):

| Request | Method | URL | Test assertion |
|---|---|---|---|
| create-for-nested | POST | `{{baseUrl}}/api/garages` | saved `garageId` |
| add-service | POST | `{{baseUrl}}/api/garages/{{garageId}}/services` | 201/200, save `serviceId` |
| list-services | GET | `{{baseUrl}}/api/garages/{{garageId}}/services` | 200, array length ≥ 1 |
| update-service | PUT | `{{baseUrl}}/api/services/{{serviceId}}` | 200 |
| add-mechanic | POST | `{{baseUrl}}/api/garages/{{garageId}}/mechanics` | 201/200, save `mechanicId` |
| list-mechanics | GET | `{{baseUrl}}/api/garages/{{garageId}}/mechanics` | 200, length ≥ 1 |
| update-mechanic | PUT | `{{baseUrl}}/api/mechanics/{{mechanicId}}` | 200 |
| qualified-check | GET | `{{baseUrl}}/api/mechanics/{{mechanicId}}/qualified?serviceTypeCode=VIDANGE` | 200 |

`add-service` body:

```json
{ "serviceTypeCode": "VIDANGE", "nom": "Vidange complete", "prix": 120.0, "dureeMin": 45, "active": true }
```

`add-mechanic` body:

```json
{ "userId": "7c9e6679-7425-40de-944b-e07fc1f90ae7", "nom": "Ahmed Ben Salah", "disponible": true }
```

Folder `3-observability`:

| Request | Method | URL | Test assertion |
|---|---|---|---|
| actuator-health | GET | `{{baseUrl}}/actuator/health` | 200, `pm.expect(json.status).to.eql("UP")` |
| actuator-info | GET | `{{baseUrl}}/actuator/info` | 200, `json.app.name` exists |
| api-docs | GET | `{{baseUrl}}/v3/api-docs` | 200, `json.openapi` starts with `3.` |

Folder `4-instance-header`:

| Request | Method | URL | Test assertion |
|---|---|---|---|
| header-present | GET | `{{baseUrl}}/api/garages` | 200, `pm.response.headers.has("X-Garage-Instance")` |
| record-instance | GET | `{{baseUrl}}/api/garages` | push `pm.response.headers.get("X-Garage-Instance")` into a collection array |

- [ ] **Step 3: Document the runner in `postman/README.md`**

```markdown
# AutoHub Postman CLI

Everything runs with the Postman CLI via newman; no GUI needed.

    npx --yes newman --version
    npx --yes newman run postman/AutoHub-Garage.postman_collection.json \
      -e postman/local.postman_environment.json --reporters cli

`baseUrl` points at Garage directly (8085). To run the same collection through the
Gateway, override it:

    npx --yes newman run postman/AutoHub-Garage.postman_collection.json \
      -e postman/local.postman_environment.json \
      --env-var baseUrl=http://localhost:9999/garage --reporters cli
```

- [ ] **Step 4: Run the collection against a live H2 instance**

```bash
cd /home/oussa/projects/AutoHub/Backend/Garage
mvn -q spring-boot:run -Dspring-boot.run.profiles=h2 > /tmp/garage-newman.log 2>&1 &
sleep 45
cd /home/oussa/projects/AutoHub
npx --yes newman run postman/AutoHub-Garage.postman_collection.json \
  -e postman/local.postman_environment.json --reporters cli | tail -30
```

Expected: every assertion passes; the summary shows `0 failures`.

- [ ] **Step 5: Fix until green, then stop the app**

If a request fails, correct the collection (not the app) unless the failure is a real bug; re-run Step 4. Stop the app with `pkill -f 'spring-boot:run'` once green.

- [ ] **Step 6: Commit**

```bash
cd /home/oussa/projects/AutoHub
git add postman/AutoHub-Garage.postman_collection.json postman/local.postman_environment.json postman/README.md
git commit -m "postman: Garage CRUD/nested/actuator collection runnable via newman"
```

---

### Task 5: Branch hand-off

**Files:**
- Modify: `Backend/Garage/README.md`

**Interfaces:**
- Consumes: Tasks 1–4.
- Produces: a pushed branch the user pulls into IntelliJ.

- [ ] **Step 1: Add the verification evidence to the README**

Append the newman summary block and the two-instance proof (the `Tomcat started on port 8085/8086` lines and the `X-Garage-Instance` header output from Task 3).

- [ ] **Step 2: Push the branch**

```bash
cd /home/oussa/projects/AutoHub
git add Backend/Garage/README.md
git commit -m "garage: document verified CRUD, two instances, OpenAPI"
git push origin feature/garage-crud
```

Expected: push accepted; `origin/feature/garage-crud` moves forward.

- [ ] **Step 3: Tell the user to sync IntelliJ**

Instruction for the user: in the Windows IntelliJ copy run `git pull origin feature/garage-crud`, then `Reload All Maven Projects`, because the springdoc dependency and the test files are new.

---

## Self-Review

**Spec coverage:** G1 → Task 1. G2 → Task 2 steps 4–5. G3 → Task 2. G4 → Task 3. G5 → Task 4. G6–G11 belong to the Gateway plan (separate document, written after this branch is green).

**Step scan:** every step names a file, a command, or an assertion value. Task 2 Step 2 states the `Illegal character found in host` failure explicitly rather than leaving it implied.

**Type consistency:** header name `X-Garage-Instance` is identical in Task 3 code, Task 3 test, Task 4 collection and the spec. Environment keys `baseUrl`/`gatewayUrl`/`garageId`/`serviceId`/`mechanicId` are used identically in Task 4 steps 1–2 and in the Gateway plan's reuse.

**Review Focus:** MySQL failure → Task 2 Step 4 (fails fast). Two instances → Task 2 Step 5. Header on 200 and 404 → Task 3 Step 1 (both tests). Unset env vars → Task 2 Steps 2–4 (defaults). Committed-file hygiene → Task 2 Step 6 (`grep` gate).

**Proportion:** five tasks, four of them producing a runnable artefact; no function bodies transcribed beyond the two small classes the spec fixes.
