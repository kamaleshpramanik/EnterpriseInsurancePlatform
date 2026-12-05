# Enterprise Insurance & Policy Management Platform

A multi-service insurance platform for policy lifecycles, customer onboarding, claims processing, premium calculation and analytics.

| Service | Stack | Port | Role |
| --- | --- | --- | --- |
| `core-policy-service` | Java 17, Spring Boot 3, Hibernate, Flyway | 8080 | Customers, policies, claims, security |
| `analytics-pricing-service` | Python 3.11, Django 4.2 | 8000 | Premium calculation, analytics |
| `frontend` | React 18, Vite, served by nginx | 3000 | Web UI; proxies `/api` and `/pricing` to the services |
| `postgres` | PostgreSQL 15 | 5432 | Shared database (core tables in the `policy` schema, Django tables in `public`) |
| `redis` | Redis 7 | 6379 | Cache |

## Quick start (Docker Desktop)

```powershell
docker compose up --build -d
docker compose ps        # all services should be "healthy"
```

Then open **http://localhost:3000**. The home page shows the health of both back-end services.

If `docker compose` is not recognised on Windows, use `docker-compose` (with a hyphen) instead.

Health checks:

```powershell
curl http://localhost:8080/actuator/health      # core-policy-service
curl http://localhost:8000/health/              # analytics-pricing-service
curl http://localhost:3000/api/actuator/health  # through the frontend proxy
```

Try the premium calculator:

```powershell
curl -X POST http://localhost:8000/api/v1/premium/calculate/ `
  -H "Content-Type: application/json" `
  -d '{"product_code": "AUTO", "coverage_amount": 10000}'
```

Stop the stack with `docker compose down`. Your data is kept in the `postgres-data` volume. `docker compose down -v` deletes the database.

## Core policy API

Interactive docs: **http://localhost:8080/swagger-ui.html**. Log in with `POST /auth/login`, click **Authorize** and paste the token.

Demo users (password `demo123` for all), created on first start:

| Username | Role | Can do |
| --- | --- | --- |
| `admin` | ADMIN | Everything |
| `agent` | AGENT | Register customers, issue and renew policies, file claims |
| `underwriter` | UNDERWRITER | Decide KYC, activate or cancel policies, assign claims |
| `adjuster` | CLAIMS_ADJUSTER | Approve, reject and close the claims assigned to them |

Sample customers, policies and claims in every state are also created on an empty database (`SEED_DEMO_DATA=false` turns this off).

| Area | Endpoints | Workflow |
| --- | --- | --- |
| Auth | `POST /auth/login`, `GET /auth/me`, `GET /users?role=` | JWT, 8 hours |
| Customers | `POST /customers`, `GET /customers?q=&kycStatus=`, `GET /customers/{id}`, `POST /customers/{id}/kyc` | KYC: PENDING → VERIFIED or REJECTED |
| Policies | `POST /policies`, `GET /policies?status=&customerId=`, `GET /policies/{id}`, `POST /policies/{id}/activate`, `/cancel`, `/renew` | PENDING → ACTIVE → CANCELLED or EXPIRED (nightly job); renewal issues the next term |
| Claims | `POST /claims`, `GET /claims?status=&policyId=&adjusterId=`, `GET /claims/{id}`, `GET /claims/{id}/events`, `POST /claims/{id}/assign`, `/approve`, `/reject`, `/close` | FILED → UNDER_REVIEW → APPROVED or REJECTED → CLOSED, every step in the audit trail |

Business rules return `409` with a clear message, for example issuing a policy before KYC is verified, or approving a claim whose incident date is outside the policy's coverage.

Try it from PowerShell:

```powershell
$t = (Invoke-RestMethod -Method Post http://localhost:8080/auth/login -ContentType application/json `
      -Body '{"username":"agent","password":"demo123"}').token
Invoke-RestMethod http://localhost:8080/policies -Headers @{Authorization = "Bearer $t"}
```

## Database

- Core service tables are created by **Flyway** from `core-policy-service/src/main/resources/db/migration`.
- Django tables and seed pricing rules (AUTO, HOME, LIFE) are created by `python manage.py migrate`, which runs automatically when the container starts.

## Architecture

```mermaid
flowchart LR
    Browser --> Front[frontend - nginx :3000]
    Front -- /api --> Core[core-policy-service :8080]
    Front -- /pricing --> Analytics[analytics-pricing-service :8000]
    Core --> PG[(PostgreSQL)]
    Core --> Redis[(Redis)]
    Analytics --> PG
```

## Running tests without Docker

```powershell
# Spring Boot (needs PostgreSQL on localhost:5432, e.g. "docker-compose up -d postgres")
cd core-policy-service
mvn test

# Django (needs PostgreSQL on localhost:5432, e.g. "docker compose up -d postgres")
cd analytics-pricing-service
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
python manage.py test
```

GitHub Actions runs all tests and builds every Docker image on each push and pull request (`.github/workflows/ci.yml`).

## License

MIT License.
