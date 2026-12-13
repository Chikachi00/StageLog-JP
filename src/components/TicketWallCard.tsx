import { Edit3, Image as ImageIcon } from "lucide-react";
import { useTranslation } from "react-i18next";
import type { EventRecord } from "../types/event";
import { formatDate, formatEventTimeLabel } from "../utils/dateUtils";

interface TicketWallCardProps {
  event: EventRecord;
  onEdit: (event: EventRecord) => void;
}

const getToday = () => new Date().toISOString().slice(0, 10);

export function TicketWallCard({ event, onEdit }: TicketWallCardProps) {
  const { t } = useTranslation();
  const isUpcoming = event.date > getToday();
  const location = [event.venueName, event.city].filter(Boolean).join(" · ");
  const timeLabel = formatEventTimeLabel(event.doorsOpenTime, event.startTime, {
    doors: t("eventTime.doors"),
    start: t("eventTime.start"),
  });
  const temperature =
    typeof event.weather?.temperature === "number" ? `${event.weather.temperature.toFixed(1)}°C` : "";

  const handleEdit = () => onEdit(event);
  const transitionName = `ticket-${event.id.replace(/[^a-zA-Z0-9_-]/g, "")}`;

  return (
    <article
      aria-label={event.title}
      className={`ticket-wall-card ticket-wall-card--v2 ${isUpcoming ? "ticket-wall-card--upcoming" : "ticket-wall-card--completed"}`}
      role="button"
      style={{ viewTransitionName: transitionName }}
      tabIndex={0}
      onClick={handleEdit}
      onKeyDown={(keyboardEvent) => {
        if (keyboardEvent.key === "Enter" || keyboardEvent.key === " ") {
          keyboardEvent.preventDefault();
          handleEdit();
        }
      }}
    >
      <div className="ticket-wall-v2__top">
        <span className="ticket-wall-v2__date tabular-nums">{formatDate(event.date)}</span>
        <div className="ticket-wall-v2__right">
          {event.imageUrl ? (
            <span className="ticket-v2__photo-dot" title={t("eventForm.image")}>
              <ImageIcon size={12} aria-hidden="true" />
            </span>
          ) : null}
          <span className={`ticket-wall-v2__status ${isUpcoming ? "is-upcoming" : ""}`}>
            {isUpcoming ? t("timeline.upcoming") : t("timeline.completed")}
          </span>
        </div>
      </div>

      <h3 className="ticket-wall-v2__title">{event.title}</h3>
      <p className="ticket-wall-v2__artist">{event.artist}</p>
      <p className="ticket-wall-v2__venue">{location || t("common.noData")}</p>

      <div className="ticket-wall-v2__footer">
        <div className="ticket-wall-v2__meta tabular-nums">
          {timeLabel ? <span>{timeLabel}</span> : null}
          {temperature ? <span>{temperature}</span> : null}
        </div>
        <button
          aria-label={t("events.editTicketStub")}
          className="ticket-v2__icon-btn"
          type="button"
          onClick={(mouseEvent) => {
            mouseEvent.stopPropagation();
            handleEdit();
          }}
        >
          <Edit3 size={14} aria-hidden="true" />
        </button>
      </div>
    </article>
  );
}
