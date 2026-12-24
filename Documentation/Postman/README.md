# AutoHub User and Vehicle Postman checks

Import `AutoHub-User-Vehicle.postman_collection.json` into Postman. The collection uses Gateway paths directly, including the confirmed `GET /api/vehicles` route.

## Collection variables

- `gateway`: defaults to `http://100.67.163.37:8090`.
- `userId`, `userUuid`, `modelId`, `ownerId`, and `buyerId`: defaults match the seed data in the User and Vehicle services.
- `rabbitApi`: RabbitMQ Management API base URL, default `http://localhost:15672/api`. Change it to the broker's reachable host if Postman runs on a different computer.
- `rabbitUser` and `rabbitPassword`: Management API credentials. The default `guest` account may be restricted to local connections.

## Suggested run order

1. Run User and Vehicle status, list, and catalog reads. Confirm the related Eureka services are UP before running cross-service workflows.
2. Create a test User first. The collection stores its ID and UUID in `userId`, `ownerId`, and `userUuid`. This gives the Vehicle workflow a real owner with contact details and keeps event checks pointed at the same test seller.
3. Create a test vehicle. It uses a unique VIN and plate and stores the returned ID in `vehicleId`. It requires an existing `modelId`.
4. Publish the created vehicle. While it is published, try compatible parts and book an inspection. Those requests depend on Listings, Garage, and Appointment being available.
5. Reserve a published test vehicle with a different `buyerId`. A successful reservation stores the returned `orderId`. Order and Payment must be reachable.
6. For RabbitMQ event checks, create and bind the temporary capture queue before triggering event-producing actions. Suspend then activate the test user to publish `user.suspended`; check the capture queue to inspect its routing key and payload. The same queue can capture Vehicle status and User reputation events.
7. With a reserved vehicle, publish `payment.completed` using the saved `vehicleId` and `orderId`. Then check Vehicle state and User reputation. Run `payment.failed` or `order.cancelled` instead in a separate reservation test; each releases the reservation, so do not expect a later completion for that same reservation to sell it.
8. Read the capture queue to inspect published messages, then delete the temporary queue when finished.

The RabbitMQ requests use the broker Management HTTP API directly; they do not go through Gateway. Enable the RabbitMQ management plugin and use a broker account allowed to publish messages and manage queues. Do not run delete or update requests against shared seed records; use test-created IDs.

The Postman collection JSON was parsed successfully. The local Maven wrapper could not start in this shell, and no Postman desktop session was available here, so the requests have not yet been executed against the running services.
