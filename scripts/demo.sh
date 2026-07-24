#!/usr/bin/env bash
# End-to-end happy path against a running Easy Orders API.
# Usage:
#   ./scripts/demo.sh
#   BASE_URL=http://localhost:8080 ./scripts/demo.sh
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"
API="${BASE_URL}/api/v1"

echo "==> Waiting for API at ${BASE_URL} ..."
for i in $(seq 1 60); do
  if curl -sf "${BASE_URL}/actuator/health" >/dev/null 2>&1; then
    break
  fi
  if [[ "$i" -eq 60 ]]; then
    echo "API did not become healthy in time. Is it running?"
    exit 1
  fi
  sleep 2
done
echo "API is up."

echo "==> Logging in as bootstrap admin ..."
ADMIN_TOKEN=$(curl -sf -X POST "${API}/auth/login" \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@example.com","password":"password123"}' \
  | sed -E 's/.*"token":"([^"]+)".*/\1/')
if [[ -z "${ADMIN_TOKEN}" || "${ADMIN_TOKEN}" == *"email"* ]]; then
  echo "Failed to obtain admin token. Check ADMIN_EMAIL / ADMIN_PASSWORD."
  exit 1
fi

SUFFIX=$(date +%s)
CUSTOMER_EMAIL="customer-${SUFFIX}@example.com"

echo "==> Registering customer ${CUSTOMER_EMAIL} ..."
curl -sf -X POST "${API}/users" \
  -H "Content-Type: application/json" \
  -d "{\"name\":\"Demo Customer\",\"email\":\"${CUSTOMER_EMAIL}\",\"password\":\"password123\"}" \
  >/dev/null

CUSTOMER_TOKEN=$(curl -sf -X POST "${API}/auth/login" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"${CUSTOMER_EMAIL}\",\"password\":\"password123\"}" \
  | sed -E 's/.*"token":"([^"]+)".*/\1/')

echo "==> Admin creates a product ..."
PRODUCT_JSON=$(curl -sf -X POST "${API}/products" \
  -H "Authorization: Bearer ${ADMIN_TOKEN}" \
  -H "Content-Type: application/json" \
  -d "{
        \"name\":\"Wireless Headphones\",
        \"description\":\"Noise-cancelling over-ear\",
        \"sku\":\"SKU-HP-${SUFFIX}\",
        \"price\":49.99,
        \"category\":\"Electronics\",
        \"initialQuantity\":50
      }")
PRODUCT_ID=$(echo "${PRODUCT_JSON}" | sed -E 's/.*"id":([0-9]+).*/\1/')
echo "Product id=${PRODUCT_ID}"

echo "==> Customer places an order ..."
ORDER_JSON=$(curl -sf -X POST "${API}/orders" \
  -H "Authorization: Bearer ${CUSTOMER_TOKEN}" \
  -H "Content-Type: application/json" \
  -d "{\"items\":[{\"productId\":${PRODUCT_ID},\"quantity\":2}]}")
ORDER_ID=$(echo "${ORDER_JSON}" | sed -E 's/.*"id":([0-9]+).*/\1/')
echo "Order id=${ORDER_ID}"

echo "==> Customer pays (idempotent) ..."
curl -sf -X POST "${API}/orders/${ORDER_ID}/payments" \
  -H "Authorization: Bearer ${CUSTOMER_TOKEN}" \
  -H "Content-Type: application/json" \
  -d "{\"idempotencyKey\":\"order-${ORDER_ID}-attempt-1\",\"paymentMethod\":\"WALLET\"}" \
  >/dev/null

echo "==> Waiting for payment to settle ..."
for i in $(seq 1 20); do
  STATUS=$(curl -sf "${API}/orders/${ORDER_ID}/status" \
    -H "Authorization: Bearer ${CUSTOMER_TOKEN}" \
    | sed -E 's/.*"status":"([^"]+)".*/\1/')
  if [[ "${STATUS}" == "PAID" ]]; then
    break
  fi
  sleep 0.5
done
echo "Order status=${STATUS}"

echo "==> Admin fulfills the order ..."
curl -sf -X PUT "${API}/admin/orders/${ORDER_ID}/status" \
  -H "Authorization: Bearer ${ADMIN_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{"status":"FULFILLED"}' \
  >/dev/null

FINAL=$(curl -sf "${API}/orders/${ORDER_ID}/status" \
  -H "Authorization: Bearer ${CUSTOMER_TOKEN}" \
  | sed -E 's/.*"status":"([^"]+)".*/\1/')
echo "Final order status=${FINAL}"

echo "==> Customer notifications ..."
curl -sf "${API}/notifications" \
  -H "Authorization: Bearer ${CUSTOMER_TOKEN}" \
  | head -c 400
echo
echo
echo "Demo complete. Swagger UI: ${BASE_URL}/swagger-ui.html"
