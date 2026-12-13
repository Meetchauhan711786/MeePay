# MeePay — Payment Gateway Backend

A fault-tolerant payment gateway backend built with **Java 25, Spring Boot 4, Spring Security, Redis (Lua), and PostgreSQL**, designed around dual authentication planes, atomic rate limiting, distributed idempotency, AES-GCM envelope encryption, and Strategy/Adapter multi-rail payment routing.

---

## System Architecture

```text
Merchant UI (Bearer JWT)
   │
   ▼  [JWT Filter Chain · @Order(1)]
Spring Boot 4 REST API  ◀── [API Key + Lua Rate Limit + Idempotency · @Order(2)]
   │                          ▲
   │                          │  Basic Auth + X-Idempotency-Key
   │                   Merchant Backend
   ├──▶ Redis (API Key Cache, Lua Rate Limit, Idempotency Lock)
   ├──▶ PostgreSQL (Orders, Payments, Vault, Transition Logs)
   └──▶ PaymentGatewayRouter (Strategy Map)
          ├── CARD        ──▶ AES-GCM Card Vault ──┐
          ├── UPI         ─────────────────────────┼─▶ PaymentProcessorRouter
          ├── NET_BANKING ─────────────────────────┤       ▲
          └── WALLET      ─────────────────────────┘       │
                                                           │
                                            BankCallBackSimulator (@Scheduled)
```

---

## Payment State Machine

Every transition is validated by `PaymentStateMachine` and logged to `payment_transition_log`:

| From State | Event | Next State |
|---|---|---|
| `CREATED` | `AUTHORIZE_ATTEMPT` | `AUTHORIZING` |
| `CREATED` | `CANCEL` | `CANCELLED` |
| `AUTHORIZING` | `AUTHORIZE_SUCCESS` | `AUTHORIZED` |
| `AUTHORIZING` | `AUTHORIZE_FAIL` | `FAILED` |
| `AUTHORIZING` | `CANCEL` | `CANCELLED` |
| `AUTHORIZED` | `CAPTURE_REQUEST` | `CAPTURING` |
| `AUTHORIZED` | `CAPTURE_TIMEOUT` | `AUTH_EXPIRED` |
| `CAPTURING` | `CAPTURE_SUCCESS` | `CAPTURED` |
| `CAPTURING` | `CAPTURE_FAIL` | `FAILED` |
| `CAPTURED` | `REFUND_INIT` | `PARTIALLY_REFUNDED` |
| `PARTIALLY_REFUNDED` | `REFUND_COMPLETE` | `REFUNDED` |
| `CAPTURED` | `SETTLE` | `SETTLED` |

---

## Key Engineering Highlights

* **Dual Security Planes (`WebSecurityConfig`):**
  * **Control Plane (JWT):** Stateless HMAC-SHA256 JWT authentication for merchant signup, login, and API key management.
  * **Data Plane (Basic API Keys):** Server-to-server Basic Auth (`keyId:keySecret`) with BCrypt-hashed secrets, **24-hour key-rotation grace periods**, and **60s Redis negative caching** to prevent invalid-key cache penetration.
* **Atomic Rate Limiting & Distributed Idempotency:**
  * Redis Lua sliding-window (`sliding-lua`) and token-bucket (`bucket`) rate limiters using Redis `TIME` to eliminate multi-node clock drift, with configurable `fail-open`/`fail-closed` behavior and Micrometer metrics.
  * `IdempotencyFilter` using Redis `SETNX` (`30s` in-flight lock returning `409 Conflict`, `24h` replay cache for completed responses).
* **AES-GCM Envelope Card Vault (`VaultServiceImpl`):**
  * Validates cards with `@LuhnCheck`, generates a unique 32-byte DEK per card, encrypts the PAN with AES-GCM, wraps the DEK using the master key, and zeroes decrypted `byte[]` buffers in `finally`.
* **Concurrency & Chaos Simulation (`PaymentServiceImpl`, `BankCallBackSimulator`):**
  * Acquires `PESSIMISTIC_WRITE` row locks on `OrderRecord` (`@Version` enabled) and rejects concurrent active payments on the same order.
  * Includes a `@Scheduled` `BankCallBackSimulator` supporting `NORMAL`, `SLOW`, `TIMEOUT`, `SUCCESS`, and `FAILURE` modes.

---

## API Endpoints

| Plane | Method | Endpoint | Purpose |
|---|---|---|---|
| Control (Public) | `POST` | `/v1/auth/signup` | Register merchant & owner user |
| Control (Public) | `POST` | `/v1/auth/login` | Issue merchant JWT |
| Control (JWT) | `POST` | `/v1/merchants/api-keys` | Generate API key & secret (shown once) |
| Control (JWT) | `GET` | `/v1/merchants/api-keys` | List merchant API keys |
| Control (JWT) | `POST` | `/v1/merchants/api-keys/{keyId}/rotate` | Rotate secret with 24h grace period |
| Control (JWT) | `DELETE` | `/v1/merchants/api-keys/{keyId}` | Revoke API key & evict Redis cache |
| Data (API Key) | `POST` | `/v1/vault/tokenize` | Tokenize card with AES-GCM envelope encryption |
| Data (API Key) | `POST` | `/v1/orders` | Create payment order (`receipt` dedup) |
| Data (API Key) | `GET` | `/v1/orders/{orderId}` | Fetch order details |
| Data (API Key) | `POST` | `/v1/orders/{orderId}/cancel` | Cancel unpaid order |
| Data (API Key) | `GET` | `/v1/orders/{orderId}/payments` | List payment attempts for an order |
| Data (API Key) | `POST` | `/v1/payments` | Initiate payment (`CARD`, `UPI`, `NET_BANKING`, `WALLET`) |
| Data (API Key) | `POST` | `/v1/payments/{paymentId}/capture` | Capture an authorized payment |

---

## Local Setup & Testing

1. **Configure environment variables:**
   ```bash
   cp .env.example .env
   ```
   Fill in PostgreSQL (`DB_URL`, `DB_USER`, `DB_PASS`), Redis (`REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD`), a 32-byte Base64 `VAULT_MASTER_KEY`, and `JWT_SECRET_KEY`.
2. **Run unit tests (JUnit 5 + Mockito):**
   ```bash
   ./mvnw test
   ```
3. **Start the application:**
   ```bash
   ./mvnw spring-boot:run
   ```
4. **API Collection:** Import [`postman/MeePay-API.postman_collection.json`](./postman/MeePay-API.postman_collection.json) into Postman.
