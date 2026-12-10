# Validation des métiers Appointment

À faire le jour de la démo, dans cet ordre.  
Swagger est déjà branché sur la Gateway : `http://100.67.163.37:8090`.

| Élément | Adresse |
|---|---|
| Gateway | `http://100.67.163.37:8090` |
| Eureka | `http://100.114.157.76:8761` |
| Appointment direct | `http://localhost:8084` |
| Ta machine (vue par Eureka) | `100.106.50.122:8084` |
| RabbitMQ | `localhost:5672`, utilisateur `guest` / `guest` |
| Base | PostgreSQL `autohub_appointment` |

Toutes les URLs ci-dessous passent par la Gateway. Si la Gateway ne répond pas, remplace `http://100.67.163.37:8090` par `http://localhost:8084` : le métier est le même.

Les dates utilisées sont en **2027**, après aujourd'hui. Une date en 2026 déjà passée donne `TOO_LATE` et ne sert qu'à ce test précis.

---

## 0. Avant de commencer

1. PostgreSQL est démarré.
2. Le service Windows RabbitMQ est démarré.
3. Appointment est démarré (`port 8084`) après la dernière modification.
4. Ouvre Eureka : `http://100.114.157.76:8761`.  
   `APPOINTMENT` doit être **UP** avec l'adresse `100.106.50.122:8084`.
5. Ouvre Swagger via la Gateway et choisis la définition Appointments.  
   Le serveur affiché doit être `http://100.67.163.37:8090`.

Contrôle rapide :

`GET http://100.67.163.37:8090/api/appointments`

Réponse attendue : **200** et une liste (vide ou non).

---

## Métier synchrone 1 — Reprogrammer un rendez-vous

Règles à énoncer :

- seulement si le statut est `PENDING` ou `CONFIRMED`
- au plus tard 24 h avant le début
- maximum 2 reprogrammations
- après reprogrammation le statut revient à `PENDING`
- créneau déjà pris : **409** `SLOT_TAKEN` puis 3 alternatives
- historique + événement outbox `APPOINTMENT_RESCHEDULED`

### 1. Créer le rendez-vous A

`POST /api/appointments`

```json
{
  "customerId": "11111111-1111-1111-1111-111111111111",
  "vehicleId": 1,
  "garageId": 1,
  "mechanicId": 3,
  "serviceId": 7,
  "serviceName": "Vidange",
  "price": 80,
  "startAt": "2027-04-10T10:00:00+01:00",
  "endAt": "2027-04-10T11:00:00+01:00"
}
```

Attendu : **201**, `status = PENDING`, `rescheduleCount = 0`.  
Copie le champ `id`. Appelle-le `ID_A`.

### 2. Reprogrammation libre

`PATCH /api/appointments/ID_A/reschedule`

```json
{
  "startAt": "2027-04-11T09:00:00+01:00",
  "endAt": "2027-04-11T10:00:00+01:00",
  "mechanicId": 3,
  "changedBy": "11111111-1111-1111-1111-111111111111"
}
```

Attendu : **200**, nouvelles dates, `status = PENDING`, `rescheduleCount = 1`.

L'heure doit être sur deux chiffres : `09`, pas `9`.

### 3. Historique

`GET /api/appointments/ID_A/history`

Attendu : **200**, au moins deux lignes (`PENDING` à la création, puis `PENDING` après reprogrammation).

### 4. Créneau déjà pris

Crée le rendez-vous B sur le même mécanicien et le même créneau.

`POST /api/appointments`

```json
{
  "customerId": "22222222-2222-2222-2222-222222222222",
  "vehicleId": 2,
  "garageId": 1,
  "mechanicId": 3,
  "serviceId": 7,
  "serviceName": "Vidange",
  "price": 80,
  "startAt": "2027-04-12T10:00:00+01:00",
  "endAt": "2027-04-12T11:00:00+01:00"
}
```

Puis reprogramme A vers ce créneau.

`PATCH /api/appointments/ID_A/reschedule`

```json
{
  "startAt": "2027-04-12T10:00:00+01:00",
  "endAt": "2027-04-12T11:00:00+01:00",
  "mechanicId": 3,
  "changedBy": "11111111-1111-1111-1111-111111111111"
}
```

Attendu : **409**

```json
{
  "code": "SLOT_TAKEN",
  "message": "Créneau indisponible"
}
```

