# Smart Hospital Management System (SHMS) — CarePoint

> **Scope:** Three React + Vite + TypeScript portals, a Spring Boot REST API, and MongoDB persistence.

## Architecture

```text
smart-hospital-management/
├── frontend/
│   ├── patient/patient-web/  # React 19 + Vite + TypeScript (port 5173)
│   ├── doctor/doctor-web/    # React 19 + Vite + TypeScript (port 5174)
│   └── admin/admin-web/      # React 19 + Vite + TypeScript (port 5175)
├── packages/
│   ├── ui/               # Shared CarePoint design tokens + accessible UI primitives
│   ├── api-client/       # Zod schemas, typed /api/v1 REST client + in-browser demo adapter
│   └── config/           # Shared TypeScript & ESLint configs
├── infra/
│   └── mongo-init/       # Replica set init, 15 strict $jsonSchema collections, indexes, synthetic seeds
├── backend/              # Spring Boot REST API (port 8080)
├── compose.yaml          # MongoDB (rs0), backend API, and 3 frontend Nginx containers
└── .env.example
```

### Backend Layers

The Spring Boot API follows a controller-service-repository structure:

- `backend/src/main/java/com/carepoint/controller/` maps HTTP requests and delegates to services.
- `backend/src/main/java/com/carepoint/service/` contains authentication, directory, patient, doctor, admin, and notification workflows.
- `backend/src/main/java/com/carepoint/repository/` keeps persistence separate by MongoDB collection, with shared low-level operations in `MongoCollectionRepository`.

### API Modes (`VITE_API_MODE`)

- **`rest` (default):** Uses `createRestApiClient` to call the Spring Boot `/api/v1` API. Appointment bookings, slot reservations, and doctor appointment views are stored/shared through MongoDB.
- **`demo`:** Optional isolated, in-memory synthetic data for UI-only development. It does not share data between portals and is not the integrated mode.

## Synthetic Demo Accounts (`demo` mode only)

| Portal | URL | Email | Password |
| --- | --- | --- | --- |
| Patient | `http://localhost:5173` | `maya.patel@example.com` | `demo1234` |
| Doctor | `http://localhost:5174` | `elena.rossi@carepoint.example` | `demo1234` |
| Super Admin | `http://localhost:5175` | `admin@carepoint.example` | `demo1234` |

*(Auth pages intentionally do not display or autofill credentials in the UI.)*

## Quick Start (Local Development)

```bash
npm install

# Start MongoDB, initialize its replica set/schema/seeds, and start the API
docker compose up --build mongodb mongo-init backend

# Run each portal in its own terminal; these use the REST API by default
npm run dev:patient   # http://localhost:5173
npm run dev:doctor    # http://localhost:5174
npm run dev:admin     # http://localhost:5175
```

The backend is available at `http://localhost:8081/api/v1`. To run the complete stack, including Nginx-served portals, use `docker compose up --build`.

## Verification Commands

```bash
# Validate MongoDB JSON Schemas, indexes & synthetic seed referential integrity (no mongosh required)
npm run db:validate

# Type-check all workspaces
npm run typecheck

# Run Vitest + React Testing Library test suites
npm test

# Production Vite builds for all three apps
npm run build
```

## Docker Compose (Frontend + Backend + MongoDB)

```bash
cp .env.example .env
docker compose up --build
```

Services started:
- `mongodb` (`localhost:27018`, single-node replica set `rs0`; the backend connects internally on port 27017)
- `mongo-init` (applies replica set init, 15 strict `$jsonSchema` validators, unique/compound indexes, and idempotent synthetic seeds)
- `backend` (`http://localhost:8081`, Spring Boot API using MongoDB)
- `patient-web` (`http://localhost:5173`)
- `doctor-web` (`http://localhost:5174`)
- `admin-web` (`http://localhost:5175`)

### Run Spring Boot directly on Windows

The local Spring Boot defaults use API port `8081` and MongoDB at `127.0.0.1:27018`.
Start MongoDB and its initialization first, then stop the Compose backend if it is running
because it also publishes host port `8081`:

```powershell
docker compose up -d mongodb mongo-init
docker compose stop backend
cd backend
.\mvnw-java21.cmd spring-boot:run
```

The direct-run MongoDB URI uses `directConnection=true` to connect to the Compose replica-set
member through its host-mapped port. Use either the direct Spring Boot process or the Compose
backend on host port `8081`, not both at once.
The backend is configured for Java 21; on Windows, use `mvnw-java21.cmd` so Maven selects the
project JDK even if the system default is another version. Set `JAVA21_HOME` if Java 21 is not
installed at `%ProgramFiles%\Java\jdk-21`.

## Design Notes

- Follows the CarePoint palette in `COLOR_PALETTE.md`: teal `#3494A4`, hover `#277786`, subtle `#E7F3F5`, aqua `#9DCCD5`, mist gradient, `#F2F2F2` canvas, `#FFFFFF` cards, `#D9DBDD` borders, `#101010` primary text/CTAs, and semantic status colours paired with icons and text labels.
- Note: `docs/design.md` was referenced in the prompt but was not present in the attached documents or workspace; layouts follow `COLOR_PALETTE.md`, `PRD.md`, and `spec.md`.
- This is a **prototype MVP** using synthetic data only — not certified for real patient data or real payments.
