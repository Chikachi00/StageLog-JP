import { BarChart3, CalendarDays, MapPinned, ReceiptText, Ticket } from "lucide-react";
import type { LucideIcon } from "lucide-react";
import { useTranslation } from "react-i18next";
import type { AppView } from "./Header";

const mobileNavItems: Array<{
  id: string;
  targetView: AppView;
  matchViews: AppView[];
  labelKey: string;
  icon: LucideIcon;
}> = [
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

interface MobileBottomNavProps {
  activeView: AppView;
  onNavigate: (view: AppView) => void;
}

export function MobileBottomNav({ activeView, onNavigate }: MobileBottomNavProps) {
  const { t } = useTranslation();

  return (
    <nav className="mobile-bottom-nav" aria-label={t("mobile.bottomNavigation")}>
      {mobileNavItems.map((item) => {
        const Icon = item.icon;
        const isActive = item.matchViews.includes(activeView);

        return (
          <button
            className={isActive ? "is-active" : undefined}
            key={item.id}
            type="button"
            aria-current={isActive ? "page" : undefined}
            onClick={() => onNavigate(item.targetView)}
          >
            <Icon size={18} aria-hidden="true" />
            <span>{t(item.labelKey)}</span>
          </button>
        );
      })}
    </nav>
  );
}
