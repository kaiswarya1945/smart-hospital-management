# Frontend Analysis

## Architecture

The repository contains three Vite/React portals plus shared workspace packages:

- Patient portal: `frontend/patient/patient-web`
- Doctor portal: `frontend/doctor/doctor-web`
- Admin portal: `frontend/admin/admin-web`
- Shared API contract: `packages/api-client`
- Shared UI: `packages/ui`
- Shared TypeScript/ESLint configuration: `packages/config`

Each portal uses React Router, TanStack Query, the shared `ShmsProvider`, and a shared typed `ShmsApiClient`. The API client supports demo and REST modes. REST mode uses `VITE_API_BASE_URL` and keeps the access token in memory only.

## Shared API behavior

The frontend sends JWT authentication as `Authorization: Bearer <token>`. Login supplies `expectedRole` so the client rejects a user who signs into the wrong portal. Logout clears the in-memory session and TanStack Query cache. The REST client also sends `credentials: "include"` and converts non-2xx JSON responses to `ApiError(status, message, code)`.

Role values are `PATIENT`, `DOCTOR`, and `SUPER_ADMIN`. Protected routes are role-gated in React, but backend authorization must independently enforce the same restrictions.

## Patient portal

Protected routes: `/dashboard`, `/doctors`, `/doctors/:id`, `/treatments`, `/appointments/new`, `/appointments`, `/prescriptions`, `/billing`, and `/profile`.

- Landing, login, and registration are public.
- Registration creates a patient session.
- Dashboard combines appointments, prescriptions, and invoices.
- Doctor directory supports text search and department filtering.
- Doctor detail loads doctor information and available slots.
- Treatments can be filtered by department.
- Appointment booking requires doctor, slot, optional treatment, and reason.
- Appointment cancellation is available for patient-owned confirmed appointments.
- Prescriptions are read-only in the patient portal.
- Billing lists invoices and payments and supports sandbox checkout with an idempotency key.
- Profile updates patient profile fields.
- Layout loads, marks one, and clears all notifications.

## Doctor portal

Protected routes: `/dashboard`, `/appointments`, `/appointments/:id`, `/patients/:id/history`, `/prescriptions/new`, `/availability`, `/leave`, and `/profile`.

- Dashboard loads assigned appointments, prescriptions, and leave summaries.
- Appointment detail updates status and clinical notes.
- Patient history combines patient account, appointments, and prescriptions.
- Prescription creation requires a completed or relevant appointment and supports medication arrays and amendment links.
- Availability rules and exceptions can be read, replaced, created, and deleted.
- Leave requests can be submitted and cancelled.
- Profile updates only supported profile fields.
- Layout loads and manages notifications.

## Admin portal

Protected routes: `/dashboard`, `/doctors`, `/departments`, `/appointments`, `/leave`, `/analytics`, `/audit`, and `/settings`.

- Dashboard combines doctor, department, leave, and visit analytics summaries.
- Doctors and departments can be created and toggled/updated.
- Admin appointments can be filtered and rescheduled.
- Leave requests can be approved or rejected.
- Analytics support date, department, and doctor filters.
- Audit events support paginated listing.
- Leave policy supports global settings updates.
- Layout loads and manages notifications.

## Feature-to-API mapping

