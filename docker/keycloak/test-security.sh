#!/usr/bin/env bash
# Script de test end-to-end de la securite Keycloak sur le microservice Order
# Teste : 401 sans token, obtention JWT (claim iss + roles), 403/200/201/204 selon le role (BUYER, SELLER, ADMIN)
set -euo pipefail

KEYCLOAK_URL="${KEYCLOAK_URL:-http://localhost:8080}"
ORDER_URL="${ORDER_URL:-http://localhost:8086}"
REALM="autohub"
CLIENT_ID="autohub-order-client"
CLIENT_SECRET="autohub-order-secret"
TOKEN_ENDPOINT="${KEYCLOAK_URL}/realms/${REALM}/protocol/openid-connect/token"

get_token() {
  local username="$1"
  local password="$2"
  curl -sS -X POST "${TOKEN_ENDPOINT}" \
    -H "Content-Type: application/x-www-form-urlencoded" \
    -d "grant_type=password" \
    -d "client_id=${CLIENT_ID}" \
    -d "client_secret=${CLIENT_SECRET}" \
    -d "username=${username}" \
    -d "password=${password}" | jq -r '.access_token'
}

decode_jwt_payload() {
  local token="$1"
  local payload
  payload=$(echo "${token}" | cut -d'.' -f2)
  local mod=$(( ${#payload} % 4 ))
  if [[ $mod -eq 2 ]]; then payload="${payload}=="; elif [[ $mod -eq 3 ]]; then payload="${payload}="; fi
  echo "${payload}" | tr '_-' '/+' | base64 -d 2>/dev/null | jq '{iss, preferred_username, realm_roles: .realm_access.roles}'
}

assert_status() {
  local label="$1"
  local expected="$2"
  local actual="$3"
  if [[ "${actual}" == "${expected}" ]]; then
    echo "  [PASS] ${label} -> HTTP ${actual} (attendu: ${expected})"
  else
    echo "  [FAIL] ${label} -> HTTP ${actual} (attendu: ${expected})" >&2
    exit 1
  fi
}

echo "================================================================="
echo "1. Verification du endpoint OIDC Keycloak & claim 'iss'"
echo "================================================================="
ISSUER=$(curl -sS "${KEYCLOAK_URL}/realms/${REALM}/.well-known/openid-configuration" | jq -r '.issuer')
echo "  Issuer publie par Keycloak : ${ISSUER}"
echo ""

echo "================================================================="
echo "2. Test SANS jeton JWT (doit retourner 401 Unauthorized)"
echo "================================================================="
CODE=$(curl -s -o /dev/null -w "%{http_code}" "${ORDER_URL}/api/orders")
assert_status "GET /api/orders sans token" "401" "${CODE}"

CODE=$(curl -s -o /dev/null -w "%{http_code}" "${ORDER_URL}/actuator/health")
assert_status "GET /actuator/health (public)" "200" "${CODE}"
echo ""

echo "================================================================="
echo "3. Obtention des jetons JWT (buyer, seller, admin)"
echo "================================================================="
BUYER_TOKEN=$(get_token "buyer" "buyer123")
SELLER_TOKEN=$(get_token "seller" "seller123")
ADMIN_TOKEN=$(get_token "admin" "admin123")

echo "  Payload JWT 'buyer' :"
decode_jwt_payload "${BUYER_TOKEN}"
echo "  Payload JWT 'seller' :"
decode_jwt_payload "${SELLER_TOKEN}"
echo "  Payload JWT 'admin' :"
decode_jwt_payload "${ADMIN_TOKEN}"
echo ""

echo "================================================================="
echo "4. Tests des droits pour BUYER (ROLE_BUYER)"
echo "================================================================="
CREATE_RESP=$(curl -sS -w "\n%{http_code}" -X POST "${ORDER_URL}/api/orders" \
  -H "Authorization: Bearer ${BUYER_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{
    "buyerId": "11111111-1111-1111-1111-111111111111",
    "items": [
      {
        "listingId": 101,
        "titleSnapshot": "Batterie 12V Varta",
        "sellerId": "22222222-2222-2222-2222-222222222222",
        "unitPrice": 250.00,
        "quantity": 1,
        "reservationId": "RES-SEC-TEST"
      }
    ]
  }')
CREATE_CODE=$(echo "${CREATE_RESP}" | tail -n1)
CREATE_BODY=$(echo "${CREATE_RESP}" | sed '$d')
assert_status "BUYER POST /api/orders (creer commande)" "201" "${CREATE_CODE}"
ORDER_ID=$(echo "${CREATE_BODY}" | jq -r '.id')
echo "  -> Commande creee avec id=${ORDER_ID}"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -H "Authorization: Bearer ${BUYER_TOKEN}" "${ORDER_URL}/api/orders/${ORDER_ID}")
assert_status "BUYER GET /api/orders/${ORDER_ID}" "200" "${CODE}"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -H "Authorization: Bearer ${BUYER_TOKEN}" "${ORDER_URL}/api/orders")
assert_status "BUYER GET /api/orders (reserve ADMIN/SELLER)" "403" "${CODE}"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -H "Authorization: Bearer ${BUYER_TOKEN}" "${ORDER_URL}/api/orders/async-audit")
assert_status "BUYER GET /api/orders/async-audit (reserve ADMIN)" "403" "${CODE}"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -X DELETE -H "Authorization: Bearer ${BUYER_TOKEN}" "${ORDER_URL}/api/orders/${ORDER_ID}")
assert_status "BUYER DELETE /api/orders/${ORDER_ID} (reserve ADMIN)" "403" "${CODE}"
echo ""

echo "================================================================="
echo "5. Tests des droits pour SELLER (ROLE_SELLER)"
echo "================================================================="
CODE=$(curl -s -o /dev/null -w "%{http_code}" -H "Authorization: Bearer ${SELLER_TOKEN}" "${ORDER_URL}/api/orders")
assert_status "SELLER GET /api/orders" "200" "${CODE}"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -X PATCH \
  -H "Authorization: Bearer ${SELLER_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{"status":"CONFIRMED"}' \
  "${ORDER_URL}/api/orders/${ORDER_ID}/status")
assert_status "SELLER PATCH /api/orders/${ORDER_ID}/status" "200" "${CODE}"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -X DELETE -H "Authorization: Bearer ${SELLER_TOKEN}" "${ORDER_URL}/api/orders/${ORDER_ID}")
assert_status "SELLER DELETE /api/orders/${ORDER_ID} (reserve ADMIN)" "403" "${CODE}"
echo ""

echo "================================================================="
echo "6. Tests des droits pour ADMIN (ROLE_ADMIN)"
echo "================================================================="
CODE=$(curl -s -o /dev/null -w "%{http_code}" -H "Authorization: Bearer ${ADMIN_TOKEN}" "${ORDER_URL}/api/orders")
assert_status "ADMIN GET /api/orders" "200" "${CODE}"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -H "Authorization: Bearer ${ADMIN_TOKEN}" "${ORDER_URL}/api/orders/async-audit")
assert_status "ADMIN GET /api/orders/async-audit" "200" "${CODE}"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -X DELETE -H "Authorization: Bearer ${ADMIN_TOKEN}" "${ORDER_URL}/api/orders/${ORDER_ID}")
assert_status "ADMIN DELETE /api/orders/${ORDER_ID}" "204" "${CODE}"
echo ""
echo "TOUS LES TESTS DE SECURITE KEYCLOAK SUR ORDER ONT REUSSI !"
