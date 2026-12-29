import React, { useState } from "react";
import { Link } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { formatUtcDateTime, useShms } from "@shms/api-client";
import { Button, Card, DataTable, EmptyState, ErrorState, LoadingState, StatusBadge, Tabs } from "@shms/ui";
import { DoctorLayout } from "../components/DoctorLayout";

export const AppointmentsPage: React.FC = () => {
  const { api } = useShms();
  const [tab, setTab] = useState("confirmed");

  const query = useQuery({
    queryKey: ["doctor", "appointments"],
    queryFn: () => api.listDoctorAppointments(),
    refetchInterval: 15_000
  });
  const all = query.data ?? [];
  const filtered =
    tab === "all"
      ? all
      : tab === "confirmed"
      ? all.filter((a) => a.status === "CONFIRMED")
      : all.filter((a) => a.status !== "CONFIRMED");

  return (
    <DoctorLayout title="Assigned Appointments">
      <Tabs
        value={tab}
        onChange={setTab}
        ariaLabel="Filter appointments"
        items={[
          { value: "confirmed", label: "Upcoming", count: all.filter((a) => a.status === "CONFIRMED").length },
          { value: "past", label: "Past / Closed", count: all.filter((a) => a.status !== "CONFIRMED").length },
          { value: "all", label: "All", count: all.length }
        ]}
      />

      {query.isLoading ? (
        <LoadingState label="Loading appointments…" />
      ) : query.error ? (
        <ErrorState message={(query.error as Error).message} onRetry={() => query.refetch()} />
      ) : (
        <Card style={{ padding: 0, overflow: "hidden" }}>
          <DataTable
            caption="Assigned appointments"
            rows={filtered}
            rowKey={(a) => a.id}
            empty={<div style={{ padding: 20 }}><EmptyState title="No appointments found" description="Try another filter tab." /></div>}
            columns={[
              { key: "date", header: "Date & Time (UTC)", render: (a) => <strong>{formatUtcDateTime(a.startAt)}</strong> },
              { key: "patient", header: "Patient", render: (a) => a.patientName },
              { key: "reason", header: "Reason", render: (a) => a.reason },
              { key: "status", header: "Status", render: (a) => <StatusBadge status={a.status} /> },
              {
                key: "actions",
                header: "Actions",
                align: "right",
                render: (a) => (
                  <div className="shms-row" style={{ justifyContent: "flex-end" }}>
                    <Link to={`/patients/${a.patientId}/history`}>
                      <Button variant="ghost" size="sm">History</Button>
                    </Link>
                    <Link to={`/appointments/${a.id}`}>
                      <Button variant="secondary" size="sm">Open</Button>
                    </Link>
                  </div>
                )
              }
            ]}
          />
        </Card>
      )}
    </DoctorLayout>
  );
};
