# EnterpriseInsurancePlatform – Functional Overview

## 1. Project Summary
The **EnterpriseInsurancePlatform** is a multi‑service insurance application consisting of:
- **Core Policy Service** – Spring Boot (Java) REST API that manages policies, premiums, and underwriting logic.
- **Analytics Pricing Service** – Django (Python) service that provides pricing analytics, reports and rule‑engine calculations.
- **Frontend** – A React‑based UI (served via **nginx**) that consumes both services.
- **Database** – PostgreSQL instance shared by the two back‑ends.
- **Redis** – Used for caching and asynchronous job queues.
- **Docker / Docker‑Compose** – All components are containerised, enabling a single‑command local development environment.

---
## 2. Service Details
| Service | Language / Framework | Main responsibilities | Key entry point |
|---|---|---|---|
| **core‑policy‑service** | Java 17, Spring Boot | CRUD for policies, premium calculations, validation rules | `com.insurance.PolicyApplication` (runs on `http://localhost:8080`) |
| **analytics‑pricing‑service** | Python 3.11, Django | Pricing analytics, rule‑based premium simulations, CSV/JSON export | `manage.py runserver 0.0.0.0:8000` |
| **frontend** | JavaScript (React), Nginx | UI for agents & customers, consumes the two APIs via `/api/**` proxy | Served on `http://localhost:3000` |
| **postgres** | PostgreSQL 15 | Stores policy, customer, premium, and analytics data | `postgres://postgres:password@postgres:5432/insurance_db` |
| **redis** | Redis 7 | Cache (background jobs planned) | `redis://redis:6379/0` |

---
## 3. Docker‑Compose Set‑up (local dev)
The repository ships a ready‑to‑run **docker‑compose.yml**.  The default compose creates the following services:
```
services:
  core-policy-service   # Spring Boot (8080)
  analytics-pricing-service # Django (8000)
  frontend               # React dev server (3000)
  postgres               # PostgreSQL (5432)
  redis                  # Redis (6379)
```
### How to start locally (Windows PowerShell)
```powershell
# 1️⃣ Clone / extract the repo (already done)
cd C:\path\to\EnterpriseInsurancePlatform

# 2️⃣ Build and start all containers
docker compose up --build -d

# 3️⃣ Verify health
docker compose ps   # all services should be "Up"
```
The UI will be reachable at **http://localhost:3000**.  API endpoints are proxied under `/api/` (e.g. `http://localhost:3000/api/policies`).

### Stopping & cleaning
```powershell
docker compose down --remove-orphans
# Data stays in the postgres-data volume.
# Only if you want to wipe the database and start fresh:
# docker compose down -v
```
---
## 4. Running Tests Locally
```powershell
# Spring Boot unit/integration tests
cd core-policy-service
mvn test

# Django tests
cd ../analytics-pricing-service
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
python manage.py test
```
All tests pass in the containerised environment as verified during the preparation stage.

---
## 5. Deploying to AWS (future live demo)
The project is already container‑ready, so typical AWS deployment paths are:
1. **Amazon ECS (Fargate) or AWS EKS** – Deploy each Docker image as a service.  Use an **Application Load Balancer** to expose the API endpoints and the React UI.
2. **Amazon RDS (PostgreSQL)** – Managed PostgreSQL instance; update the `DATABASE_URL` environment variable in the Docker Compose files (or in ECS task definitions) to point to the RDS endpoint.
3. **Amazon ElastiCache (Redis)** – Replace the local Redis container with a managed Redis cluster.
4. **CI/CD** – Set up a GitHub Actions workflow that builds Docker images, pushes them to **Amazon ECR**, and triggers a deployment (ECS service update or Helm chart for EKS).
5. **Domain & TLS** – Use **Amazon Route 53** for DNS and **AWS Certificate Manager** for HTTPS termination at the ALB.

A typical high‑level pipeline:
```
GitHub → GitHub Actions → Build images → ECR → ECS Service Update → ALB (HTTPS) → Public URL
```
You can also host the static React build on **Amazon S3 + CloudFront** and keep the back‑ends on ECS/EKS if you prefer a server‑less front‑end.

---
## 6. Quick‑Start Checklist for AWS
- [ ] Create an **ECR repository** for each service image.
- [ ] Add GitHub Actions workflow (`.github/workflows/deploy.yml`).
- [ ] Provision an **RDS** PostgreSQL instance and set credentials as Secrets Manager values.
- [ ] Provision **ElastiCache** Redis if you need caching.
- [ ] Define an **ECS task definition** for each container (or Helm charts for EKS).
- [ ] Set up an **ALB** with path‑based routing (`/api/*` → backend services, `/` → React).
- [ ] Configure **IAM roles** for the task execution role to pull from ECR.
- [ ] Deploy via the CI pipeline or manually via the ECS console.

---
## 7. Where to Find More Info
- `docker-compose.yml` – full service definitions.
- `README.md` – local‑run instructions and environment‑variable defaults.
- `frontend/README.md` – UI build & deployment notes.
- `core-policy-service/README.md` – Spring Boot configuration.
- `analytics-pricing-service/README.md` – Django settings.

---
*This artifact is intended as a reference for local execution and future AWS deployment.  Feel free to ask for any detailed YAML snippets or CI‑CD examples.*