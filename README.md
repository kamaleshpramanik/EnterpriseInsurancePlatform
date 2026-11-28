# Enterprise Insurance & Policy Management Platform

## Overview

This repository contains a production‑ready monorepo implementing an insurance policy management platform with three services:

- **core‑policy‑service** – Spring Boot application exposing REST endpoints for policy and claim management.
- **analytics‑pricing‑service** – Django application providing pricing analytics and reporting.
- **frontend** – React single‑page application for user interaction.

All services are containerised and orchestrated with **Docker‑Compose** for local development and **Kubernetes** manifests for production deployment.

## Quick Start (Docker Compose)

```powershell
# Build images (first run may take a while)
docker-compose build

# Start the stack in the background
docker-compose up -d

# Verify health endpoints
curl http://localhost:8080/actuator/health   # core‑policy‑service
curl http://localhost:8000/health/         # analytics‑pricing‑service
curl http://localhost:3000                # React UI (open in browser)
```

The stack includes MySQL and Redis containers. The Spring Boot service waits for MySQL to become ready using the `wait‑for‑db.sh` script.

## Architecture Diagram

```mermaid
flowchart LR
    subgraph DB[Database Layer]
        MySQL[(MySQL)]
        Redis[(Redis)]
    end
    subgraph Services[Application Services]
        Core[core‑policy‑service (Spring Boot)]
        Analytics[analytics‑pricing‑service (Django)]
        Front[frontend (React)]
    end
    DB --> Core
    DB --> Analytics
    Core --> Front
    Analytics --> Front
```

## Kubernetes Manifests

The `k8s/` directory contains ready‑to‑apply manifests for a GKE/AKS/EKS cluster. See the `README.md` inside that folder for deployment instructions.

## License

MIT License.
