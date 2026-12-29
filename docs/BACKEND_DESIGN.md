# Backend Design

## Current implementation assessment

The existing `backend/carepoint-backend` is a Spring Boot 4.2.1 application using Java 25, MongoDB, Spring Security, JWT, and direct `MongoTemplate` controller logic. Controller classes cover the principal REST contract. It is not yet a complete clean layered implementation and requires verification, tests, and frontend integration.

## Architecture

Retain the existing project. Add/rework packages as needed:

- `config`: Mongo transactions, seeding, application configuration
- `controller`: thin HTTP adapters
- `dto.request`: validated API request records/classes
- `dto.response`: public response DTOs
- `entity`: Mongo document models
- `repository`: Spring Data Mongo repositories
- `service`: authentication and business workflows
- `security`: JWT, password encoding, filters, authorization
- `exception`: domain/API exceptions and response mapping
- `mapper`: document/DTO mapping
- `validation`: cross-field validation
- `util`: shared mapping and ID helpers

Existing direct `MongoTemplate` operations can remain temporarily, but money, ownership, state transitions, and transaction workflows should move into focused services/repositories as they are completed.

## Authentication

The backend uses stateless JWT authentication and BCrypt password encoding. Login validates role as well as credentials and emits `accessToken`, `expiresAt`, and public user data. Logout is stateless and can revoke only at the client level unless a server-side token revocation mechanism is added.

Security rules:

- Registration and login are public.
- `/api/v1/admin/**` requires `SUPER_ADMIN`.
- Doctor workflow paths require `DOCTOR` or `SUPER_ADMIN` where implemented.
- All other `/api/v1/**` paths require authentication.
- Ownership checks must verify patient/doctor identities from JWT subjects.
- Public responses must never include `passwordHash`, internal MongoDB documents, or unrelated patient fields.

## API and traceability

| Frontend feature | Controller | Service responsibility | Collection(s) |
|---|---|---|---|
| Registration/login/logout | `AuthController` | Credential, role, JWT, seed account handling | `users` |
| Patient profile | `PatientController` | Ownership and profile updates | `users` |
| Directory | `DirectoryController` | Department/treatment/doctor/slot queries | `departments`, `treatments`, `doctors`, `users`, `appointment_slots` |
| Booking/cancel | `PatientController` | Atomic slot reserve/cancel, invoice, audit, notification | `appointment_slots`, `appointments`, `invoices`, `audit_events`, `notifications` |
| Patient lists | `PatientController` | Ownership-filtered prescriptions, invoices, payments | `prescriptions`, `invoices`, `payments` |
| Sandbox checkout | `PatientController` | Ownership, invoice state, payment idempotency | `invoices`, `payments`, `notifications`, `audit_events` |
| Doctor appointments | `DoctorController` | Doctor ownership and status transitions | `appointments`, `doctors`, `audit_events` |
| Patient history | `DoctorController` | Authorized patient history aggregation | `users`, `appointments`, `prescriptions` |
| Prescriptions | `DoctorController` | Appointment ownership and immutable revisions | `prescriptions`, `appointments`, `notifications`, `audit_events` |
| Availability | `DoctorController` | Doctor-owned rules and exceptions | `availability_rules`, `availability_exceptions`, `appointment_slots` |
| Leave | `DoctorController`, `AdminController` | Policy, allowance, approval/rejection, conflict handling | `leave_requests`, `leave_policies`, `appointments`, `notifications`, `audit_events` |
| Admin doctors/departments | `AdminController` | Validation and administrative updates | `users`, `doctors`, `departments`, `audit_events` |
| Admin appointments | `AdminController` | Filters and rescheduling | `appointments`, `appointment_slots`, `audit_events`, `notifications` |
| Analytics/audit | `AdminController` | Aggregate reads and append-only audit pagination | `appointments`, `departments`, `doctors`, `audit_events` |
| Notifications | `NotificationController` | Recipient filtering and read state | `notifications` |

## State and business rules

- Appointment status transitions must prevent invalid status changes.
- Slot reservation is conditional and conflicts must return HTTP 409.
- Cancellation must require patient ownership and confirmed state.
- Rescheduling must reserve a new slot and release the old slot atomically.
- Leave approval/rejection must require pending state and update review fields.
- Conflict resolution must be driven by policy where enabled.
- Prescriptions are immutable; amendments create linked revisions.
- Payments require a unique idempotency key.
- Audit events contain summaries only.

## Error handling

Use a consistent JSON problem format containing `status`, `code`, `message`, and optional `fieldErrors`. Map validation failures to 400, unauthenticated to 401, forbidden role/ownership to 403, missing resources to 404, state conflicts to 409, and unexpected persistence failures to 500.

## Testing and integration

Required verification includes:

1. JUnit/Mockito tests for business workflows.
2. MockMvc or integration tests for every controller.
3. MongoDB replica-set tests where available.
4. Frontend typecheck, tests, and builds.
5. Docker Compose startup and health checks.
6. Playwright workflows for real patient, doctor, and admin interactions.

Frontend REST mode must remain aligned with the existing API contract. It must be enabled only after the backend, MongoDB, and Docker environment are verified.
