import { afterEach, describe, expect, it, vi } from "vitest";
import { createRestApiClient } from "../http/restClient";
import type { AuthSession } from "../types";

const SESSION_STORAGE_KEY = "shms.auth-session";

function createSessionStorage() {
  const values = new Map<string, string>();
  return {
    getItem: (key: string) => values.get(key) ?? null,
    setItem: (key: string, value: string) => values.set(key, value),
    removeItem: (key: string) => values.delete(key)
  };
}

function createLocalStorage() {
  const values = new Map<string, string>();
  return {
    getItem: (key: string) => values.get(key) ?? null,
    setItem: (key: string, value: string) => values.set(key, value),
    removeItem: (key: string) => values.delete(key)
  };
}

describe("REST authentication session", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("restores an unexpired session after reload without persisting medical profile fields", async () => {
    const sessionStorage = createSessionStorage();
    vi.stubGlobal("window", { localStorage: createLocalStorage(), sessionStorage });
    const response: AuthSession = {
      accessToken: "test-token",
      expiresAt: new Date(Date.now() + 60_000).toISOString(),
      user: {
        id: "usr_patient",
        email: "patient@example.com",
        role: "PATIENT",
        status: "ACTIVE",
        profile: {
          fullName: "Test Patient",
          phone: "555-0100",
          dateOfBirth: "1990-01-01",
          gender: "OTHER",
          bloodGroup: "O+",
          allergies: ["peanuts"],
          emergencyContact: null,
          address: "123 Example Street"
        },
        createdAt: "2026-01-01T00:00:00.000Z",
        updatedAt: "2026-01-01T00:00:00.000Z"
      }
    };
    vi.stubGlobal("fetch", vi.fn(() => Promise.resolve(
      new Response(JSON.stringify(response), { status: 200, headers: { "Content-Type": "application/json" } })
    )));

    const client = createRestApiClient("http://localhost:8081/api/v1");
    await client.login("patient@example.com", "password", "PATIENT");

    const persisted = sessionStorage.getItem(SESSION_STORAGE_KEY);
    expect(persisted).not.toContain("allergies");
    expect(persisted).not.toContain("address");

    const reloadedClient = createRestApiClient("http://localhost:8081/api/v1");
    expect(reloadedClient.getSession()).toMatchObject({
      accessToken: "test-token",
      user: { email: "patient@example.com", profile: { fullName: "Test Patient", allergies: [] } }
    });

    await reloadedClient.logout();
    expect(sessionStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });

  it("discards expired saved sessions", () => {
    const sessionStorage = createSessionStorage();
    sessionStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify({
      accessToken: "expired-token",
      expiresAt: "2020-01-01T00:00:00.000Z",
      user: { id: "usr_patient", email: "patient@example.com", role: "PATIENT", fullName: "Test Patient" }
    }));
    vi.stubGlobal("window", { localStorage: createLocalStorage(), sessionStorage });

    const client = createRestApiClient("http://localhost:8081/api/v1");

    expect(client.getSession()).toBeNull();
    expect(sessionStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });

  it("removes the legacy user profile from local storage without clearing other app data", () => {
    const localStorage = createLocalStorage();
    const sessionStorage = createSessionStorage();
    localStorage.setItem("user", JSON.stringify({ email: "patient@example.com", name: "Test Patient" }));
    localStorage.setItem("theme", "dark");
    vi.stubGlobal("window", { localStorage, sessionStorage });

    createRestApiClient("http://localhost:8081/api/v1");

    expect(localStorage.getItem("user")).toBeNull();
    expect(localStorage.getItem("theme")).toBe("dark");
  });
});
