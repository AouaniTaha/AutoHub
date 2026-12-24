# Intégration OpenFeign de PAYMENT avec ORDER et LISTINGS

Ce contrat a été vérifié sur Swagger le 10 décembre 2026. PAYMENT utilise les services Eureka directement (`ORDER` et `LISTINGS`), pas l'URL HTTP de la passerelle Swagger.

## Routes Swagger utilisées par Feign

### ORDER

`GET /api/orders/{id}` — client `OrderClient.getOrder(id)`.

`PATCH /api/orders/{id}/status` — client `OrderClient.updateOrderStatus(id, request)`. Après l'enregistrement d'un paiement `SUCCESS`, PAYMENT appelle cette route avec `{"status":"PAID"}` et vérifie que la réponse ORDER confirme le statut `PAID`. Les paiements `FAILED` ou `PENDING` ne changent pas le statut de la commande.

Champs consommés du schéma `Order` : `id`, `buyerId`, `totalAmount`, `status`, `items`. Pour chaque `OrderItem`, PAYMENT lit `listingId`, `quantity` et `reservationId`.

### LISTINGS

Pour chaque article de la commande :

- `GET /api/reservations?orderId={orderId}&page={page}&size=100` — PAYMENT cherche une réservation `RESERVED` correspondant à chaque article, selon la commande, l'annonce et la quantité. Il n'utilise pas `OrderItem.reservationId` comme identifiant numérique LISTINGS.
- `GET /api/listings/{id}` — PAYMENT vérifie que l'annonce correspond, est visible et a une quantité `stockReserve` au moins égale à la quantité de l'article.

Les chemins affichés dans le Swagger sont derrière la Gateway; le client Feign utilise `name="listings"` et `path="/api"`. La variable `LISTINGS_BASE_URL` permet d'utiliser la Gateway quand l'adresse LISTINGS publiée dans Eureka n'est pas joignable; la valeur par défaut est `http://100.67.163.37:8090`.

## Ce que PAYMENT valide avant d'enregistrer un paiement

1. ORDER renvoie bien la commande demandée avec statut `PENDING`.
2. `buyerId` correspond à l'acheteur de la commande.
3. Le montant reçu est égal à `totalAmount` fourni par ORDER.
4. Chaque article possède un identifiant de réservation et une annonce.
5. Chaque réservation est `RESERVED`, liée à la même commande, à la bonne annonce et à la même quantité.
6. L'annonce est visible et son stock réservé couvre la quantité demandée.

Le schéma `Order` actuellement publié ne contient pas de devise. PAYMENT ne peut donc pas comparer la devise à une valeur ORDER; il utilise la devise reçue dans la requête. Si l'équipe veut une validation de devise, il faut ajouter un champ `currency` à ORDER.

## Remboursement

L'endpoint PAYMENT `POST /api/payments/{paymentId}/refund` exige un paiement `SUCCESS` et vérifie via le Feign `GET /api/orders/{id}` que la commande est `CANCELLED`. Il marque ensuite localement le paiement `REFUNDED`.

Le schéma d'ORDER expose également `POST /api/orders/{id}/cancel-full`, dont la réponse `CancelOrderResponse` contient `refundTriggered` et `refundPayment`. ORDER doit veiller à ne pas lancer deux remboursements pour la même annulation. Le remboursement est encore simulé dans PAYMENT : aucun prestataire bancaire n'est intégré.

## Ce qui est déjà exposé dans Swagger et ce qu'il reste à faire

Les routes de lecture utilisées par Feign existent déjà dans les deux Swagger. Les collègues n'ont pas besoin de créer les routes `payment-context` précédemment proposées : elles n'existent pas et ne sont plus utilisées par PAYMENT.

À vérifier côté ORDER : `OrderItem.reservationId` doit être renseigné par le checkout après réservation réussie; `totalAmount` doit être le total officiel; le statut doit être `PENDING` au moment où PAYMENT est appelé.

À vérifier côté LISTINGS : `GET /api/reservations?orderId=...` renvoie une page dont `content` contient `orderId`, `annonceId`, `quantite` et `statut`; `GET /api/listings/{id}` renvoie `visible` et `stockReserve`.

ORDER orchestre le stock avec les opérations affichées dans son Swagger LISTINGS : `POST /api/listings/{id}/reserve`, `PATCH /api/reservations/{id}/release` et `PATCH /api/reservations/{id}/confirm`. PAYMENT ne réserve ni ne libère directement le stock.

## RabbitMQ

PAYMENT publie `PaymentSucceeded`, `PaymentFailed` ou `PaymentPending` sur `autohub.payment.events` et consomme `OrderCancelled` depuis `autohub.order.events`. ORDER consomme les résultats PAYMENT et publie ses événements Saga. RabbitMQ reste à démarrer et à configurer dans l'environnement partagé.

Variables : `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD`, `RABBITMQ_LISTENER_ENABLED=true` et `RABBITMQ_ADMIN_ENABLED=true`. Il faut aussi rendre Eureka, PostgreSQL, ORDER et LISTINGS accessibles aux instances PAYMENT.
