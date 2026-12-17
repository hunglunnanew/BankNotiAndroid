# REST API V3 sandbox

Base: `http://127.0.0.1:8766`. Không có endpoint live. JSON, header `X-Lunna-Key` (token do CLI tạo). `BANK_API_KEY` và `BANK_READ_KEY` không có tác dụng ở đây.

| Method | Path | Scope |
|---|---|---|
| GET | /api/v3/health | public |
| POST | /api/v3/orders | orders:write |
| GET | /api/v3/orders?limit=50&offset=0 | orders:read |
| GET | /api/v3/orders/{id} | orders:read |
| POST | /api/v3/orders/{id}/cancel | orders:write |
| POST | /api/v3/orders/{id}/simulate | sandbox:simulate |
| GET | /api/v3/events?after=0&limit=50 | events:read |
| GET | /api/v3/public/{token} | bearer public checkout token in path |

Create body: `{"orderId":"DEMO-001","amount":50000,"mode":"sandbox","expiresIn":600}`. Required orderId ASCII 1–64 chars `[A-Za-z0-9_-]`, amount integer 1,000–100,000,000; expiresIn optional integer 60–3600 seconds (600 default). Unknown fields rejected. Response: id, external_id, amount, created/expires Unix UTC seconds, status, mode, currency, verified, checkoutPath. POST cancel/simulate body `{}`. No external URLs, QR real, raw bank text or transaction ingestion. Public checkout has minimal sandbox details and no merchant key. All lists bounded; events ordered by ascending sequence. Errors JSON `{ "error": "code" }`, HTTP 401 invalid key, 403 scope/host/origin, 404 missing, 409 conflict, 422 invalid, 415 wrong content type. New order 201; idempotent retry 200.

Events: `sequence`, `payload` object, `signature` hex HMAC-SHA256 over canonical JSON (UTF-8, sorted keys, no extra whitespace, non-ASCII preserved). Payload contains `id`, `type`, `mode`, `timestamp`, `order`. Sample Python validation helper `gateway.verify_event(secret,payload,signature)`; deduplicate payload.id and advance cursor after durable processing. For signed automatic delivery to a loopback test receiver, see WEBHOOK.md and V3.1.md. Only sandbox status, never `PAID`.


Admin API (local only, separate `X-Lunna-Admin` header): see [V3.1](V3.1.md).
