import React from "react";
import ReactDOM from "react-dom/client";
import { BrowserRouter } from "react-router-dom";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { ShmsProvider } from "@shms/api-client";
import { ToastProvider } from "@shms/ui";
import "@shms/ui/styles/tokens.css";
import "@shms/ui/styles/base.css";
import "./styles/app.css";
import { App } from "./App";

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      staleTime: 15_000
    }
  }
});

const apiMode = import.meta.env.VITE_API_MODE === "demo" ? "demo" : "rest";
const apiBaseUrl = import.meta.env.VITE_API_BASE_URL || "http://localhost:8081/api/v1";

ReactDOM.createRoot(document.getElementById("root")!).render(
  <React.StrictMode>
    <QueryClientProvider client={queryClient}>
      <ShmsProvider role="PATIENT" mode={apiMode} baseUrl={apiBaseUrl}>
        <ToastProvider>
          <BrowserRouter>
            <App />
          </BrowserRouter>
        </ToastProvider>
      </ShmsProvider>
    </QueryClientProvider>
  </React.StrictMode>
);
