import React, { createContext, useCallback, useContext, useMemo, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { createDemoApiClient } from "./demo/demoAdapter";
import { createRestApiClient } from "./http/restClient";
import type { AuthSession, Role, ShmsApiClient } from "./types";

interface AuthContextValue {
  api: ShmsApiClient;
  session: AuthSession | null;
  role: Role;
  login: (email: string, password: string) => Promise<AuthSession>;
  registerPatient: (input: { fullName: string; email: string; password: string; phone?: string }) => Promise<AuthSession>;
  logout: () => Promise<void>;
  refreshSessionUser: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export const ShmsProvider: React.FC<{
  role: Role;
  mode?: "demo" | "rest";
  baseUrl?: string;
  clientOverride?: ShmsApiClient;
  children: React.ReactNode;
}> = ({ role, mode = "rest", baseUrl = "http://localhost:8081/api/v1", clientOverride, children }) => {
  const queryClient = useQueryClient();
  const api = useMemo<ShmsApiClient>(
    () => clientOverride ?? (mode === "rest" ? createRestApiClient(baseUrl) : createDemoApiClient()),
    [clientOverride, mode, baseUrl]
  );
  const [session, setSession] = useState<AuthSession | null>(() => api.getSession());

  const login = useCallback(
    async (email: string, password: string) => {
      const next = await api.login(email, password, role);
      setSession(next);
      queryClient.clear();
      return next;
    },
    [api, queryClient, role]
  );

  const registerPatient = useCallback(
    async (input: { fullName: string; email: string; password: string; phone?: string }) => {
      const next = await api.registerPatient(input);
      setSession(next);
      queryClient.clear();
      return next;
    },
    [api, queryClient]
  );

  const logout = useCallback(async () => {
    await api.logout();
    setSession(null);
    // Clear sensitive cached medical/operational records on logout
    queryClient.clear();
  }, [api, queryClient]);

  const refreshSessionUser = useCallback(() => {
    const current = api.getSession();
    setSession(current ? { ...current } : null);
  }, [api]);

  const value = useMemo(
    () => ({ api, session, role, login, registerPatient, logout, refreshSessionUser }),
    [api, session, role, login, registerPatient, logout, refreshSessionUser]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
};

export function useShms() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useShms must be used within ShmsProvider");
  return ctx;
}
