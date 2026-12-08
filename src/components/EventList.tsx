import { LayoutGrid, Sparkles, Ticket } from "lucide-react";
import { useState } from "react";
import { flushSync } from "react-dom";
import { useTranslation } from "react-i18next";
import type { EventRecord } from "../types/event";
import type { CustomVenue } from "../types/venue";
import { getSeatMapByVenueId } from "../utils/seatMapUtils";
import { TicketCard } from "./TicketCard";
import { TicketWall } from "./TicketWall";

interface EventListProps {
  events: EventRecord[];
  customVenues?: CustomVenue[];
  isCompletelyEmpty: boolean;
  fetchingWeatherId: string | null;
  weatherErrors: Record<string, string>;
  onEdit: (event: EventRecord) => void;
  onDuplicate?: (event: EventRecord) => void;
  onDelete: (id: string) => void;
  onFetchWeather: (event: EventRecord) => void;
  onLoadSampleData: () => void;
  onViewVenueMap?: (venueId: string) => void;
}

export function EventList({
  events,
  customVenues = [],
  isCompletelyEmpty,
  fetchingWeatherId,
  weatherErrors,
  onEdit,
  onDuplicate,
  onDelete,
  onFetchWeather,
  onLoadSampleData,
  onViewVenueMap,
}: EventListProps) {
  const { t } = useTranslation();
  const [viewMode, setViewMode] = useState<"cards" | "wall">("cards");

  const handleViewModeChange = (nextMode: "cards" | "wall") => {
    if (nextMode === viewMode) {
      return;
    }

    const prefersReducedMotion =
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    const doc = document as Document & {
      startViewTransition?: (callback: () => void) => unknown;
    };

    if (!prefersReducedMotion && typeof doc.startViewTransition === "function") {
      doc.startViewTransition(() => {
        flushSync(() => {
          setViewMode(nextMode);
        });
      });
      return;
    }

    setViewMode(nextMode);
  };

  if (events.length === 0) {
    return (
      <section className="empty-state">
        <Sparkles size={28} aria-hidden="true" />
        <h2>{isCompletelyEmpty ? t("empty.startArchive") : t("empty.noMatchingEvents")}</h2>
        <p>
          {isCompletelyEmpty
            ? t("empty.startArchiveDescription")
            : t("empty.noMatchingDescription")}
        </p>
        {isCompletelyEmpty ? (
          <button className="primary-button" type="button" onClick={onLoadSampleData}>
            <Sparkles size={17} aria-hidden="true" />
            {t("empty.loadSample")}
          </button>
        ) : null}
      </section>
    );
  }

  return (
    <>
      <section className="event-view-toolbar" aria-label={t("events.viewMode")}>
        <div className="event-view-toggle" role="group">
          <button
            className={`event-view-toggle__button ${viewMode === "cards" ? "event-view-toggle__button--active" : ""}`}
            type="button"
            aria-pressed={viewMode === "cards"}
            onClick={() => handleViewModeChange("cards")}
          >
            <LayoutGrid size={16} aria-hidden="true" />
            {t("events.detailedCards")}
          </button>
          <button
            className={`event-view-toggle__button ${viewMode === "wall" ? "event-view-toggle__button--active" : ""}`}
            type="button"
            aria-pressed={viewMode === "wall"}
            onClick={() => handleViewModeChange("wall")}
          >
            <Ticket size={16} aria-hidden="true" />
            {t("events.ticketWall")}
          </button>
        </div>
      </section>

      {viewMode === "wall" ? (
        <TicketWall events={events} onEdit={onEdit} />
      ) : (
        <section className="ticket-grid" aria-label={t("events.savedRecords")}>
          {events.map((event) => (
            <TicketCard
              event={event}
              customVenues={customVenues}
              hasSeatMap={Boolean(getSeatMapByVenueId(event.venueId))}
              isFetchingWeather={fetchingWeatherId === event.id}
              key={event.id}
              weatherError={weatherErrors[event.id]}
              onDelete={onDelete}
              onDuplicate={onDuplicate}
              onEdit={onEdit}
              onFetchWeather={onFetchWeather}
              onViewVenueMap={onViewVenueMap}
            />
          ))}
        </section>
      )}
    </>
  );
}
