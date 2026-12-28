---
name: garage-doctor
description: Diagnose the AutoHub Garage service
---
Work in ~/projects/AutoHub. Only read, never change or restart anything.
1. Run `docker compose -f Backend/docker-compose.yml ps` and report any service that is not running or healthy.
2. Check http://localhost:8085/actuator/health and http://localhost:8085/actuator/circuitbreakers.
3. Call http://localhost:8090/api/garages via the gateway.
4. If something fails, read the last 50 log lines of that service with `docker compose -f Backend/docker-compose.yml logs --tail=50 <service>`.
5. Report: what is broken, the proof (command + output), the likely cause, a suggested fix.
