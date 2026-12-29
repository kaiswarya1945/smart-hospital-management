import React, { useState } from "react";
import { Menu, LogOut, Bell, X } from "lucide-react";
import { BrandMark } from "./BrandMark";
import { Button } from "./Button";

export interface NavItem {
  to: string;
  label: string;
  icon: React.ReactNode;
}

export interface AppShellProps {
  portalLabel: string;
  pageTitle: string;
  navItems: NavItem[];
  currentPath: string;
  renderLink: (item: NavItem, onClick: () => void) => React.ReactNode;
  userName: string;
  userSubtitle: string;
  unreadNotifications?: number;
  onOpenNotifications?: () => void;
  onLogout: () => void;
  headerActions?: React.ReactNode;
  children: React.ReactNode;
}

function getInitials(name: string) {
  return name
    .replace(/^Dr\.\s+/i, "")
    .split(" ")
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0]?.toUpperCase() ?? "")
    .join("");
}

export const AppShell: React.FC<AppShellProps> = ({
  portalLabel,
  pageTitle,
  navItems,
  renderLink,
  userName,
  userSubtitle,
  unreadNotifications = 0,
  onOpenNotifications,
  onLogout,
  headerActions,
  children
}) => {
  const [sidebarOpen, setSidebarOpen] = useState(false);

  return (
    <div className="shms-shell">
      <aside className={`shms-sidebar ${sidebarOpen ? "shms-sidebar--open" : ""}`} aria-label="Portal navigation">
        <div className="shms-between" style={{ flexWrap: "nowrap" }}>
          <BrandMark portalLabel={portalLabel} />
          <Button
            variant="ghost"
            size="sm"
            className="shms-menu-toggle"
            aria-label="Close navigation menu"
            onClick={() => setSidebarOpen(false)}
          >
            <X size={18} />
          </Button>
        </div>

        <nav className="shms-nav">
          {navItems.map((item) => (
            <React.Fragment key={item.to}>{renderLink(item, () => setSidebarOpen(false))}</React.Fragment>
          ))}
        </nav>

        <div className="shms-sidebar-footer">
          <div className="shms-user-chip">
            <div className="shms-avatar" aria-hidden="true">{getInitials(userName)}</div>
            <div style={{ minWidth: 0, flex: 1 }}>
              <div style={{ fontSize: 13, fontWeight: 600, whiteSpace: "nowrap", overflow: "hidden", textOverflow: "ellipsis" }}>
                {userName}
              </div>
              <div style={{ fontSize: 12, color: "var(--color-text-secondary)", whiteSpace: "nowrap", overflow: "hidden", textOverflow: "ellipsis" }}>
                {userSubtitle}
              </div>
            </div>
          </div>
          <Button variant="secondary" size="sm" fullWidth onClick={onLogout}>
            <LogOut size={14} aria-hidden="true" /> Sign out
          </Button>
        </div>
      </aside>

      <div className="shms-shell__main">
        <header className="shms-topbar">
          <div className="shms-topbar__left">
            <Button
              variant="ghost"
              size="sm"
              className="shms-menu-toggle"
              aria-label="Open navigation menu"
              onClick={() => setSidebarOpen(true)}
            >
              <Menu size={20} />
            </Button>
            <h1 className="shms-topbar__title">{pageTitle}</h1>
          </div>

          <div className="shms-topbar__right">
            {onOpenNotifications && (
              <Button variant="ghost" size="sm" onClick={onOpenNotifications} aria-label={`Notifications (${unreadNotifications} unread)`}>
                <Bell size={18} aria-hidden="true" />
                {unreadNotifications > 0 && (
                  <span
                    style={{
                      background: "var(--color-danger)",
                      color: "#FFFFFF",
                      fontSize: 11,
                      fontWeight: 700,
                      borderRadius: "999px",
                      padding: "1px 6px"
                    }}
                  >
                    {unreadNotifications}
                  </span>
                )}
              </Button>
            )}
            {headerActions}
          </div>
        </header>

        <main className="shms-content">{children}</main>
      </div>
    </div>
  );
};
