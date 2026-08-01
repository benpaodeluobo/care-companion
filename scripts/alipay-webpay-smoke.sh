#!/usr/bin/env bash
# 本地验证：拿到用户 token 与待支付订单 id 后，请求支付宝手机网站支付中转页 URL。
# 用法：
#   export API_BASE=http://localhost:8080/api
#   export USER_TOKEN=eyJ...
#   export ORDER_ID=123
#   ./scripts/alipay-webpay-smoke.sh
set -euo pipefail
API_BASE="${API_BASE:-http://localhost:8080/api}"
USER_TOKEN="${USER_TOKEN:?先 export USER_TOKEN}"
ORDER_ID="${ORDER_ID:?先 export ORDER_ID}"

echo "== GET /client/pay/channel =="
curl -sS "${API_BASE}/client/pay/channel" | head -c 800
echo
echo
echo "== POST /client/pay/alipay/webpay =="
curl -sS -X POST "${API_BASE}/client/pay/alipay/webpay" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer ${USER_TOKEN}" \
  -d "{\"orderId\":${ORDER_ID}}" | head -c 1200
echo