| Feature | Frontend location | API method | HTTP endpoint |
|---|---|---|---|
| Patient registration | RegisterPage | `registerPatient` | `POST /api/v1/auth/register` |
| Portal login | LoginPage | `login` | `POST /api/v1/auth/login` |
| Logout | Layout/logout controls | `logout` | `POST /api/v1/auth/logout` |
| My profile | ProfilePage | `getMyProfile`, `updateMyProfile` | `GET/PATCH /api/v1/patients/me` |
| Departments | Doctors/Treatments/Admin pages | `listDepartments` | `GET /api/v1/departments` |
| Treatments | TreatmentsPage/BookingPage | `listTreatments` | `GET /api/v1/treatments` |
| Doctors | Doctors/Admin pages | `listDoctors`, `getDoctor` | `GET /api/v1/doctors`, `GET /api/v1/doctors/:id` |
| Doctor slots | Doctor detail/Booking/Admin reschedule | `listDoctorSlots` | `GET /api/v1/doctors/:id/slots` |
| Appointment booking | BookAppointmentPage | `bookAppointment` | `POST /api/v1/appointments` |
| My appointments | Appointments/Dashboard | `listMyAppointments`, `cancelMyAppointment` | `GET /api/v1/appointments/me`, `POST /api/v1/appointments/:id/cancel` |
| Patient prescriptions | PrescriptionsPage | `listMyPrescriptions` | `GET /api/v1/prescriptions/me` |
| Billing | BillingPage | `listMyInvoices`, `listMyPayments`, `payInvoiceSandbox` | `GET /api/v1/billing/me`, `GET /api/v1/billing/me/payments`, `POST /api/v1/billing/:invoiceId/checkout` |
| Doctor appointment queue/detail | Doctor pages | `listDoctorAppointments`, `getDoctorAppointment`, `updateAppointmentStatus` | `GET /api/v1/doctor/appointments`, `GET/PATCH /api/v1/doctor/appointments/:id[/status]` |
| Patient history | PatientHistoryPage | `getPatientHistory` | `GET /api/v1/doctor/patients/:patientId/history` |
| Doctor prescriptions | PrescriptionEditorPage | `listDoctorPrescriptions`, `issuePrescription` | `GET /api/v1/doctor/prescriptions`, `POST /api/v1/prescriptions` |
| Availability | AvailabilityPage | `getDoctorAvailability`, `saveDoctorAvailability`, `add/removeAvailabilityException` | `GET/PUT /api/v1/doctor/availability`, `POST/DELETE /api/v1/doctor/availability[/exceptions/:id]` |
| Leave | Doctor/Admin leave pages | `listDoctorLeave`, `submit/cancelLeave`, `listAllLeave`, `decideLeave` | `/api/v1/doctor/leave...`, `/api/v1/admin/leave...` |
| Doctor administration | Admin DoctorsPage | `createDoctor`, `updateDoctor` | `POST/PATCH /api/v1/admin/doctors[/id]` |
| Department administration | Admin DepartmentsPage | `createDepartment`, `updateDepartment` | `POST/PATCH /api/v1/admin/departments[/id]` |
| Admin appointment rescheduling | AppointmentsPage | `listAllAppointments`, `rescheduleAppointment` | `GET /api/v1/admin/appointments`, `POST /api/v1/admin/appointments/:id/reschedule` |
| Analytics | AnalyticsPage | `getVisitAnalytics` | `GET /api/v1/admin/analytics/visits` |
| Audit | AuditPage | `listAuditEvents` | `GET /api/v1/admin/audit` |
| Leave policy | SettingsPage | `getLeavePolicy`, `updateLeavePolicy` | `GET/PUT /api/v1/admin/settings/leave-policy` |
| Notifications | All layouts | `listNotifications`, `markNotificationRead`, `markAllNotificationsRead` | `GET /api/v1/notifications`, `POST /api/v1/notifications/:id/read`, `POST /api/v1/notifications/read-all` |

## UI states and missing behavior

The portals implement loading, empty, error, mutation, and disabled-button patterns through React Query and toast/layout components. The demo adapter currently provides local behavior and must not be used as an integration substitute. Session expiration, backend errors, and role mismatch should remain visible rather than silently falling back to demo data.

## Integration findings

- REST mode is the default; set `VITE_API_MODE=demo` only for isolated in-memory UI development.
- The REST client does not persist tokens in local storage.
- The frontend expects MongoDB `_id` values mapped to public `id` fields.
- The frontend expects UTC ISO strings for timestamps and integer minor units for money.
- The frontend's `allergiesText` profile field must map to the MongoDB `profile.allergies` array.
