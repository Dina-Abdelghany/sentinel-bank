# Sentinel Bank

![CI](https://github.com/Dina-Abdelghany/sentinel-bank/actions/workflows/ci.yml/badge.svg)

A banking REST API built with Spring Boot. Customers can open accounts, deposit, withdraw and transfer money. Every withdrawal and transfer goes through a fraud check first. Suspicious ones are blocked and sent to an admin for review.

**Tech:** Java 21, Spring Boot 4, Spring Security (JWT + BCrypt), Spring Data JPA, PostgreSQL, Flyway, MapStruct, JUnit 5, Mockito, Docker, GitHub Actions

## Features

- Register / login with JWT. The account is locked for 15 minutes after 5 wrong passwords
- Open up to 3 accounts per customer
- Deposit, withdraw and transfer money
- Fraud detection with 4 rules (high amount, too many transactions, daily limit, new account)
- Admin can review fraud alerts, freeze accounts and disable users
- Audit log for every important action
- Transaction history with pagination

## Project structure

```
controller     → REST endpoints
service        → service interfaces
service/impl   → business logic
operation      → deposit / withdraw / transfer steps
fraud          → fraud engine and rules
repository     → database access (Spring Data JPA)
model          → entities and enums
dto            → request and response objects
mapper         → entity to DTO (MapStruct)
exception      → custom exceptions and global error handler
security       → JWT and security config
```

Request flow: `Controller → Service → Operation → Repository → Database`

## How a transfer works

1. If the request has an `Idempotency-Key` that was used before, return the old result instead of transferring again
2. Lock both accounts in the database (`SELECT ... FOR UPDATE`), always in the same order (by account number) to avoid deadlocks
3. Check the key again, in case the same request finished while we were waiting for the lock
4. Check the caller owns the source account, both accounts are active, and the balance is enough
5. Run the fraud rules
   - If any rule fires: save the transaction as `BLOCKED`, create a fraud alert, and return an error. The balance doesn't change
   - Otherwise: move the money and save the transaction as `COMPLETED`
6. Write an audit log entry

The blocked transaction is still saved even though the request fails, because the service method uses `@Transactional(noRollbackFor = FraudDetectedException.class)`.

## Fraud rules

| Rule | When it blocks | Default |
| --- | --- | --- |
| High amount | One transaction above the limit | 10,000 |
| Velocity | Too many transactions in a short time | 5 in 10 minutes |
| Daily limit | Total sent in the last 24 hours above the limit | 50,000 |
| New account | Account younger than 24 hours sends a big amount | 2,000 |

The values are in `application.yml` under `banking.fraud`. Each rule is a separate class that implements `FraudRule`, so adding a new rule means adding one class.

## Design patterns

- **Template Method:** `MoneyOperation` has the fixed steps of every money operation. `DepositOperation`, `WithdrawalOperation` and `TransferOperation` only implement the parts that are different
- **Strategy:** each fraud rule is a strategy, and `FraudDetectionEngine` runs all of them
- **Factory method:** `Transaction.completed(...)` and `Transaction.blocked(...)`

## Main endpoints

| Method | Endpoint | Description |
| --- | --- | --- |
| POST | `/api/auth/register` | Register |
| POST | `/api/auth/login` | Login, returns a JWT |
| POST | `/api/accounts` | Open an account |
| GET | `/api/accounts` | My accounts |
| POST | `/api/accounts/{number}/deposits` | Deposit |
| POST | `/api/accounts/{number}/withdrawals` | Withdraw |
| POST | `/api/transfers` | Transfer |
| GET | `/api/accounts/{number}/transactions` | Transaction history |
| GET | `/api/admin/fraud-alerts` | Fraud alerts (admin) |
| POST | `/api/admin/fraud-alerts/{id}/review` | Confirm or dismiss an alert (admin) |

All endpoints are in Swagger: http://localhost:8080/swagger-ui.html

Errors always have the same format:

```json
{ "status": 422, "code": "INSUFFICIENT_FUNDS", "detail": "Insufficient funds in account 100000000001" }
```

## Run locally

Needs JDK 21:

```bash
./mvnw spring-boot:run
```

This uses an in-memory H2 database and creates demo users: `admin`, `dina`, `omar` (password `Password123`).

With PostgreSQL in Docker:

```bash
cp .env.example .env
docker compose up --build
```

## Tests

```bash
./mvnw test
```

38 tests: unit tests for the fraud rules and the account entity, integration tests for the API, and concurrency tests (20 parallel withdrawals never overdraw the account, and opposite transfers at the same time don't deadlock).
