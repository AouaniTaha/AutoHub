# AutoHub Postman CLI

Everything runs with the Postman CLI via newman; no GUI needed.

    npx --yes newman --version
    npx --yes newman run postman/AutoHub-Garage.postman_collection.json \
      -e postman/local.postman_environment.json --reporters cli

`baseUrl` points at Garage directly (8085). To run the same collection through the
Gateway, override it so every path is prefixed:

    npx --yes newman run postman/AutoHub-Garage.postman_collection.json \
      -e postman/local.postman_environment.json \
      --env-var baseUrl=http://localhost:9999/garage --reporters cli

Folders:

- `1-crud` — create, read, update, search, delete, 404 after delete
- `2-nested` — services and mechanics under a garage, qualification check
- `3-observability` — actuator health/info, OpenAPI document
- `4-instance-header` — proves `X-Garage-Instance` and records every port seen into
  `instancesSeen`; run it several times against a gateway to see more than one instance

## Gateway collection

Runs against the gateway on 9999 (routes, Random LB header, unified portal, PAYMENT fallback):

    npx --yes newman run postman/AutoHub-Gateway.postman_collection.json \
      -e postman/local.postman_environment.json --reporters cli

## One collection for the whole stack

`AutoHub-Full-Stack.postman_collection.json` merges both of the above: folders 1-4 hit
Garage directly on 8085, folders 5-9 go through the Gateway on 9999. Import it once.

    npx --yes newman run postman/AutoHub-Full-Stack.postman_collection.json \
      -e postman/local.postman_environment.json --reporters cli
    # 30 requests, 53 assertions, 0 failures with the full stack up
