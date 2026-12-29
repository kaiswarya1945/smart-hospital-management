import React, { useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus } from "lucide-react";
import { createDoctorSchema, formatMoney, type Doctor, useShms } from "@shms/api-client";
import { Alert, Button, Card, DataTable, EmptyState, ErrorState, Input, LoadingState, Modal, Select, StatusBadge, Textarea, useToast } from "@shms/ui";
import { AdminLayout } from "../components/AdminLayout";

type FormInput = z.input<typeof createDoctorSchema>;
type FormValues = z.output<typeof createDoctorSchema>;

export const DoctorsPage: React.FC = () => {
  const { api } = useShms();
  const queryClient = useQueryClient();
  const toast = useToast();
  const [modalOpen, setModalOpen] = useState(false);

  const doctorsQuery = useQuery({ queryKey: ["admin", "doctors"], queryFn: () => api.listDoctors({ includeInactive: true }) });
  const deptsQuery = useQuery({ queryKey: ["admin", "departments"], queryFn: () => api.listDepartments(true) });

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors }
  } = useForm<FormInput, unknown, FormValues>({
    resolver: zodResolver(createDoctorSchema),
    defaultValues: { experienceYears: 5, consultationFeeDollars: 150 }
  });

  const createMutation = useMutation({
    mutationFn: (v: FormValues) =>
      api.createDoctor({
        fullName: v.fullName,
        email: v.email,
        departmentId: v.departmentId,
        speciality: v.speciality,
        qualifications: v.qualifications,
        experienceYears: v.experienceYears,
        licenceRef: v.licenceRef,
        consultationFeeMinor: Math.round(v.consultationFeeDollars * 100),
        currency: "USD",
        bio: v.bio
      }),
    onSuccess: (doc) => {
      queryClient.invalidateQueries({ queryKey: ["admin", "doctors"] });
      toast.push(`Provisioned ${doc.fullName}.`, "success");
      reset();
      setModalOpen(false);
    },
    onError: (err: Error) => toast.push(err.message, "error")
  });

  const toggleMutation = useMutation({
    mutationFn: (doc: Doctor) => api.updateDoctor(doc.id, { active: !doc.active }),
    onSuccess: (doc) => {
      queryClient.invalidateQueries({ queryKey: ["admin", "doctors"] });
      toast.push(
        doc.active
          ? `${doc.fullName} reactivated for bookings.`
          : `${doc.fullName} deactivated. New bookings blocked while historical records remain preserved.`,
        "info"
      );
    },
    onError: (err: Error) => toast.push(err.message, "error")
  });

  return (
    <AdminLayout
      title="Doctor Management"
      headerActions={
        <Button variant="primary" size="sm" onClick={() => setModalOpen(true)}>
          <Plus size={15} aria-hidden="true" /> Add doctor
        </Button>
      }
    >
      <Alert tone="info">
        Deactivating a doctor prevents new patient bookings while preserving all historical appointments and prescriptions.
      </Alert>

      {doctorsQuery.isLoading ? (
        <LoadingState label="Loading doctors…" />
      ) : doctorsQuery.error ? (
        <ErrorState message={(doctorsQuery.error as Error).message} onRetry={() => doctorsQuery.refetch()} />
      ) : (
        <Card style={{ padding: 0, overflow: "hidden" }}>
          <DataTable
            caption="Hospital doctors"
            rows={doctorsQuery.data ?? []}
            rowKey={(d) => d.id}
            empty={<div style={{ padding: 20 }}><EmptyState title="No doctors provisioned" description="Add your first doctor profile." /></div>}
            columns={[
              {
                key: "name",
                header: "Doctor",
                render: (d) => (
                  <div>
                    <strong>{d.fullName}</strong>
                    <div className="shms-hint">{d.email}</div>
                  </div>
                )
              },
              {
                key: "dept",
                header: "Department & Speciality",
                render: (d) => (
                  <div>
                    <div>{d.departmentName}</div>
                    <div className="shms-hint">{d.speciality}</div>
                  </div>
                )
              },
              { key: "licence", header: "Licence", render: (d) => <code>{d.licenceRef}</code> },
              { key: "fee", header: "Fee", render: (d) => formatMoney(d.consultationFeeMinor, d.currency) },
              { key: "status", header: "Status", render: (d) => <StatusBadge status={d.active ? "ACTIVE" : "DISABLED"} /> },
              {
                key: "actions",
                header: "Action",
                align: "right",
                render: (d) => (
                  <Button
                    variant={d.active ? "secondary" : "teal"}
                    size="sm"
                    loading={toggleMutation.isPending}
                    onClick={() => toggleMutation.mutate(d)}
                  >
                    {d.active ? "Deactivate" : "Reactivate"}
                  </Button>
                )
              }
            ]}
          />
        </Card>
      )}

      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title="Provision new doctor"
        subtitle="Creates a DOCTOR user account and bookable profile"
        size="lg"
      >
        <form onSubmit={handleSubmit((v) => createMutation.mutate(v))} className="shms-stack" noValidate>
          <div className="shms-grid shms-grid--2">
            <Input label="Full name" required placeholder="Dr. Jordan Lee" error={errors.fullName?.message} {...register("fullName")} />
            <Input label="Email" type="email" required placeholder="jordan.lee@carepoint.example" error={errors.email?.message} {...register("email")} />
            <Select
              label="Department"
              required
              placeholder="Choose department"
              error={errors.departmentId?.message}
              options={(deptsQuery.data ?? []).filter((d) => d.active).map((d) => ({ value: d.id, label: d.name }))}
              {...register("departmentId")}
            />
            <Input label="Speciality" required placeholder="Internal Medicine" error={errors.speciality?.message} {...register("speciality")} />
            <Input label="Qualifications" required placeholder="MD, FACP" error={errors.qualifications?.message} {...register("qualifications")} />
            <Input label="Licence ref" required placeholder="MED-INT-5001" error={errors.licenceRef?.message} {...register("licenceRef")} />
            <Input label="Experience (years)" type="number" error={errors.experienceYears?.message} {...register("experienceYears")} />
            <Input label="Consultation fee (USD)" type="number" step="1" error={errors.consultationFeeDollars?.message} {...register("consultationFeeDollars")} />
          </div>
          <Textarea label="Bio" required placeholder="Clinical background and focus areas…" error={errors.bio?.message} {...register("bio")} />
          <div className="shms-modal__footer" style={{ paddingBottom: 0 }}>
            <Button type="button" variant="secondary" onClick={() => setModalOpen(false)}>Cancel</Button>
            <Button type="submit" variant="primary" loading={createMutation.isPending}>Create doctor</Button>
          </div>
        </form>
      </Modal>
    </AdminLayout>
  );
};
