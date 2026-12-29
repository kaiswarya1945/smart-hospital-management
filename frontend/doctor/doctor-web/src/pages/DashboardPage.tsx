import React from "react";
import { Link } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { CalendarDays, CalendarOff, CheckCircle2, FileText } from "lucide-react";
import { formatUtcDateTime, useShms } from "@shms/api-client";
import { Button, Card, CardHeader, EmptyState, ErrorState, LoadingState, StatCard, StatusBadge } from "@shms/ui";
import { DoctorLayout } from "../components/DoctorLayout";

export const DashboardPage: React.FC = () => {
  const { api, session } = useShms();

  const apptsQuery = useQuery({
    queryKey: ["doctor", "appointments"],
    queryFn: () => api.listDoctorAppointments(),
    refetchInterval: 15_000
  });
  const rxQuery = useQuery({ queryKey: ["doctor", "prescriptions"], queryFn: () => api.listDoctorPrescriptions() });
  const leaveQuery = useQuery({ queryKey: ["doctor", "leave"], queryFn: () => api.listDoctorLeave() });

  const isLoading = apptsQuery.isLoading || rxQuery.isLoading || leaveQuery.isLoading;
  const error = apptsQuery.error || rxQuery.error || leaveQuery.error;

  const appointments = apptsQuery.data ?? [];
  const confirmed = appointments.filter((a) => a.status === "CONFIRMED");
  const completed = appointments.filter((a) => a.status === "COMPLETED");

  return (
    <DoctorLayout
      title={`Welcome, ${session?.user.profile.fullName ?? "Doctor"}`}
      headerActions={
        <Link to="/prescriptions/new">
          <Button variant="primary" size="sm">Issue prescription</Button>
        </Link>
      }
    >
      {isLoading ? (
        <LoadingState label="Loading clinical dashboard…" />
      ) : error ? (
        <ErrorState message={(error as Error).message} onRetry={() => { apptsQuery.refetch(); rxQuery.refetch(); leaveQuery.refetch(); }} />
      ) : (
        <>
          <div className="shms-grid shms-grid--4">
            <StatCard label="Upcoming visits" value={confirmed.length} delta="Confirmed appointments" icon={<CalendarDays size={18} />} />
            <StatCard label="Completed visits" value={completed.length} delta="Assigned history" icon={<CheckCircle2 size={18} />} />
            <StatCard label="Prescriptions issued" value={(rxQuery.data ?? []).length} delta="Includes revisions" icon={<FileText size={18} />} />
            <StatCard
              label="Leave remaining"
              value={`${leaveQuery.data?.remainingDays ?? 0}d`}
              delta={`Of ${leaveQuery.data?.allowanceDays ?? 0} days allowance`}
              icon={<CalendarOff size={18} />}
            />
          </div>

          <div className="shms-grid shms-grid--2">
            <Card>
              <CardHeader
                title="Assigned upcoming schedule"
                subtitle="Click an appointment to view notes, history, or prescribe"
                action={<Link to="/appointments" style={{ fontSize: 13 }}>View all</Link>}
              />
              {confirmed.length === 0 ? (
                <EmptyState title="No confirmed appointments" description="Upcoming patient bookings assigned to you appear here." />
              ) : (
                <div className="shms-stack">
                  {confirmed.slice(0, 5).map((a) => (
                    <div key={a.id} className="shms-card shms-card--muted" style={{ padding: 14 }}>
                      <div className="shms-between">
                        <div>
                          <div style={{ fontWeight: 600 }}>{a.patientName}</div>
                          <div style={{ fontSize: 12, color: "var(--color-text-secondary)" }}>{a.reason}</div>
                          <div style={{ fontSize: 12, fontWeight: 600, color: "var(--color-primary-hover)", marginTop: 4 }}>
                            {formatUtcDateTime(a.startAt)}
                          </div>
                        </div>
                        <div className="shms-row">
                          <StatusBadge status={a.status} />
                          <Link to={`/appointments/${a.id}`}>
                            <Button variant="secondary" size="sm">Open</Button>
                          </Link>
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </Card>

            <Card>
              <CardHeader
                title="Leave requests"
                subtitle="Status of your submitted time-off requests"
                action={<Link to="/leave" style={{ fontSize: 13 }}>Manage leave</Link>}
              />
              {(leaveQuery.data?.requests ?? []).length === 0 ? (
                <EmptyState title="No leave requests" description="Submit time off from the Leave Requests page." />
              ) : (
                <div className="shms-stack">
                  {(leaveQuery.data?.requests ?? []).slice(0, 4).map((lr) => (
                    <div key={lr.id} className="shms-card shms-card--muted" style={{ padding: 14 }}>
                      <div className="shms-between">
                        <div>
                          <div style={{ fontWeight: 600 }}>{lr.daysRequested} day(s)</div>
                          <div style={{ fontSize: 12, color: "var(--color-text-secondary)" }}>{lr.reason}</div>
                        </div>
                        <StatusBadge status={lr.status} />
                      </div>
                      {lr.affectedAppointmentCount !== undefined && lr.affectedAppointmentCount > 0 && lr.status === "PENDING" && (
                        <p style={{ fontSize: 12, color: "var(--color-warning)", marginTop: 6, fontWeight: 500 }}>
                          {lr.affectedAppointmentCount} confirmed appointment(s) overlap this window.
                        </p>
                      )}
                    </div>
                  ))}
                </div>
              )}
            </Card>
          </div>
        </>
      )}
    </DoctorLayout>
  );
};