Le corps contient aussi `alternatives` (jusqu'à 3 créneaux).

### 5. Alternatives

`GET /api/appointments/ID_A/alternatives`

Attendu : **200** et au plus 3 créneaux (`startAt`, `endAt`, `mechanicId`, `garageId`).

Reprogramme A avec le premier créneau renvoyé (copie ses trois champs).  
Attendu : **200**, `rescheduleCount = 2`.

### 6. Limite de 2

Refais un `PATCH .../reschedule` vers une date libre, par exemple `2027-04-20T09:00:00+01:00` → `2027-04-20T10:00:00+01:00`, mécanicien 3.

Attendu : **400**, `code = RESCHEDULE_LIMIT`.

### 7. Moins de 24 h

`POST /api/appointments` avec un début demain matin (adapte la date au jour de la démo, elle doit être dans moins de 24 h) :

```json
{
  "customerId": "33333333-3333-3333-3333-333333333333",
  "vehicleId": 3,
  "garageId": 1,
  "mechanicId": 5,
  "serviceId": 7,
  "serviceName": "Vidange",
  "price": 80,
  "startAt": "2026-12-11T10:00:00+01:00",
  "endAt": "2026-12-11T11:00:00+01:00"
}
```

Le 11 décembre 2026 est déjà passé si la démo est après cette date. Remplace `startAt` par demain 10:00 et `endAt` par demain 11:00.

Puis `PATCH /api/appointments/{id}/reschedule` vers le surlendemain.

Attendu : **400**, `code = TOO_LATE`, message « Reprogrammation impossible à moins de 24 h du rendez-vous. »

---

## Métier synchrone 2 — Recommandations d'entretien

Règles à énoncer :

- Vehicle fournit le kilométrage et le dernier entretien
- Garage fournit le catalogue (vidange, freins, pneus)
- vidange : 10 000 km ou 12 mois
- freins : 30 000 km
- pneus : 40 000 km
- si Vehicle est coupé : circuit breaker, liste vide, véhicule non vérifié

### 8. Cas normal

`GET /api/appointments/recommendations?vehicleId=1`

Attendu : **200**

- `vehicleVerified = true`
- `mileageKm = 45200`
- au moins Vidange (`HIGH`) et Freins (`MEDIUM`)
- chaque ligne a `suggestedGarageId`, `suggestedServiceId`, `price`, `urgency`, `reason`

Aujourd'hui ce sont des données de démonstration dans Appointment (stubs), en attendant les vrais services Vehicle et Garage sur Eureka.

### 9. Vehicle coupé

`GET /api/appointments/recommendations?vehicleId=1&forceVehicleDown=true`

Attendu : **200**

```json
{
  "vehicleId": 1,
  "vehicleVerified": false,
  "message": "véhicule non vérifié",
  "recommendations": []
}
```

Tu peux aussi montrer `GET http://localhost:8084/actuator/health` : le circuit breaker `vehicle` est visible.

---

## Métier asynchrone — Publier le changement de rendez-vous

Règles à énoncer :

- le client HTTP reçoit la réponse tout de suite
- le même changement est écrit dans `outbox_events` (`sentAt` vide)
- toutes les 5 secondes Appointment publie vers le RabbitMQ **de ta machine**
- puis `sentAt` est rempli

RabbitMQ n'est pas derrière la Gateway. La Gateway sert seulement à appeler l'API. La publication se fait en local (`localhost:5672`).

Files créées au démarrage sur ta machine :

| Rôle | Nom |
|---|---|
| Envoi | exchange `autohub.appointments` |
| Réception (preuve) | queue `appointment.events` |
| Pour Garage | queue `garage.appointments` |
| Pour Vehicle | queue `vehicle.appointments` |

| Action | Événement | Routing key |
|---|---|---|
| POST | `APPOINTMENT_BOOKED` | `appointment.booked` |
| PATCH confirm | `APPOINTMENT_CONFIRMED` | `appointment.confirmed` |
| PATCH reschedule | `APPOINTMENT_RESCHEDULED` | `appointment.rescheduled` |
| PATCH cancel | `APPOINTMENT_CANCELLED` | `appointment.cancelled` |
| PATCH complete | `APPOINTMENT_COMPLETED` | `appointment.completed` |

### 10. Confirmer, puis lire l'outbox

Utilise le rendez-vous B créé à l'étape 4 (il est encore `PENDING`).  
S'il n'existe plus, refais un POST avec une date en avril 2027 et un `mechanicId` libre (par exemple 9).

`PATCH /api/appointments/ID_B/confirm`

Attendu : **200**, `status = CONFIRMED`.

Attends 5 secondes.

`GET /api/appointments/outbox`

Attendu : une ligne

- `type = APPOINTMENT_CONFIRMED`
- `aggregateId = ID_B`
- `sentAt` contient une date

Dans les logs Appointment : `Événement publié APPOINTMENT_CONFIRMED -> appointment.confirmed`.

Le POST de l'étape 1 a déjà produit `APPOINTMENT_BOOKED`. Le reschedule de l'étape 2 a produit `APPOINTMENT_RESCHEDULED`. Montre ces trois lignes dans le même GET.

### 11. Terminer le rendez-vous

`PATCH /api/appointments/ID_B/complete`

Attendu : **200**, `status = COMPLETED`.  
Cinq secondes plus tard, l'outbox contient `APPOINTMENT_COMPLETED` avec `sentAt` rempli.  
C'est l'événement destiné à Vehicle pour enregistrer l'entretien.

---

## Phrase de conclusion

Les deux métiers synchrones sont appelés via la Gateway, qui trouve Appointment dans Eureka.  
Le métier asynchrone est l'outbox : la réponse HTTP part tout de suite, et RabbitMQ sur cette machine reçoit l'événement quelques secondes après.  
Garage et Vehicle n'ont plus qu'à consommer `garage.appointments` et `vehicle.appointments` quand leurs services seront branchés. Tant qu'ils ne le sont pas, la queue `appointment.events` et la colonne `sentAt` prouvent l'envoi.
