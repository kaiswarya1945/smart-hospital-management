import { ApiError, type AuthSession, type Role, type ShmsApiClient } from "../types";

const SESSION_STORAGE_KEY = "shms.auth-session";
const LEGACY_USER_STORAGE_KEY = "user";

interface StoredSession {
  accessToken: string;
  expiresAt: string;
  doctorId?: string;
  user: {
    id: string;
    email: string;
    role: Role;
    fullName: string;
  };
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function isStoredSession(value: unknown): value is StoredSession {
  if (!isRecord(value) || !isRecord(value.user)) return false;
  const user = value.user;
  return (
    typeof value.accessToken === "string" &&
    typeof value.expiresAt === "string" &&
    (value.doctorId === undefined || typeof value.doctorId === "string") &&
    typeof user.id === "string" &&
    typeof user.email === "string" &&
    (user.role === "PATIENT" || user.role === "DOCTOR" || user.role === "SUPER_ADMIN") &&
    typeof user.fullName === "string"
  );
}

function readStoredSession(): AuthSession | null {
  if (typeof window === "undefined") return null;
  const raw = window.sessionStorage.getItem(SESSION_STORAGE_KEY);
  if (!raw) return null;

  let value: unknown;
  try {
    value = JSON.parse(raw);
  } catch (error) {
    if (!(error instanceof SyntaxError)) throw error;
    window.sessionStorage.removeItem(SESSION_STORAGE_KEY);
    return null;
  }

  if (!isStoredSession(value) || !Number.isFinite(Date.parse(value.expiresAt)) || Date.parse(value.expiresAt) <= Date.now()) {
    window.sessionStorage.removeItem(SESSION_STORAGE_KEY);
    return null;
  }

  return {
    accessToken: value.accessToken,
    expiresAt: value.expiresAt,
    doctorId: value.doctorId,
    user: {
      id: value.user.id,
      email: value.user.email,
      role: value.user.role,
      status: "ACTIVE",
      profile: {
        fullName: value.user.fullName,
        phone: null,
        dateOfBirth: null,
        gender: null,
        bloodGroup: null,
        allergies: [],
        emergencyContact: null,
        address: null
      },
      createdAt: "",
      updatedAt: ""
    }
  };
}

/**
 * Typed REST client implementing the /api/v1 contract from docs/spec.md section 11.
 * Used when VITE_API_MODE=rest against the shared Spring Boot API.
 * Keeps auth tokens in tab-scoped session storage without persisting medical records.
 */
export function createRestApiClient(baseUrl: string): ShmsApiClient {
  if (typeof window !== "undefined") {
    window.localStorage.removeItem(LEGACY_USER_STORAGE_KEY);
  }
  let session: AuthSession | null = readStoredSession();
  const cleanBase = baseUrl.replace(/\/+$/, "");

  function updateSession(next: AuthSession | null) {
    session = next;
    if (typeof window === "undefined") return;
    if (!next) {
      window.sessionStorage.removeItem(SESSION_STORAGE_KEY);
      return;
    }
    window.sessionStorage.setItem(
      SESSION_STORAGE_KEY,
      JSON.stringify({
        accessToken: next.accessToken,
        expiresAt: next.expiresAt,
        doctorId: next.doctorId,
        user: {
          id: next.user.id,
          email: next.user.email,
          role: next.user.role,
          fullName: next.user.profile.fullName
        }
      } satisfies StoredSession)
    );
  }

  async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
    const headers: Record<string, string> = {
      "Content-Type": "application/json",
      ...((init.headers as Record<string, string>) || {})
    };
    if (session?.accessToken) {
      headers.Authorization = `Bearer ${session.accessToken}`;
    }

    const res = await fetch(`${cleanBase}${path}`, {
      ...init,
      headers,
      credentials: "include"
    });

    if (res.status === 204) return undefined as T;

    const text = await res.text();
    const data = text ? JSON.parse(text) : null;
    if (!res.ok) {
      throw new ApiError(res.status, data?.message || `Request failed (${res.status})`, data?.code || "HTTP_ERROR");
    }
    return data as T;
  }

