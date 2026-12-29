import React, { useEffect } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { leavePolicySchema, useShms } from "@shms/api-client";
import { Alert, Button, Card, CardHeader, ErrorState, Input, LoadingState, Select, useToast } from "@shms/ui";
import { AdminLayout } from "../components/AdminLayout";

type FormInput = z.input<typeof leavePolicySchema>;
type FormValues = z.output<typeof leavePolicySchema>;

export const SettingsPage: React.FC = () => {
  const { api } = useShms();
  const queryClient = useQueryClient();
  const toast = useToast();

  const query = useQuery({ queryKey: ["admin", "leave-policy"], queryFn: () => api.getLeavePolicy() });
  const { register, handleSubmit, reset, formState: { errors } } = useForm<FormInput, unknown, FormValues>({
    resolver: zodResolver(leavePolicySchema)
  });

  useEffect(() => {
    if (query.data) {
      reset({
        allowanceDays: query.data.allowanceDays,
        period: query.data.period,
        requireConflictResolution: query.data.requireConflictResolution,
        maxConsecutiveDays: query.data.maxConsecutiveDays
      });
    }
  }, [query.data, reset]);

  const mutation = useMutation({
    mutationFn: (values: FormValues) => api.updateLeavePolicy(values),
    onSuccess: (updated) => {
      queryClient.invalidateQueries({ queryKey: ["admin"] });
      toast.push(`Leave policy updated to version ${updated.version}.`, "success");
    },
    onError: (err: Error) => toast.push(err.message, "error")
  });

  return (
    <AdminLayout title="Policy Settings">
      {query.isLoading ? (
        <LoadingState label="Loading policy configuration…" />
      ) : query.error ? (
        <ErrorState message={(query.error as Error).message} onRetry={() => query.refetch()} />
      ) : (
        <Card style={{ maxWidth: 680 }}>
          <CardHeader
            title="Doctor leave policy"
            subtitle={`Active policy version: v${query.data?.version ?? 1}`}
          />
          <form onSubmit={handleSubmit((v) => mutation.mutate(v))} className="shms-stack" noValidate>
            <div className="shms-grid shms-grid--2">
              <Input label="Allowance days" type="number" required error={errors.allowanceDays?.message} {...register("allowanceDays")} />
              <Select
                label="Reset period"
                options={[
                  { value: "ANNUAL", label: "Annual" },
                  { value: "QUARTERLY", label: "Quarterly" }
                ]}
                {...register("period")}
              />
              <Input
                label="Max consecutive days per request"
                type="number"
                required
                error={errors.maxConsecutiveDays?.message}
                {...register("maxConsecutiveDays")}
              />
            </div>

            <label style={{ display: "flex", alignItems: "center", gap: 10, fontSize: 14, fontWeight: 500 }}>
              <input type="checkbox" {...register("requireConflictResolution")} />
              Require resolving affected confirmed appointments before approving leave
            </label>

            <Alert tone="info">
              Updating policy increments the version number. Leave decisions record which policy version was enforced.
            </Alert>

            <div className="shms-row" style={{ justifyContent: "flex-end" }}>
              <Button type="submit" variant="primary" loading={mutation.isPending}>
                Save policy
              </Button>
            </div>
          </form>
        </Card>
      )}
    </AdminLayout>
  );
};
