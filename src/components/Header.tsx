import {
  BarChart3,
  CalendarDays,
  Cloud,
  HardDrive,
  MapPinned,
  Plus,
  ReceiptText,
  SlidersHorizontal,
  Ticket,
} from "lucide-react";
import type { LucideIcon } from "lucide-react";
import { useEffect, useLayoutEffect, useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import type { BackupImportMode, BackupImportResult, StageLogBackup } from "../types/backup";
import type { EventRecord } from "../types/event";
import type { UserProfile } from "../types/profile";
import type { AppTheme } from "../types/theme";
import type { TicketApplication } from "../types/ticket";
import type { CustomVenue } from "../types/venue";
import { useUserSettings } from "../context/UserSettingsContext";
import { MobileMenuDrawer } from "./MobileMenuDrawer";

export type AppView =
  | "events"
  | "calendar"
  | "timeline"
  | "footprint"
  | "venues"
  | "statistics"
  | "analytics"
  | "tickets"
  | "add";

interface HeaderProps {
  activeView: AppView;
  totalEvents: number;
  theme: AppTheme;
  isCloudMode?: boolean;
  isSyncing?: boolean;
  hasSyncError?: boolean;
  localEventCount?: number;
  localTicketCount?: number;
  events: EventRecord[];
  ticketApplications: TicketApplication[];
  customVenues?: CustomVenue[];
  profile?: UserProfile | null;
  language?: string;
  userEmail?: string;
  isImportingLocalEvents?: boolean;
  isImportingLocalTickets?: boolean;
  onNavigate: (view: AppView) => void;
  onThemeChange: (theme: AppTheme) => void;
  onImportLocalEvents?: () => void | Promise<void>;
  onImportLocalTickets?: () => void | Promise<void>;
  onImportBackup: (backup: StageLogBackup, importMode: BackupImportMode) => Promise<BackupImportResult>;
}

interface PrimaryNavItem {
  id: string;
  targetView: AppView;
  matchViews: AppView[];
  labelKey: string;
  icon: LucideIcon;
}

const primaryNavItems: PrimaryNavItem[] = [
  { id: "events", targetView: "events", matchViews: ["events"], labelKey: "nav.events", icon: Ticket },
  {
    id: "calendar",
    targetView: "calendar",
    matchViews: ["calendar", "timeline"],
    labelKey: "nav.calendar",
    icon: CalendarDays,
  },
  {
    id: "explore",
    targetView: "footprint",
    matchViews: ["footprint", "venues"],
    labelKey: "nav.explore",
    icon: MapPinned,
  },
  { id: "tickets", targetView: "tickets", matchViews: ["tickets"], labelKey: "nav.tickets", icon: ReceiptText },
  {
    id: "insights",
    targetView: "statistics",
    matchViews: ["statistics", "analytics"],
    labelKey: "nav.insights",
    icon: BarChart3,
  },
];

export function Header({
  activeView,
  totalEvents,
  theme,
  isCloudMode,
  isSyncing,
  hasSyncError,
  localEventCount,
  localTicketCount,
  events,
  ticketApplications,
  customVenues = [],
  profile,
  language,
  userEmail,
  isImportingLocalEvents,
  isImportingLocalTickets,
  onNavigate,
  onThemeChange,
  onImportLocalEvents,
  onImportLocalTickets,
  onImportBackup,
}: HeaderProps) {
  const { t } = useTranslation();
  const { avatarUrl } = useUserSettings();
  const [isDrawerOpen, setIsDrawerOpen] = useState(false);
  const drawerTriggerRef = useRef<HTMLButtonElement | null>(null);
  const navRef = useRef<HTMLElement | null>(null);
  const navButtonRefs = useRef<Record<string, HTMLButtonElement | null>>({});
  const [pillStyle, setPillStyle] = useState<{ left: number; width: number; visible: boolean }>({
    left: 0,
    width: 0,
    visible: false,
  });

  const activeNavItem = primaryNavItems.find((item) => item.matchViews.includes(activeView));
  const activeNavId = activeNavItem?.id ?? null;

  const measureNavPill = () => {
    const navEl = navRef.current;
    if (!navEl || !activeNavId) {
      setPillStyle((prev) => (prev.visible ? { ...prev, visible: false } : prev));
      return;
    }

    const activeBtn = navButtonRefs.current[activeNavId];
    if (!activeBtn) {
      return;
    }

    const navRect = navEl.getBoundingClientRect();
    const btnRect = activeBtn.getBoundingClientRect();
    setPillStyle({
      left: btnRect.left - navRect.left,
      width: btnRect.width,
      visible: btnRect.width > 0,
    });
  };

  useLayoutEffect(() => {
    measureNavPill();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [activeNavId, language]);

  useEffect(() => {
    const handleResize = () => measureNavPill();
    window.addEventListener("resize", handleResize);
    return () => window.removeEventListener("resize", handleResize);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [activeNavId]);

  const currentViewLabel =
    activeView === "add"
      ? t("nav.add")
      : activeView === "timeline"
        ? t("nav.timeline")
        : activeView === "venues"
          ? t("nav.venues")
          : activeView === "analytics"
            ? t("nav.analytics")
            : t(activeNavItem?.labelKey ?? "nav.events");

  const openDrawer = (trigger: HTMLButtonElement | null) => {
    drawerTriggerRef.current = trigger;
    setIsDrawerOpen(true);
  };

  const closeDrawer = () => {
    setIsDrawerOpen(false);
    requestAnimationFrame(() => {
      drawerTriggerRef.current?.focus();
    });
  };

  return (
    <header className="site-header">
      <button
        className="site-header__brand site-header__brand-button"
        type="button"
        onClick={() => onNavigate("events")}
        aria-label="StageLog JP"
      >
        <span className="brand-mark" aria-hidden="true">
          SL
        </span>
        <div className="site-header__brand-copy">
          <h1>StageLog JP</h1>
          <p>{t("app.subtitle", { count: totalEvents })}</p>
        </div>
      </button>

      <div className="mobile-header-current">
        <span>{currentViewLabel}</span>
      </div>

      <div className="mobile-header-actions">
        <button
          className={`mobile-glass-icon-btn mobile-glass-icon-btn--accent ${activeView === "add" ? "is-active" : ""}`}
          type="button"
          aria-label={t("nav.add")}
          onClick={() => onNavigate("add")}
        >
          <Plus size={18} aria-hidden="true" />
        </button>
        <button
          className="mobile-glass-icon-btn"
          type="button"
          aria-expanded={isDrawerOpen}
          aria-label={t("nav.settings")}
          onClick={(event) => openDrawer(event.currentTarget)}
        >
          {avatarUrl ? (
            <img src={avatarUrl} alt="Avatar" className="header-avatar-thumb header-avatar-thumb--mobile" />
          ) : (
            <SlidersHorizontal size={16} aria-hidden="true" />
          )}
        </button>
      </div>

      <nav className="site-nav desktop-header-content" ref={navRef} aria-label="Primary navigation">
        {pillStyle.visible ? (
          <span
            className="site-nav__indicator"
            aria-hidden="true"
            style={{
              transform: `translate3d(${pillStyle.left}px, 0, 0)`,
              width: `${pillStyle.width}px`,
            }}
          />
        ) : null}
        {primaryNavItems.map((item) => {
          const Icon = item.icon;
          const isActive = activeNavId === item.id;

          return (
            <button
              ref={(el) => {
                navButtonRefs.current[item.id] = el;
              }}
              className={isActive ? "is-active" : undefined}
              key={item.id}
              type="button"
              aria-current={isActive ? "page" : undefined}
              onClick={() => onNavigate(item.targetView)}
            >
              <Icon size={16} aria-hidden="true" />
              <span>{t(item.labelKey)}</span>
            </button>
          );
        })}
      </nav>

      <div className="header-controls desktop-header-content">
        <button
          className={`header-add-cta ${activeView === "add" ? "is-active" : ""}`}
          type="button"
          onClick={() => onNavigate("add")}
        >
          <Plus size={16} aria-hidden="true" />
          <span>{t("nav.add")}</span>
        </button>

        <button
          className={`header-settings-pill ${hasSyncError ? "has-error" : ""}`}
          type="button"
          aria-expanded={isDrawerOpen}
          aria-label={t("nav.settings")}
          onClick={(event) => openDrawer(event.currentTarget)}
        >
          <span
            className={`sync-status-dot ${
              hasSyncError
                ? "sync-status-dot--error"
                : isSyncing
                  ? "sync-status-dot--syncing"
                  : isCloudMode
                    ? "sync-status-dot--cloud"
                    : "sync-status-dot--local"
            }`}
            aria-hidden="true"
          />
          {avatarUrl ? (
            <img src={avatarUrl} alt="Avatar" className="header-avatar-thumb" />
          ) : isCloudMode ? (
            <Cloud size={15} aria-hidden="true" />
          ) : (
            <HardDrive size={15} aria-hidden="true" />
          )}
          <span className="header-settings-pill__label">
            {isCloudMode ? t("auth.cloudMode") : t("auth.localMode")}
          </span>
          <SlidersHorizontal size={14} aria-hidden="true" className="header-settings-pill__icon" />
        </button>
      </div>

      <MobileMenuDrawer
        customVenues={customVenues}
        events={events}
        isCloudMode={isCloudMode}
        isImportingLocalEvents={isImportingLocalEvents}
        isImportingLocalTickets={isImportingLocalTickets}
        isOpen={isDrawerOpen}
        localEventCount={localEventCount}
        localTicketCount={localTicketCount}
        mode={isCloudMode ? "cloud" : "local"}
        profile={profile}
        settings={{ language, theme }}
        theme={theme}
        ticketApplications={ticketApplications}
        totalEvents={totalEvents}
        userEmail={userEmail}
        onClose={closeDrawer}
        onImportBackup={onImportBackup}
        onImportLocalEvents={onImportLocalEvents}
        onImportLocalTickets={onImportLocalTickets}
        onNavigate={onNavigate}
        onThemeChange={onThemeChange}
      />
    </header>
  );
}
