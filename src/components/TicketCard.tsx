import { CalendarPlus, CloudSun, Copy, MapPinned, Pencil, Trash2 } from "lucide-react";
import { useEffect, useState } from "react";
import { useTranslation } from "react-i18next";
import { venues } from "../data/venues";
import type { EventRecord } from "../types/event";
import type { CustomVenue } from "../types/venue";
import { downloadEventIcs } from "../utils/calendarExport";
import { formatDate, formatEventTimeLabel } from "../utils/dateUtils";
import { isCustomVenueId, resolveVenueCoordinates } from "../utils/venueSearchUtils";
import { weatherCodeToKey } from "../utils/weatherUtils";
import { BarcodeDecoration } from "./BarcodeDecoration";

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
  // Kept for fallback in places where translation is not available.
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

function TicketCover({ imageUrl, title }: { imageUrl?: string; title: string }) {
  const { t } = useTranslation();
  const [hasError, setHasError] = useState(false);

  useEffect(() => {
    setHasError(false);
  }, [imageUrl]);

  if (!imageUrl || hasError) {
    return null;
  }

  return (
    <img
      className="ticket-card__cover"
      src={imageUrl}
      alt={t("ticketCard.coverAlt", { title })}
      onError={() => setHasError(true)}
    />
  );
}

export function TicketCard({
  event,
  customVenues = [],
  isFetchingWeather,
  weatherError,
  hasSeatMap,
  onEdit,
  onDuplicate,
  onDelete,
  onFetchWeather,
  onViewVenueMap,
}: TicketCardProps) {
  const { t } = useTranslation();
  const seat = event.seat ?? {};
  const notesPreview =
    event.notes.length > 110 ? `${event.notes.slice(0, 110).trim()}...` : event.notes;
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
    ? `${event.weather.temperature.toFixed(1)}°C · ${t(weatherCodeToKey(event.weather.weatherCode))} ${event.weather.precipitation.toFixed(1)}mm · ${t("weather.wind")} ${event.weather.windSpeed.toFixed(1)}km/h`
    : "";

  const transitionName = `ticket-${event.id.replace(/[^a-zA-Z0-9_-]/g, "")}`;

  return (
    <article className="ticket-card" style={{ viewTransitionName: transitionName }}>
      <div className="ticket-card__accent" aria-hidden="true" />
      <div className="ticket-card__main">
        <div className="ticket-card__topline">
          <span className="ticket-card__category">{event.ticketType || t("ticketCard.liveArchive")}</span>
          <span>{`${formatDate(event.date)}${timeLabel ? ` · ${timeLabel}` : ""}`}</span>
        </div>
        <TicketCover imageUrl={event.imageUrl} title={event.title} />
        <h3>{event.title}</h3>
        <p className="ticket-card__artist">{event.artist}</p>

        <div className="ticket-card__details">
          <div>
            <span>{t("ticketCard.venue")}</span>
            <strong>{event.venueName}</strong>
            <small>
              {event.city}, {event.country}
            </small>
          </div>
          <div>
            <span>{t("ticketCard.seat")}</span>
            <strong>{seatLabel || compactSeat(event)}</strong>
            {seat.sectionLabel ? (
              <small>
                {t("seatMap.section")}: {seat.sectionLabel}
              </small>
            ) : null}
          </div>
        </div>

        {event.weather ? (
          <p className="weather-pill">{weatherSummary}</p>
        ) : (
          <p className="weather-pill weather-pill--empty">{t("ticketCard.noWeather")}</p>
        )}

        {notesPreview ? <p className="ticket-card__notes">{notesPreview}</p> : null}
        {hasSeatMap && typeof seat.x === "number" && typeof seat.y === "number" ? (
          <div className="seat-saved-pill">
            <MapPinned size={16} aria-hidden="true" />
            <span>{t("seatMap.positionSaved")}</span>
            {onViewVenueMap ? (
              <button type="button" onClick={() => onViewVenueMap(event.venueId)}>
                {t("seatMap.viewOnMap")}
              </button>
            ) : null}
          </div>
        ) : null}
        {weatherError ? <p className="ticket-card__error">{weatherError}</p> : null}
        {customVenueLacksCoordinates && !weatherError ? (
          <p className="ticket-card__error">{t("weather.customVenueMissingCoordinates")}</p>
        ) : null}
      </div>

      <div className="ticket-card__stub">
        <BarcodeDecoration label={event.id.slice(0, 8).toUpperCase()} />
        <div className="ticket-card__actions">
          <button className="icon-button" type="button" onClick={() => onEdit(event)}>
            <Pencil size={16} aria-hidden="true" />
            {t("common.edit")}
          </button>
          {onDuplicate ? (
            <button className="icon-button" type="button" onClick={() => onDuplicate(event)}>
              <Copy size={16} aria-hidden="true" />
              {t("ticketCard.duplicate", { defaultValue: "复制场次" })}
            </button>
          ) : null}
          <button className="icon-button" type="button" onClick={() => downloadEventIcs(event)}>
            <CalendarPlus size={16} aria-hidden="true" />
            {t("ticketCard.addToCalendar", { defaultValue: "加入日历" })}
          </button>
          <button className="icon-button" type="button" onClick={() => onDelete(event.id)}>
            <Trash2 size={16} aria-hidden="true" />
            {t("common.delete")}
          </button>
          <button
            className="icon-button icon-button--weather"
            type="button"
            disabled={isFetchingWeather || customVenueLacksCoordinates}
            onClick={() => onFetchWeather(event)}
          >
            <CloudSun size={16} aria-hidden="true" />
            {isFetchingWeather ? t("ticketCard.fetching") : t("ticketCard.fetchWeather")}
          </button>
        </div>
      </div>
    </article>
  );
}
