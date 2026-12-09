# FieldSync backend (demo)

Spring Boot 3 / Java 17 demo API for offline-first field work in Zambia: FMCG order capture, field KYC and loan
collections. Agents work offline, then upload batches; every accepted batch gets a SHA-256 proof that can be anchored
on NEAR. Built for the demo discussed with Bryant Beeler. **Demo grade, not production** (see [Limits](#limits)).

## Architecture: where this service sits (MVC boundary)

| Layer | Owner | Responsibility |
|---|---|---|
| **View** + client-side **Controller** | Auto AI engine (device / web client) | Drives the agent through prompts, captures orders / KYC / repayments offline, queues them with a client-generated UUID, retries uploads when back online |
| **Model** (state + business rules) | **This backend** | Source of truth. Dedupes on the client UUID, validates every item on its own, persists to Postgres, computes and anchors proofs, serves delta sync |

Rules that matter for trust (totals, payment consistency, NRC / phone formats, agent ownership, idempotency) live
here, never only in the client. The AI engine may pre-validate for UX, but the server re-checks everything.

```
 Auto AI engine (View + client Controller)          FieldSync backend (Model)
 ┌──────────────────────────────┐   batch upload    ┌──────────────────────────────────┐
 │ prompts → capture → outbox   │ ───────────────▶  │ dedupe → validate → persist (PG) │
 │ (clientOrderId / RecordId)   │ ◀───────────────  │ per-item ACCEPTED/DUPLICATE/     │
 │ clear ACCEPTED + DUPLICATE   │  results + proof  │ REJECTED + SHA-256 proof         │
 │ GET /orders?since= on resume │ ◀───────────────  │ delta sync by server receivedAt  │
 └──────────────────────────────┘                   └───────────────┬──────────────────┘
                                                                    │ ProofAnchorService
                                                                    ▼
                                                    NEAR Social: <account>/proofs/<hash>
```

## Run locally

```bash
./mvnw spring-boot:run          # H2 in-memory DB, demo data seeded on start
open http://localhost:8080      # redirects to Swagger UI
```

Against Postgres:

```bash
docker run -d -p 5432:5432 -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=fieldsync postgres:16
JDBC_DATABASE_URL=jdbc:postgresql://localhost:5432/fieldsync JDBC_DATABASE_USERNAME=postgres \
JDBC_DATABASE_PASSWORD=postgres ./mvnw spring-boot:run
```

Tests: `./mvnw test`.

## Using the API

In Swagger UI click **Authorize** and paste a demo key. Every `/api/**` call needs the `X-Agent-Key` header except
proof verification, which is public. Swagger shows "Authorized" for any text, so check the key with
`GET /api/v1/agents/me`. The prefilled request bodies are for AG-001 and are accepted as-is; running one again
returns `DUPLICATE`.

| Agent | Region | `X-Agent-Key` |
|---|---|---|
| AG-001 Chanda Mulenga | Lusaka | `demo-key-ag-001` |
| AG-002 Mwila Banda | Copperbelt | `demo-key-ag-002` |
| AG-003 Natasha Phiri | Eastern | `demo-key-ag-003` |

Merchants `MR-001` to `MR-005` are seeded too (`GET /api/v1/merchants`). On an empty database the app pushes sample
batches (5 orders, 2 KYC records, 2 repayments) through the real services, so proofs and delta sync show data at once.

| Endpoint | Purpose |
|---|---|
| `POST /api/v1/orders/batch` | Upload offline orders; idempotent on `clientOrderId` |
| `GET /api/v1/orders?agentId=&since=` | Delta sync: orders received after `since` (server time); pass back `nextSince` |
| `POST /api/v1/kyc/batch` | Upload KYC records; idempotent on `clientRecordId`; stored as `PENDING_REVIEW` |
| `GET /api/v1/kyc` | The agent's KYC records with their review status |
| `POST /api/v1/collections/batch` | Upload loan repayments; idempotent on `clientRecordId` |
| `GET /api/v1/proofs/{hash}` | Verify a batch proof (re-hash + NEAR read-back); personal data redacted for non-owners |
| `GET /api/v1/proofs` | Latest 50 proofs |
| `GET /api/v1/merchants`, `GET /api/v1/agents/me` | Reference data for the device cache |

Example:

```bash
curl -s localhost:8080/api/v1/orders/batch -H 'X-Agent-Key: demo-key-ag-001' -H 'Content-Type: application/json' -d '{
  "items": [{
    "clientOrderId": "3f6c1f0e-8a52-4a4e-9a51-0c1d2e3f4a5b",
    "agentId": "AG-001", "deviceId": "DEV-LSK-01", "merchantId": "MR-001",
    "capturedAt": "2026-12-08T09:30:00Z", "currency": "ZMW",
    "lineItems": [{"sku": "MAZOE-2L", "description": "Mazoe Orange 2L", "quantity": 6, "unitPrice": 68.50}],
    "payment": {"method": "MOBILE_MONEY", "status": "PAID", "amount": 411.00, "reference": "MTN-ABC123"}
  }]}'
```

Response: `received / accepted / duplicates / rejected` counts, a `results` entry per item
(`ACCEPTED`, `DUPLICATE` or `REJECTED` with `errors`) and a `proof` with its `hash` and `verifyUrl`. Sending the same
item again returns `DUPLICATE`, so the device can clear it from its outbox either way.

### Sync semantics

- **Idempotency:** the device generates the UUID when the record is captured. Re-uploads after a dropped connection
  never create duplicates. Duplicates inside one batch are also caught.
- **Per-item validation:** one bad item never blocks the rest of the batch. Malformed JSON rejects the whole request (400).
- **Delta cursor:** `since` compares with the server's `receivedAt`, not the device clock, so clock drift cannot hide
  records. Pages hold 500 orders; keep calling with `nextSince` while `hasMore` is true.
- **Business rules:** order total is computed server-side from line items; `PAID` must equal the total, `UNPAID` must
  be 0, mobile-money payments need a reference; KYC needs a Zambian NRC (`123456/10/1`), a `+260` phone and age 18+;
  non-cash repayments need a `receiptNo`; items must belong to the agent behind the key; `capturedAt` cannot be more
  than 10 minutes in the future.

## Proofs and NEAR anchoring (DePIN / RWA demo layer)

For every batch with at least one accepted item the server builds a payload
`{v, app, kind, batchId, agentId, receivedAt, items}` (accepted items as submitted, sorted by client ID), serialises
it as canonical JSON (sorted keys, ISO-8601 dates, no whitespace) and stores its SHA-256 in `proofs`, together with
the canonical text. Records link to their proof via `proof_hash`.

`ProofAnchorService` is the ledger boundary. `NearProofAnchorService` mirrors Busongo's `src/lib/web3/near.ts`: when
`NEAR_ACCOUNT_ID` and `NEAR_PRIVATE_KEY` are set it calls `set` on the NEAR Social contract (`v1.social08.testnet` /
`social.near`) writing `{ "<account>": { "proofs": { "<hash>": "<kind>" } } }`, i.e. the key
`<account>/proofs/<hash>`. Otherwise it only logs. Anchoring runs after the DB commit, so a NEAR outage never loses
field data; the proof just stays unanchored.

`GET /api/v1/proofs/{hash}` returns the payload and checks:

- `integrityOk`: SHA-256 of the stored canonical payload still equals the hash.
- `payloadRedacted`: personal fields (`fullName`, `nrcNumber`, `phone`, `dateOfBirth`, `address`, GPS, `idPhotoRef`,
  `borrowerName`) show as `[redacted]` unless the `X-Agent-Key` belongs to the agent who submitted the batch. Only
  the hash goes on-chain, never personal data.
- `onChainValue` / `onChainMatch`: live read of `<signer>/proofs/<hash>` from NEAR Social (when anchored), plus an
  explorer link for the transaction.

| Env var | Default | Notes |
|---|---|---|
| `NEAR_ACCOUNT_ID` | unset | e.g. `fieldsync-demo.testnet` |
| `NEAR_PRIVATE_KEY` | unset | `ed25519:...` full-access key; each write attaches 0.01 NEAR for SocialDB storage |
| `NEAR_NETWORK` | `testnet` | `mainnet` switches to `social.near` |
| `NEAR_RPC_URL` | `rpc.<network>.fastnear.com` | `rpc.*.near.org` is deprecated and rate-limited |

## Deploy (Render free tier)

`render.yaml` is a Render Blueprint: a free Docker web service plus a free Postgres. In Render choose
**New → Blueprint**, pick this repo and apply. Flyway creates the schema and the seeder loads demo data on first boot.
Optionally set `NEAR_ACCOUNT_ID` / `NEAR_PRIVATE_KEY` in the dashboard.

Free-tier caveats: the service sleeps after 15 minutes idle (first request takes about a minute) and free Postgres
expires after 30 days.

Other hosts: build the `Dockerfile` and set `SPRING_PROFILES_ACTIVE=prod` plus `JDBC_DATABASE_URL`,
`JDBC_DATABASE_USERNAME`, `JDBC_DATABASE_PASSWORD`. `PORT` is honoured.

| Env var | Default |
|---|---|
| `PORT` | `8080` |
| `JDBC_DATABASE_URL` | H2 in-memory |
| `SEED_DEMO_DATA` | `true` |

## Limits

- Auth is a static per-agent `X-Agent-Key` stored in plain text; no users, roles, rate limits or key rotation.
- KYC stores personal data (NRC, phone, GPS) unencrypted; ID photos are only references. A real deployment needs
  encryption at rest, access control and Zambia Data Protection Act compliance.
- No review workflow for KYC beyond the `PENDING_REVIEW` status.
- Anchoring is synchronous per batch and uses one shared NEAR account.