  return {
    mode: "rest",
    async login(email, password, expectedRole: Role) {
      const result = await request<AuthSession>("/auth/login", {
        method: "POST",
        body: JSON.stringify({ email, password, expectedRole })
      });
      if (result.user.role !== expectedRole) {
        throw new ApiError(403, `Please sign in using the ${result.user.role} portal.`, "WRONG_PORTAL");
      }
      updateSession(result);
      return result;
    },
    async registerPatient(input) {
      const result = await request<AuthSession>("/auth/register", {
        method: "POST",
        body: JSON.stringify(input)
      });
      updateSession(result);
      return result;
    },
    async logout() {
      try {
        await request<void>("/auth/logout", { method: "POST" });
      } finally {
        updateSession(null);
      }
    },
    getSession: () => session,
    clearSession: () => {
      updateSession(null);
    },

    getMyProfile: () => request("/patients/me"),
    updateMyProfile: (patch) => request("/patients/me", { method: "PATCH", body: JSON.stringify(patch) }),

    listDepartments: (includeInactive) => request(`/departments${includeInactive ? "?includeInactive=true" : ""}`),
    listTreatments: (departmentId) => request(`/treatments${departmentId ? `?departmentId=${encodeURIComponent(departmentId)}` : ""}`),
    listDoctors: (filters) => {
      const qs = new URLSearchParams();
      if (filters?.search) qs.set("search", filters.search);
      if (filters?.departmentId) qs.set("departmentId", filters.departmentId);
      if (filters?.includeInactive) qs.set("includeInactive", "true");
      const s = qs.toString();
      return request(`/doctors${s ? `?${s}` : ""}`);
    },
    getDoctor: (doctorId) => request(`/doctors/${encodeURIComponent(doctorId)}`),
    listDoctorSlots: (doctorId, dateIso) =>
      request(`/doctors/${encodeURIComponent(doctorId)}/slots${dateIso ? `?date=${encodeURIComponent(dateIso)}` : ""}`),

    bookAppointment: (input) => request("/appointments", { method: "POST", body: JSON.stringify(input) }),
    listMyAppointments: () => request("/appointments/me"),
    cancelMyAppointment: (id) => request(`/appointments/${encodeURIComponent(id)}/cancel`, { method: "POST" }),
    listMyPrescriptions: () => request("/prescriptions/me"),
    listMyInvoices: () => request("/billing/me"),
    listMyPayments: () => request("/billing/me/payments"),
    payInvoiceSandbox: (input) =>
      request(`/billing/${encodeURIComponent(input.invoiceId)}/checkout`, {
        method: "POST",
        body: JSON.stringify({ method: input.method, idempotencyKey: input.idempotencyKey })
      }),

    listDoctorAppointments: () => request("/doctor/appointments"),
    getDoctorAppointment: (id) => request(`/doctor/appointments/${encodeURIComponent(id)}`),
    updateAppointmentStatus: (id, status, clinicalNotes) =>
      request(`/doctor/appointments/${encodeURIComponent(id)}/status`, {
        method: "PATCH",
        body: JSON.stringify({ status, clinicalNotes })
      }),
    getPatientHistory: (patientId) => request(`/doctor/patients/${encodeURIComponent(patientId)}/history`),
    listDoctorPrescriptions: () => request("/doctor/prescriptions"),
    issuePrescription: (input) => request("/prescriptions", { method: "POST", body: JSON.stringify(input) }),
    getDoctorAvailability: () => request("/doctor/availability"),
    saveDoctorAvailability: (rules) => request("/doctor/availability", { method: "PUT", body: JSON.stringify({ rules }) }),
    addAvailabilityException: (input) => request("/doctor/availability/exceptions", { method: "POST", body: JSON.stringify(input) }),
    removeAvailabilityException: (id) => request(`/doctor/availability/exceptions/${encodeURIComponent(id)}`, { method: "DELETE" }),
    listDoctorLeave: () => request("/doctor/leave"),
    submitLeaveRequest: (input) => request("/doctor/leave", { method: "POST", body: JSON.stringify(input) }),
    cancelLeaveRequest: (id) => request(`/doctor/leave/${encodeURIComponent(id)}/cancel`, { method: "POST" }),

    createDoctor: (input) => request("/admin/doctors", { method: "POST", body: JSON.stringify(input) }),
    updateDoctor: (id, patch) => request(`/admin/doctors/${encodeURIComponent(id)}`, { method: "PATCH", body: JSON.stringify(patch) }),
    createDepartment: (input) => request("/admin/departments", { method: "POST", body: JSON.stringify(input) }),
    updateDepartment: (id, patch) => request(`/admin/departments/${encodeURIComponent(id)}`, { method: "PATCH", body: JSON.stringify(patch) }),
    listAllAppointments: (filters) => {
      const qs = new URLSearchParams();
      if (filters?.status) qs.set("status", filters.status);
      if (filters?.departmentId) qs.set("departmentId", filters.departmentId);
      if (filters?.doctorId) qs.set("doctorId", filters.doctorId);
      const s = qs.toString();
      return request(`/admin/appointments${s ? `?${s}` : ""}`);
    },
    rescheduleAppointment: (input) =>
      request(`/admin/appointments/${encodeURIComponent(input.appointmentId)}/reschedule`, {
        method: "POST",
        body: JSON.stringify({ newSlotId: input.newSlotId, reason: input.reason })
      }),
    listAllLeave: (status) => request(`/admin/leave${status ? `?status=${encodeURIComponent(status)}` : ""}`),
    decideLeave: (input) =>
      request(`/admin/leave/${encodeURIComponent(input.leaveId)}/decision`, {
        method: "POST",
        body: JSON.stringify({ decision: input.decision, reason: input.reason })
      }),
    getVisitAnalytics: (filters) => {
      const qs = new URLSearchParams();
      if (filters?.fromDate) qs.set("fromDate", filters.fromDate);
      if (filters?.toDate) qs.set("toDate", filters.toDate);
      if (filters?.departmentId) qs.set("departmentId", filters.departmentId);
      if (filters?.doctorId) qs.set("doctorId", filters.doctorId);
      const s = qs.toString();
      return request(`/admin/analytics/visits${s ? `?${s}` : ""}`);
    },
    listAuditEvents: (page = 0, size = 20) => request(`/admin/audit?page=${page}&size=${size}`),
    getLeavePolicy: () => request("/admin/settings/leave-policy"),
    updateLeavePolicy: (patch) => request("/admin/settings/leave-policy", { method: "PUT", body: JSON.stringify(patch) }),

    listNotifications: () => request("/notifications"),
    markNotificationRead: (id) => request(`/notifications/${encodeURIComponent(id)}/read`, { method: "POST" }),
    markAllNotificationsRead: () => request("/notifications/read-all", { method: "POST" })
  };
}
