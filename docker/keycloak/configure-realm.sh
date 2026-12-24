#!/usr/bin/env bash
# Script de configuration automatique du realm Keycloak "autohub" via Admin REST API
# (Alternative au fichier autohub-realm.json importe au demarrage)
set -euo pipefail

KEYCLOAK_URL="${KEYCLOAK_URL:-http://localhost:8080}"
ADMIN_USER="${KEYCLOAK_ADMIN:-admin}"
ADMIN_PASS="${KEYCLOAK_ADMIN_PASSWORD:-admin}"
REALM_NAME="autohub"
CLIENT_ID="autohub-order-client"
CLIENT_SECRET="autohub-order-secret"

echo "1. Obtention du token admin Keycloak sur ${KEYCLOAK_URL}..."
ADMIN_TOKEN=$(curl -sS -X POST "${KEYCLOAK_URL}/realms/master/protocol/openid-connect/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "username=${ADMIN_USER}" \
  -d "password=${ADMIN_PASS}" \
  -d "grant_type=password" \
  -d "client_id=admin-cli" | jq -r '.access_token')

if [[ -z "${ADMIN_TOKEN}" || "${ADMIN_TOKEN}" == "null" ]]; then
  echo "ERREUR: Impossible d'obtenir un token admin Keycloak." >&2
  exit 1
fi

echo "2. Creation du realm '${REALM_NAME}' (si inexistant)..."
HTTP_CODE=$(curl -s -o /dev/null -w "%{http_code}" \
  -H "Authorization: Bearer ${ADMIN_TOKEN}" \
  "${KEYCLOAK_URL}/admin/realms/${REALM_NAME}")

if [[ "${HTTP_CODE}" == "404" ]]; then
  curl -sS -X POST "${KEYCLOAK_URL}/admin/realms" \
    -H "Authorization: Bearer ${ADMIN_TOKEN}" \
    -H "Content-Type: application/json" \
    -d "{\"realm\":\"${REALM_NAME}\",\"enabled\":true,\"displayName\":\"AutoHub\",\"sslRequired\":\"none\"}"
  echo "   -> Realm '${REALM_NAME}' cree."
else
  echo "   -> Realm '${REALM_NAME}' deja existant (HTTP ${HTTP_CODE})."
fi

echo "3. Creation des roles realm (ADMIN, BUYER, SELLER)..."
for ROLE in ADMIN BUYER SELLER; do
  curl -s -o /dev/null -X POST "${KEYCLOAK_URL}/admin/realms/${REALM_NAME}/roles" \
    -H "Authorization: Bearer ${ADMIN_TOKEN}" \
    -H "Content-Type: application/json" \
    -d "{\"name\":\"${ROLE}\",\"description\":\"Role ${ROLE} AutoHub\"}" || true
done

echo "4. Creation du client '${CLIENT_ID}' (si inexistant)..."
EXISTING_CLIENT=$(curl -sS -H "Authorization: Bearer ${ADMIN_TOKEN}" \
  "${KEYCLOAK_URL}/admin/realms/${REALM_NAME}/clients?clientId=${CLIENT_ID}" | jq -r '.[0].id // empty')

if [[ -z "${EXISTING_CLIENT}" ]]; then
  curl -sS -X POST "${KEYCLOAK_URL}/admin/realms/${REALM_NAME}/clients" \
    -H "Authorization: Bearer ${ADMIN_TOKEN}" \
    -H "Content-Type: application/json" \
    -d "{
      \"clientId\": \"${CLIENT_ID}\",
      \"enabled\": true,
      \"protocol\": \"openid-connect\",
      \"publicClient\": false,
      \"secret\": \"${CLIENT_SECRET}\",
      \"directAccessGrantsEnabled\": true,
      \"standardFlowEnabled\": true,
      \"serviceAccountsEnabled\": true
    }"
  echo "   -> Client '${CLIENT_ID}' cree."
else
  echo "   -> Client '${CLIENT_ID}' deja existant (id=${EXISTING_CLIENT})."
fi

create_user() {
  local username="$1"
  local password="$2"
  local email="$3"
  local role="$4"

  local user_id
  user_id=$(curl -sS -H "Authorization: Bearer ${ADMIN_TOKEN}" \
    "${KEYCLOAK_URL}/admin/realms/${REALM_NAME}/users?username=${username}" | jq -r '.[0].id // empty')

  if [[ -z "${user_id}" ]]; then
    curl -sS -X POST "${KEYCLOAK_URL}/admin/realms/${REALM_NAME}/users" \
      -H "Authorization: Bearer ${ADMIN_TOKEN}" \
      -H "Content-Type: application/json" \
      -d "{
        \"username\": \"${username}\",
        \"email\": \"${email}\",
        \"emailVerified\": true,
        \"enabled\": true,
        \"credentials\": [{\"type\":\"password\",\"value\":\"${password}\",\"temporary\":false}]
      }"
    user_id=$(curl -sS -H "Authorization: Bearer ${ADMIN_TOKEN}" \
      "${KEYCLOAK_URL}/admin/realms/${REALM_NAME}/users?username=${username}" | jq -r '.[0].id')
  fi

  local role_json
  role_json=$(curl -sS -H "Authorization: Bearer ${ADMIN_TOKEN}" \
    "${KEYCLOAK_URL}/admin/realms/${REALM_NAME}/roles/${role}")

  curl -sS -X POST "${KEYCLOAK_URL}/admin/realms/${REALM_NAME}/users/${user_id}/role-mappings/realm" \
    -H "Authorization: Bearer ${ADMIN_TOKEN}" \
    -H "Content-Type: application/json" \
    -d "[${role_json}]"
  echo "   -> Utilisateur '${username}' pret avec le role '${role}'."
}

echo "5. Creation / verification des utilisateurs de test..."
create_user "admin" "admin123" "admin@autohub.tn" "ADMIN"
create_user "buyer" "buyer123" "buyer@autohub.tn" "BUYER"
create_user "seller" "seller123" "seller@autohub.tn" "SELLER"

echo "Configuration du realm '${REALM_NAME}' terminee avec succes !"
