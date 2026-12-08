import { CalendarPlus, CloudSun, Copy, Image as ImageIcon, Pencil, Trash2 } from "lucide-react";
import { useTranslation } from "react-i18next";
import { venues } from "../data/venues";
import type { EventRecord } from "../types/event";
import type { CustomVenue } from "../types/venue";
import { downloadEventIcs } from "../utils/calendarExport";
import { formatDate, formatEventTimeLabel } from "../utils/dateUtils";
import { isCustomVenueId, resolveVenueCoordinates } from "../utils/venueSearchUtils";
import { weatherCodeToKey } from "../utils/weatherUtils";

interface TicketCardProps {
  event: EventRecord;
  customVenues?: CustomVenue[];
  isFetchingWeather: boolean;
  weatherError?: string;
  hasSeatMap?: boolean;
  onEdit: (event: EventRecord) => void;
  onDuplicate?: (event: EventRecord) => void;
  onDelete: (id: string) => void;
  onFetchWeather: (event: EventRecord) => void;
  onViewVenueMap?: (venueId: string) => void;
}

const compactSeat = (event: EventRecord) => {
  const seat = event.seat ?? {};
  const parts = [
    seat.gate ? `Gate ${seat.gate}` : "",
    seat.level,
    seat.block ? `Block ${seat.block}` : "",
    seat.row ? `Row ${seat.row}` : "",
    seat.number ? `Seat ${seat.number}` : "",
  ].filter(Boolean);

  return parts.length > 0 ? parts.join(" / ") : "Seat not recorded";
};

export function TicketCard({
  event,
  customVenues = [],
  isFetchingWeather,
  weatherError,
  onEdit,
  onDuplicate,
  onDelete,
  onFetchWeather,
}: TicketCardProps) {
  const { t } = useTranslation();
  const seat = event.seat ?? {};
  const notesPreview =
    event.notes.length > 96 ? `${event.notes.slice(0, 96).trim()}…` : event.notes;
  const seatParts = [
    seat.gate ? t("seat.gatePrefix", { value: seat.gate }) : "",
    seat.level,
    seat.block ? t("seat.blockPrefix", { value: seat.block }) : "",
    seat.row ? t("seat.rowPrefix", { value: seat.row }) : "",
    seat.number ? t("seat.seatPrefix", { value: seat.number }) : "",
  ].filter(Boolean);
  const seatLabel = seatParts.length > 0 ? seatParts.join(" / ") : t("seat.notRecorded");
  const resolvedCoordinates = resolveVenueCoordinates({
    ...event,
    venues,
    customVenues,
  });
  const customVenueLacksCoordinates =
    (event.isCustomVenue || isCustomVenueId(event.venueId)) && !resolvedCoordinates;
  const timeLabel = formatEventTimeLabel(event.doorsOpenTime, event.startTime, {
    doors: t("eventTime.doors"),
    start: t("eventTime.start"),
  });
  const weatherSummary = event.weather
    ? `${event.weather.temperature.toFixed(1)}°C · ${t(weatherCodeToKey(event.weather.weatherCode))}`
    : "";

  const transitionName = `ticket-${event.id.replace(/[^a-zA-Z0-9_-]/g, "")}`;

  return (
    <article
      className="ticket-card ticket-card--v2"
      style={{ viewTransitionName: transitionName }}
    >
      <div className="ticket-v2__body" onClick={() => onEdit(event)}>
        <div className="ticket-v2__topline">
          <span className="ticket-v2__pill">{event.ticketType || t("ticketCard.liveArchive")}</span>
          <div className="ticket-v2__date-meta">
            {event.imageUrl ? (
              <span className="ticket-v2__photo-dot" title={t("eventForm.image")}>
                <ImageIcon size={13} aria-hidden="true" />
              </span>
            ) : null}
            <span className="tabular-nums">{formatDate(event.date)}</span>
          </div>
        </div>

        <h3 className="ticket-v2__title">{event.title}</h3>
        <p className="ticket-v2__artist">{event.artist}</p>

        <div className="ticket-v2__meta-grid">
          <div className="ticket-v2__meta-col">
            <span className="ticket-v2__meta-label">{t("ticketCard.venue")}</span>
            <strong className="ticket-v2__meta-val">{event.venueName}</strong>
            {event.city ? (
              <small className="ticket-v2__meta-sub">
                {event.city}, {event.country}
              </small>
            ) : null}
          </div>
          <div className="ticket-v2__meta-col">
            <span className="ticket-v2__meta-label">{t("ticketCard.seat")}</span>
            <strong className="ticket-v2__meta-val">{seatLabel || compactSeat(event)}</strong>
          </div>
        </div>

        {notesPreview ? <p className="ticket-v2__notes">{notesPreview}</p> : null}
        {weatherError ? <p className="ticket-card__error">{weatherError}</p> : null}
      </div>

      <div className="ticket-v2__perforation" aria-hidden="true" />

      <div className="ticket-v2__footer">
        <div className="ticket-v2__footer-info tabular-nums">
          {timeLabel ? <span className="ticket-v2__time">{timeLabel}</span> : null}
          {weatherSummary ? (
            <span className="ticket-v2__weather">{weatherSummary}</span>
          ) : (
            <span className="ticket-v2__code">#{event.id.slice(0, 6).toUpperCase()}</span>
          )}
        </div>

        <div className="ticket-v2__actions">
          <button
            className="ticket-v2__icon-btn"
            type="button"
            disabled={isFetchingWeather || customVenueLacksCoordinates}
            title={isFetchingWeather ? t("ticketCard.fetching") : t("ticketCard.fetchWeather")}
            aria-label={t("ticketCard.fetchWeather")}
            onClick={() => onFetchWeather(event)}
          >
            <CloudSun size={16} aria-hidden="true" />
          </button>
          <button
            className="ticket-v2__icon-btn"
            type="button"
            title={t("ticketCard.addToCalendar", { defaultValue: "导出日历 (.ics)" })}
            aria-label={t("ticketCard.addToCalendar", { defaultValue: "导出日历 (.ics)" })}
            onClick={() => downloadEventIcs(event)}
          >
            <CalendarPlus size={16} aria-hidden="true" />
          </button>
          {onDuplicate ? (
            <button
              className="ticket-v2__icon-btn"
              type="button"
              title={t("ticketCard.duplicate", { defaultValue: "复制场次" })}
              aria-label={t("ticketCard.duplicate", { defaultValue: "复制场次" })}
              onClick={() => onDuplicate(event)}
            >
              <Copy size={15} aria-hidden="true" />
            </button>
          ) : null}
          <button
            className="ticket-v2__icon-btn"
            type="button"
            title={t("common.edit")}
            aria-label={t("common.edit")}
            onClick={() => onEdit(event)}
          >
            <Pencil size={15} aria-hidden="true" />
          </button>
          <button
            className="ticket-v2__icon-btn ticket-v2__icon-btn--danger"
            type="button"
            title={t("common.delete")}
            aria-label={t("common.delete")}
            onClick={() => onDelete(event.id)}
          >
            <Trash2 size={15} aria-hidden="true" />
          </button>
        </div>
      </div>
    </article>
  );
}
