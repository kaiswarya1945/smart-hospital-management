import React, { useState } from "react";
import { useSearchParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus, Trash2, FileLock2 } from "lucide-react";
import { formatUtcDateTime, type MedicationItem, useShms } from "@shms/api-client";
import { Alert, Button, Card, CardHeader, EmptyState, Input, Select, Textarea, useToast } from "@shms/ui";
import { DoctorLayout } from "../components/DoctorLayout";

const emptyMed = (): MedicationItem => ({
  name: "",
  dosage: "",
  route: "Oral",
  frequency: "",
  durationDays: 7,
  notes: null
});

export const PrescriptionEditorPage: React.FC = () => {
  const { api } = useShms();
  const queryClient = useQueryClient();
  const toast = useToast();
  const [params] = useSearchParams();

  const [appointmentId, setAppointmentId] = useState(params.get("appointmentId") ?? "");
  const [medications, setMedications] = useState<MedicationItem[]>([emptyMed()]);
  const [instructions, setInstructions] = useState("");
  const [amendmentReason, setAmendmentReason] = useState("");
  const [error, setError] = useState<string | null>(null);

  const apptsQuery = useQuery({ queryKey: ["doctor", "appointments"], queryFn: () => api.listDoctorAppointments() });
  const rxQuery = useQuery({ queryKey: ["doctor", "prescriptions"], queryFn: () => api.listDoctorPrescriptions() });

  const existingForAppt = (rxQuery.data ?? []).filter((r) => r.appointmentId === appointmentId);
  const isAmendment = existingForAppt.length > 0;

  const issueMutation = useMutation({
    mutationFn: () =>
      api.issuePrescription({
        appointmentId,
        medications,
        instructions,
        parentPrescriptionId: existingForAppt[0]?.id ?? null,
        amendmentReason: isAmendment ? amendmentReason : null
      }),
    onSuccess: (rx) => {
      queryClient.invalidateQueries({ queryKey: ["doctor", "prescriptions"] });
      queryClient.invalidateQueries({ queryKey: ["notifications"] });
      toast.push(`Prescription revision ${rx.revision} issued as immutable record.`, "success");
      setMedications([emptyMed()]);
      setInstructions("");
      setAmendmentReason("");
      setError(null);
    },
    onError: (err: Error) => setError(err.message)
  });

  const updateMed = (index: number, patch: Partial<MedicationItem>) => {
    setMedications((prev) => prev.map((m, i) => (i === index ? { ...m, ...patch } : m)));
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!appointmentId) return setError("Select an assigned appointment.");
    if (medications.some((m) => !m.name.trim() || !m.dosage.trim() || !m.frequency.trim())) {
      return setError("Complete medication name, dosage, and frequency for every entry.");
    }
    if (instructions.trim().length < 5) return setError("Enter clear patient instructions.");
    if (isAmendment && amendmentReason.trim().length < 4) {
      return setError("An existing prescription already exists for this appointment. Provide an amendment reason to create a new revision.");
    }
    issueMutation.mutate();
  };

  return (
    <DoctorLayout title="Prescriptions">
      <div className="shms-grid shms-grid--2" style={{ alignItems: "start" }}>
        <Card>
          <CardHeader
            title={isAmendment ? "Create audited amendment" : "Issue prescription"}
            subtitle="Issued prescriptions are immutable; updates create a linked revision"
          />
          <form onSubmit={handleSubmit} className="shms-stack" noValidate>
            {error && <Alert tone="danger">{error}</Alert>}

            <Select
              label="Assigned appointment"
              required
              placeholder="Choose appointment"
              value={appointmentId}
              onChange={(e) => setAppointmentId(e.target.value)}
              options={(apptsQuery.data ?? []).map((a) => ({
                value: a.id,
                label: `${a.patientName} — ${formatUtcDateTime(a.startAt)} (${a.status})`
              }))}
            />

            <div className="shms-stack">
              <div className="shms-between">
                <span className="shms-label">Medications</span>
                <Button type="button" variant="secondary" size="sm" onClick={() => setMedications((p) => [...p, emptyMed()])}>
                  <Plus size={14} aria-hidden="true" /> Add medication
                </Button>
              </div>
              {medications.map((m, idx) => (
                <div key={idx} className="shms-card shms-card--muted" style={{ padding: 14 }}>
                  <div className="shms-between" style={{ marginBottom: 8 }}>
                    <strong style={{ fontSize: 13 }}>Medication #{idx + 1}</strong>
                    {medications.length > 1 && (
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        aria-label={`Remove medication ${idx + 1}`}
                        onClick={() => setMedications((p) => p.filter((_, i) => i !== idx))}
                      >
                        <Trash2 size={14} />
                      </Button>
                    )}
                  </div>
                  <div className="shms-grid shms-grid--2">
                    <Input label="Name" required placeholder="Example medication" value={m.name} onChange={(e) => updateMed(idx, { name: e.target.value })} />
                    <Input label="Dosage" required placeholder="As prescribed" value={m.dosage} onChange={(e) => updateMed(idx, { dosage: e.target.value })} />
                    <Input label="Frequency" required placeholder="Once daily" value={m.frequency} onChange={(e) => updateMed(idx, { frequency: e.target.value })} />
                    <Input
                      label="Duration (days)"
                      type="number"
                      min={1}
                      max={365}
                      value={String(m.durationDays)}
                      onChange={(e) => updateMed(idx, { durationDays: Number(e.target.value) || 1 })}
                    />
                  </div>
                </div>
              ))}
            </div>

            <Textarea
              label="Patient instructions"
              required
              placeholder="Follow clinician guidance and schedule follow-up if symptoms persist."
              value={instructions}
              onChange={(e) => setInstructions(e.target.value)}
            />

            {isAmendment && (
              <Input
                label="Amendment reason"
                required
                placeholder="Explain why a new revision is being issued"
                value={amendmentReason}
                onChange={(e) => setAmendmentReason(e.target.value)}
              />
            )}

            <Button type="submit" variant="primary" size="lg" loading={issueMutation.isPending}>
              <FileLock2 size={16} aria-hidden="true" />
              {isAmendment ? "Issue amended revision" : "Issue prescription"}
            </Button>
          </form>
        </Card>

        <Card>
          <CardHeader title="Recently issued prescriptions" subtitle="Read-only historical revisions" />
          {(rxQuery.data ?? []).length === 0 ? (
            <EmptyState title="No prescriptions yet" description="Issued prescriptions appear here." />
          ) : (
            <div className="shms-stack">
              {(rxQuery.data ?? []).map((rx) => (
                <div key={rx.id} className="shms-card shms-card--muted" style={{ padding: 14 }}>
                  <div className="shms-between">
                    <div>
                      <strong>{rx.patientName}</strong>
                      <div className="shms-hint">{formatUtcDateTime(rx.issuedAt)} · Appt {rx.appointmentId}</div>
                    </div>
                    <span className="shms-badge shms-badge--teal">Rev {rx.revision}</span>
                  </div>
                  {rx.amendmentReason && (
                    <div style={{ fontSize: 12, color: "var(--color-warning)", marginTop: 4 }}>
                      Amendment: {rx.amendmentReason}
                    </div>
                  )}
                  <ul style={{ margin: "8px 0 0", paddingLeft: 18, fontSize: 13 }}>
                    {rx.medications.map((m, i) => (
                      <li key={i}>{m.name} — {m.dosage}, {m.frequency} ({m.durationDays}d)</li>
                    ))}
                  </ul>
                  <p style={{ fontSize: 12, color: "var(--color-text-secondary)", marginTop: 6 }}>{rx.instructions}</p>
                </div>
              ))}
            </div>
          )}
        </Card>
      </div>
    </DoctorLayout>
  );
};
