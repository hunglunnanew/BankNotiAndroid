# AGENTS.md — Lunna Banking Hub V3.1

## Scope and source of truth

This repository contains Android 2.5.3, Cloudflare Worker 2.5.2, legacy Checkout V2 and a separate local V3.1 sandbox. Read `README.md` (especially section 12), `tests api/docs/API.md`, `tests api/docs/V3.1.md`, `tests api/docs/WEBHOOK.md`, implementation and tests before making changes. Verify the checked-out version; source and observed behavior take precedence over stale docs. Do not assume missing endpoints or SDKs exist.

## Integration workflow

1. Inspect the target website's framework, backend, authentication, cart, database and tests. Preserve its existing design and behavior; prefer a small adapter over a rewrite.
2. Run Gateway locally using the documented CLI. Use a dedicated test merchant, least-privilege sandbox keys and server-side configuration. Do not rotate existing admin keys without explicit authorization.
3. Connect the website backend to `http://127.0.0.1:8766` on the same machine via `X-Lunna-Key`. Use `POST /api/v3/orders`, `GET /api/v3/orders/{id}`, and cancel only as documented. Use server-calculated integer VND totals and stable external order IDs. Persist mapping and enforce user/order ownership in the website backend. Never expose merchant/admin keys in public JavaScript.
4. Render clearly labeled sandbox checkout and status UI. Validate returned `checkoutPath` as a local path. Treat `PENDING`, `SIMULATED_SUCCESS`, `CANCELLED`, `EXPIRED` as test-only statuses.
5. Optional local webhook receiver: follow the canonical HMAC-SHA256 contract in `tests api/docs/WEBHOOK.md`; verify mode, event identity and order mapping; deduplicate durably before ACK. One dispatcher per merchant/port. No fulfillment from sandbox events.
6. Run repository and target website tests; report actual outcomes, changed files, setup commands, environment placeholders, rollback and blockers.

## Non-negotiable boundaries

- V3.1 is loopback-only and sandbox-only; preserve Host/Origin, scope and authentication checks. Do not publish it, tunnel it or weaken restrictions for remote access.
- `SIMULATED_SUCCESS`, legacy `matched`, and notification-derived records are not verified payment. Never mark real orders paid, fulfill goods, grant services or record real revenue based on them. Official payment provider integration is separate and not implemented here.
- Keep real data separate from test data. No synthetic records in real Worker/D1; no raw bank notification, OTP, password or sensitive credential collection. Only authorized devices and data.
- Do not read or expose local secrets unnecessarily. Never paste real keys in chat, logs, frontend bundles or Git. Do not commit `key.txt`, `.env`, `.dev.vars`, `data/`, SQLite, backups or signing keys. `.env.example` and `key.txt.example` must contain placeholders only. Use separate admin, merchant, webhook and Worker credentials. If a secret has been exposed, recommend rotation.
- Do not perform destructive actions, deploy, push, rotate keys or change production data without explicit authorization. Preserve unrelated user changes. Do not claim unrun tests passed.

## Local commands (Windows PowerShell, repository root)

```powershell
py 'tests api/install_gateway.py'
# Create a separate test merchant/key only if needed; keep outputs private.
py 'tests api/server.py' --v3 serve
```

In another terminal at repo root:

```powershell
Invoke-RestMethod 'http://127.0.0.1:8766/api/v3/health'
powershell -NoProfile -ExecutionPolicy Bypass -File 'tests api/Regression.ps1' -SkipAndroid
```

The skip flag excludes Android test/build; report it as skipped. To test Android, use the required SDK/JDK/Gradle or the GitHub Actions workflow. Run the target website's own test/build commands according to its existing stack. No live banking calls or deployment are needed for these tests.

## Completion report

Summarize what changed, why, how to run, what was tested, exact PASS/FAIL/SKIP results, known limitations, and steps the user still needs to perform. A safe partial integration is preferable to claiming unsupported live functionality. See README section 12 for the full user-facing integration prompt and acceptance checklist.
