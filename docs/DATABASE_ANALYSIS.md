# MongoDB Database Analysis

## Source of truth

The database source of truth is `infra/mongo-init/02-collections-and-validators.js`, supported by:

- `01-init-replica-set.js`
- `03-indexes.js`
- `04-seed-data.js`
- `README.md`
- `validate-schema.mjs`

The system uses MongoDB 7.0, database `smart_hospital`, replica set `rs0`, strict JSON Schema validation, and UTC BSON dates.

## Collections

| Collection | Key fields | Required/important constraints |
|---|---|---|
| `users` | `_id`, `email`, `passwordHash`, `role`, `status`, `profile`, timestamps | Unique normalized email; roles and status enums; no password hashes in public DTOs |
| `departments` | `_id`, `name`, `slug`, `description`, `headDoctorId`, `active` | Unique slug; active/name index |
| `doctors` | `_id`, `userId`, `departmentId`, `speciality`, `licenceRef`, fee/currency | Unique user and licence; active department/speciality indexes |
| `treatments` | `_id`, `name`, `departmentId`, description, duration, price/currency | 15-240 minute duration; minor-unit integer price |
| `availability_rules` | `_id`, `doctorId`, weekday, local times, timezone, slot duration | Weekday 0-6; 15-120 minute slots |
| `availability_exceptions` | `_id`, `doctorId`, `startAt`, `endAt`, reason | Doctor/date compound index |
| `appointment_slots` | `_id`, `doctorId`, `startAt`, `endAt`, `state`, `appointmentId` | Unique doctor/start instant; available/reserved/blocked state |
| `appointments` | `_id`, patient/doctor/department/slot, instants, status, reason | State enum; reschedule history embedded; versioned |
| `leave_requests` | `_id`, doctor, date range, days, status, reason, review fields | Status state machine; doctor/status/date indexes |
| `leave_policies` | `_id`, scope, doctor, allowance, period, conflict rule | Annual or quarterly; versioned |
| `prescriptions` | `_id`, appointment/patient/doctor, medications, instructions | Immutable; unique appointment/revision; amendments insert revisions |
| `invoices` | `_id`, patient, appointment, description, amount/currency/status | Due/paid/void state |
| `payments` | `_id`, invoice, patient, providerRef, method/status, amount/currency | Unique provider reference; sandbox methods |
| `audit_events` | `_id`, actor, role, action, entity, timestamp, summary | Append-only; no clinical or credential data |
| `notifications` | `_id`, recipient, type, title, message, timestamps | Recipient/date indexes and unread index |

## Relationships

- `users.role=DOCTOR` is linked to `doctors.userId`.
- `doctors.departmentId` references `departments._id`.
- `treatments.departmentId` references `departments._id`.
- `availability_rules.doctorId` and `availability_exceptions.doctorId` reference `doctors._id`.
- `appointments.patientId` and `appointments.doctorId` reference `users._id` and `doctors._id`.
- `appointments.slotId` references `appointment_slots._id`.
- `prescriptions.appointmentId`, `prescriptions.patientId`, and `prescriptions.doctorId` reference the corresponding records.
- `invoices.appointmentId/patientId` and `payments.invoiceId/patientId` form the billing graph.
- `notifications.recipientId` references a user.

## Money and timestamps

Money is stored in integer minor units. `consultationFeeMinor`, `priceMinor`, `amountMinor`, and `currency` must remain consistent. Appointment instants and operational timestamps are UTC BSON `Date` values. Leave `startDate` and `endDate` are dates.

## Concurrency and transactions

The replica set enables multi-document transactions. Appointment booking must atomically:

1. Confirm the doctor and slot.
2. Conditional-update `AVAILABLE -> RESERVED`.
3. Insert the appointment.
4. Update the slot with `appointmentId`.
5. Insert the consultation invoice.
6. Insert audit and notification records.

Rescheduling must update the old slot, reserve the target slot, append reschedule history, and keep appointment state consistent. Cancellation must restore the slot and cancel the appointment. These operations require optimistic/version checks or conditional updates as appropriate.

Payment checkout must enforce patient ownership, invoice state, and a unique idempotency/provider reference.

## Seed data

The seed script creates synthetic departments, doctors, patients, availability rules, exceptions, slots, and operational records. Seed credentials are placeholder hashes and are not real passwords; backend startup must replace them with environment-controlled development credentials before seeded accounts can authenticate.
