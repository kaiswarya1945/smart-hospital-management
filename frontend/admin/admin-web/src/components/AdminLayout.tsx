import React, { useState } from "react";
import { NavLink, useLocation, useNavigate } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  LayoutDashboard,
  Stethoscope,
  Building2,
  CalendarDays,
  CalendarOff,
  BarChart3,
  ShieldCheck,
  Settings,
  CheckCheck
} from "lucide-react";
import { formatUtcDateTime, useShms } from "@shms/api-client";
import { AppShell, Button, EmptyState, Modal, type NavItem } from "@shms/ui";

const NAV_ITEMS: NavItem[] = [
  { to: "/dashboard", label: "Dashboard", icon: <LayoutDashboard size={18} aria-hidden="true" /> },
  { to: "/doctors", label: "Doctors", icon: <Stethoscope size={18} aria-hidden="true" /> },
  { to: "/departments", label: "Departments", icon: <Building2 size={18} aria-hidden="true" /> },
  { to: "/appointments", label: "Appointments", icon: <CalendarDays size={18} aria-hidden="true" /> },
  { to: "/leave", label: "Leave Approvals", icon: <CalendarOff size={18} aria-hidden="true" /> },
  { to: "/analytics", label: "Visit Analytics", icon: <BarChart3 size={18} aria-hidden="true" /> },
  { to: "/audit", label: "Audit Log", icon: <ShieldCheck size={18} aria-hidden="true" /> },
  { to: "/settings", label: "Settings", icon: <Settings size={18} aria-hidden="true" /> }
];

export const AdminLayout: React.FC<{ title: string; headerActions?: React.ReactNode; children: React.ReactNode }> = ({
  title,
  headerActions,
  children
}) => {
  const { api, session, logout } = useShms();
  const navigate = useNavigate();
  const location = useLocation();
  const queryClient = useQueryClient();
  const [notifOpen, setNotifOpen] = useState(false);

  const notificationsQuery = useQuery({
    queryKey: ["notifications"],
    queryFn: () => api.listNotifications(),
    enabled: Boolean(session)
  });

  const markAllMutation = useMutation({
    mutationFn: () => api.markAllNotificationsRead(),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["notifications"] })
  });

  const markOneMutation = useMutation({
    mutationFn: (id: string) => api.markNotificationRead(id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["notifications"] })
  });

  const notifications = notificationsQuery.data ?? [];
  const unreadCount = notifications.filter((n) => !n.readAt).length;

  const handleLogout = async () => {
    await logout();
    navigate("/login");
  };

  return (
    <>
      <AppShell
        portalLabel="Super Admin"
        pageTitle={title}
        navItems={NAV_ITEMS}
        currentPath={location.pathname}
        renderLink={(item, onClick) => (
          <NavLink to={item.to} className="shms-nav-link" onClick={onClick}>
            {item.icon}
            <span>{item.label}</span>
          </NavLink>
        )}
        userName={session?.user.profile.fullName ?? "Admin"}
        userSubtitle={session?.user.email ?? ""}
        unreadNotifications={unreadCount}
        onOpenNotifications={() => setNotifOpen(true)}
        onLogout={handleLogout}
        headerActions={headerActions}
      >
        {children}
      </AppShell>

      <Modal
        open={notifOpen}
        onClose={() => setNotifOpen(false)}
        title="Operational notifications"
        subtitle="Leave requests and administrative alerts"
        footer={
          unreadCount > 0 ? (
            <Button variant="secondary" size="sm" onClick={() => markAllMutation.mutate()}>
              <CheckCheck size={14} aria-hidden="true" /> Mark all as read
            </Button>
          ) : undefined
        }
      >
        {notifications.length === 0 ? (
          <EmptyState title="All caught up" description="No notifications yet." />
        ) : (
          <div className="shms-stack">
            {notifications.map((n) => (
              <div
                key={n.id}
                className="shms-card"
                style={{
                  padding: 14,
                  background: n.readAt ? "var(--color-surface)" : "var(--color-primary-subtle)",
                  borderColor: n.readAt ? "var(--color-border)" : "var(--color-accent)"
                }}
              >
                <div className="shms-between">
                  <strong style={{ fontSize: 14 }}>{n.title}</strong>
                  {!n.readAt && (
                    <Button variant="ghost" size="sm" onClick={() => markOneMutation.mutate(n.id)}>
                      Mark read
                    </Button>
                  )}
                </div>
                <p style={{ fontSize: 13, color: "var(--color-text-secondary)", marginTop: 4 }}>{n.message}</p>
                <p style={{ fontSize: 11, color: "var(--color-text-secondary)", marginTop: 6 }}>{formatUtcDateTime(n.createdAt)}</p>
              </div>
            ))}
          </div>
        )}
      </Modal>
    </>
  );
};
