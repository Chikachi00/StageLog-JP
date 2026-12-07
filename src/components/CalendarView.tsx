import {
  Bell,
  CalendarDays,
  CalendarPlus,
  ChevronLeft,
  ChevronRight,
  ClipboardPaste,
  Link2,
  Loader2,
  MapPin,
  Plus,
  Sparkles,
  X,
} from "lucide-react";
import { useMemo, useState } from "react";
import { createPortal } from "react-dom";
import { useTranslation } from "react-i18next";
import { importJapanEventFromInput } from "../services/japanEventImportService";
import type { EventFormPreset, EventRecord, Venue } from "../types/event";
import type { TicketApplication } from "../types/ticket";
import type { CustomVenue } from "../types/venue";
import { downloadEventIcs } from "../utils/japanEventParser";

interface CalendarViewProps {
  events: EventRecord[];
  ticketApplications: TicketApplication[];
  venues: Venue[];
  customVenues: CustomVenue[];
  onEditEvent: (event: EventRecord) => void;
  onPreRecordDate: (date: string) => void;
  onImportEventPreset: (preset: EventFormPreset, sourceLabel: string) => void;
}

interface TicketMilestone {
  id: string;
  date: string;
  kind: "result" | "payment";
  title: string;
  subtitle: string;
}

const pad2 = (n: number) => String(n).padStart(2, "0");

const toDateString = (year: number, month: number, day: number): string =>
  `${year}-${pad2(month)}-${pad2(day)}`;

const getTodayString = (): string => {
  const now = new Date();
  return toDateString(now.getFullYear(), now.getMonth() + 1, now.getDate());
};

const diffDays = (fromIso: string, toIso: string): number => {
  const a = new Date(`${fromIso}T00:00:00`);
  const b = new Date(`${toIso}T00:00:00`);
  return Math.round((b.getTime() - a.getTime()) / 86400000);
};

export function CalendarView({
  events,
  ticketApplications,
  venues,
  customVenues,
  onEditEvent,
  onPreRecordDate,
  onImportEventPreset,
}: CalendarViewProps) {
  const { t, i18n } = useTranslation();
  const todayStr = useMemo(() => getTodayString(), []);
  const initialDate = useMemo(() => new Date(), []);

  const [viewYear, setViewYear] = useState(initialDate.getFullYear());
  const [viewMonth, setViewMonth] = useState(initialDate.getMonth() + 1); // 1-12
  const [selectedDate, setSelectedDate] = useState(todayStr);

  const [isImportOpen, setIsImportOpen] = useState(false);
  const [importInput, setImportInput] = useState("");
  const [isImporting, setIsImporting] = useState(false);
  const [importError, setImportError] = useState("");
  const [pendingMultiDay, setPendingMultiDay] = useState<{
    title: string;
    artist: string;
    sourceLabel: string;
    dates: string[];
    preset: EventFormPreset;
  } | null>(null);

  const weekdayLabels = useMemo(() => {
    const lang = i18n.language || "zh";
    if (lang.startsWith("en")) return ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];
    if (lang.startsWith("ja")) return ["月", "火", "水", "木", "金", "土", "日"];
    return ["一", "二", "三", "四", "五", "六", "日"];
  }, [i18n.language]);

  const milestonesByDate = useMemo(() => {
    const map = new Map<string, TicketMilestone[]>();
    const push = (date: string, item: TicketMilestone) => {
      if (!date || !/^\d{4}-\d{2}-\d{2}$/.test(date)) return;
      const list = map.get(date) ?? [];
      list.push(item);
      map.set(date, list);
    };

    for (const ticket of ticketApplications) {
      if (ticket.status === "cancelled" || ticket.status === "lost") continue;
      if (ticket.resultDate) {
        push(ticket.resultDate, {
          id: `${ticket.id}-result`,
          date: ticket.resultDate,
          kind: "result",
          title: `${t("calendar.ticketResult")} · ${ticket.eventTitle}`,
          subtitle: [ticket.platform, ticket.roundName].filter(Boolean).join(" · "),
        });
      }
      if (ticket.paymentDeadline && ticket.status !== "paid") {
        push(ticket.paymentDeadline, {
          id: `${ticket.id}-payment`,
          date: ticket.paymentDeadline,
          kind: "payment",
          title: `${t("calendar.ticketPayment")} · ${ticket.eventTitle}`,
          subtitle: [ticket.platform, ticket.roundName].filter(Boolean).join(" · "),
        });
      }
    }
    return map;
  }, [ticketApplications, t]);

  const eventsByDate = useMemo(() => {
    const map = new Map<string, EventRecord[]>();
    for (const event of events) {
      if (!event.date) continue;
      const list = map.get(event.date) ?? [];
      list.push(event);
      map.set(event.date, list);
    }
    return map;
  }, [events]);

  const monthPrefix = `${viewYear}-${pad2(viewMonth)}`;
  const monthEventCount = useMemo(
    () => events.filter((event) => event.date.startsWith(monthPrefix)).length,
    [events, monthPrefix],
  );

  const calendarCells = useMemo(() => {
    const firstDay = new Date(viewYear, viewMonth - 1, 1);
    const daysInMonth = new Date(viewYear, viewMonth, 0).getDate();
    // Monday = 0, Sunday = 6
    const leadingBlanks = (firstDay.getDay() + 6) % 7;
    const cells: Array<{ date: string; day: number } | null> = [];
    for (let i = 0; i < leadingBlanks; i += 1) {
      cells.push(null);
    }
    for (let day = 1; day <= daysInMonth; day += 1) {
      cells.push({
        date: toDateString(viewYear, viewMonth, day),
        day,
      });
    }
    return cells;
  }, [viewYear, viewMonth]);

  const selectedDayEvents = eventsByDate.get(selectedDate) ?? [];
  const selectedDayMilestones = milestonesByDate.get(selectedDate) ?? [];

  const upcomingEvents = useMemo(
    () =>
      events
        .filter((event) => event.date >= todayStr)
        .sort((a, b) => a.date.localeCompare(b.date))
        .slice(0, 8),
    [events, todayStr],
  );

  const handlePrevMonth = () => {
    if (viewMonth === 1) {
      setViewYear((y) => y - 1);
      setViewMonth(12);
    } else {
      setViewMonth((m) => m - 1);
    }
  };

  const handleNextMonth = () => {
    if (viewMonth === 12) {
      setViewYear((y) => y + 1);
      setViewMonth(1);
    } else {
      setViewMonth((m) => m + 1);
    }
  };

  const handleJumpToday = () => {
    const now = new Date();
    setViewYear(now.getFullYear());
    setViewMonth(now.getMonth() + 1);
    setSelectedDate(todayStr);
  };

  const handleJumpToDate = (isoDate: string) => {
    const [y, m] = isoDate.split("-").map(Number);
    if (y && m) {
      setViewYear(y);
      setViewMonth(m);
      setSelectedDate(isoDate);
    }
  };

  const runImport = async (rawValue: string) => {
    setImportError("");
    setIsImporting(true);
    try {
      const { draft, preset } = await importJapanEventFromInput(
        rawValue,
        venues,
        customVenues,
      );
      setIsImportOpen(false);
      setImportInput("");
      if (draft.candidateDates.length > 1) {
        setPendingMultiDay({
          title: draft.title,
          artist: draft.artist,
          sourceLabel: draft.sourceLabel,
          dates: draft.candidateDates,
          preset,
        });
      } else {
        onImportEventPreset(preset, draft.sourceLabel);
      }
    } catch (error) {
      const msg = error instanceof Error ? error.message : "";
      if (msg === "EMPTY_INPUT") {
        setImportError(t("calendar.importEmptyError"));
      } else if (msg === "UNPARSEABLE_TEXT") {
        setImportError(t("calendar.importUnparseableError"));
      } else {
        setImportError(t("calendar.importFetchError", { detail: msg || "network" }));
      }
    } finally {
      setIsImporting(false);
    }
  };

  const handleImportSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    await runImport(importInput);
  };

  const handlePasteAndImport = async () => {
    setImportError("");
    if (!navigator.clipboard?.readText) {
      setImportError(t("calendar.clipboardUnsupported"));
      return;
    }
    try {
      const text = (await navigator.clipboard.readText()).trim();
      if (!text) {
        setImportError(t("calendar.importEmptyError"));
        return;
      }
      setImportInput(text);
      await runImport(text);
    } catch {
      setImportError(t("calendar.clipboardDenied"));
    }
  };

  return (
    <section className="calendar-page">
      <header className="calendar-page__header">
        <div>
          <span className="eyebrow">LIVE SCHEDULE &amp; PRE-RECORD</span>
          <h2>{t("calendar.title")}</h2>
          <p className="calendar-page__subtitle">{t("calendar.subtitle")}</p>
        </div>
        <button
          className="primary-button calendar-import-cta"
          type="button"
          onClick={() => {
            setImportError("");
            setIsImportOpen(true);
          }}
        >
          <Link2 size={15} aria-hidden="true" />
          {t("calendar.importUrlCta")}
        </button>
      </header>

      <div className="calendar-layout">
        {/* Left: Interactive Monthly Grid */}
        <div className="calendar-card">
          <div className="calendar-card__toolbar">
            <div className="calendar-card__month-nav">
              <button
                className="icon-button"
                type="button"
                aria-label={t("calendar.prevMonth")}
                onClick={handlePrevMonth}
              >
                <ChevronLeft size={18} aria-hidden="true" />
              </button>
              <strong className="calendar-card__month-label tabular-nums">
                {t("calendar.monthHeading", { year: viewYear, month: viewMonth })}
              </strong>
              <button
                className="icon-button"
                type="button"
                aria-label={t("calendar.nextMonth")}
                onClick={handleNextMonth}
              >
                <ChevronRight size={18} aria-hidden="true" />
              </button>
            </div>
            <div className="calendar-card__meta">
              <span className="calendar-card__count tabular-nums">
                {t("calendar.monthCount", { count: monthEventCount })}
              </span>
              <button className="ghost-button calendar-today-btn" type="button" onClick={handleJumpToday}>
                {t("calendar.today")}
              </button>
            </div>
          </div>

          <div className="calendar-weekdays" role="row">
            {weekdayLabels.map((label) => (
              <span key={label} className="calendar-weekdays__cell">
                {label}
              </span>
            ))}
          </div>

          <div className="calendar-grid" key={`${viewYear}-${viewMonth}`} role="grid">
            {calendarCells.map((cell, index) => {
              if (!cell) {
                return <div key={`blank-${index}`} className="calendar-cell calendar-cell--blank" />;
              }

              const dayEvents = eventsByDate.get(cell.date) ?? [];
              const dayMilestones = milestonesByDate.get(cell.date) ?? [];
              const hasAttended = dayEvents.some((ev) => ev.date < todayStr);
              const hasUpcoming = dayEvents.some((ev) => ev.date >= todayStr);
              const hasTicket = dayMilestones.length > 0;
              const isToday = cell.date === todayStr;
              const isSelected = cell.date === selectedDate;

              return (
                <button
                  key={cell.date}
                  type="button"
                  className={[
                    "calendar-cell",
                    isToday ? "is-today" : "",
                    isSelected ? "is-selected" : "",
                  ]
                    .filter(Boolean)
                    .join(" ")}
                  aria-pressed={isSelected}
                  onClick={() => setSelectedDate(cell.date)}
                >
                  <span className="calendar-cell__day tabular-nums">{cell.day}</span>
                  <span className="calendar-cell__dots" aria-hidden="true">
                    {hasAttended ? <span className="cal-dot cal-dot--attended" /> : null}
                    {hasUpcoming ? <span className="cal-dot cal-dot--upcoming" /> : null}
                    {hasTicket ? <span className="cal-dot cal-dot--ticket" /> : null}
                  </span>
                </button>
              );
            })}
          </div>

          <footer className="calendar-legend">
            <span>
              <i className="cal-dot cal-dot--attended" />
              {t("calendar.legendAttended")}
            </span>
            <span>
              <i className="cal-dot cal-dot--upcoming" />
              {t("calendar.legendUpcoming")}
            </span>
            <span>
              <i className="cal-dot cal-dot--ticket" />
              {t("calendar.legendTicket")}
            </span>
          </footer>
        </div>

        {/* Right: Selected Day Agenda + Upcoming Pre-records */}
        <div className="calendar-sidebar">
          <div className="calendar-agenda-card">
            <div className="calendar-agenda-card__header">
              <div>
                <strong className="tabular-nums">{selectedDate}</strong>
                <span>{t("calendar.dayAgenda")}</span>
              </div>
              <button
                className="ghost-button calendar-prerecord-btn"
                type="button"
                onClick={() => onPreRecordDate(selectedDate)}
              >
                <Plus size={15} aria-hidden="true" />
                {t("calendar.preRecordDay")}
              </button>
            </div>

            <div className="calendar-agenda-body" key={selectedDate}>
            {selectedDayEvents.length === 0 && selectedDayMilestones.length === 0 ? (
              <div className="calendar-agenda-empty">
                <CalendarDays size={22} aria-hidden="true" />
                <p>{t("calendar.emptyDay")}</p>
              </div>
            ) : (
              <div className="calendar-agenda-list">
                {selectedDayEvents.map((event) => {
                  const isUpcoming = event.date >= todayStr;
                  const daysLeft = diffDays(todayStr, event.date);
                  const badgeText = isUpcoming
                    ? daysLeft === 0
                      ? t("calendar.todayLive")
                      : `${t("calendar.preRecordTag")} · D-${daysLeft}`
                    : t("calendar.attendedTag");

                  return (
                    <article key={event.id} className="calendar-event-item">
                      <button
                        type="button"
                        className="calendar-event-item__main"
                        onClick={() => onEditEvent(event)}
                      >
                        <div className="calendar-event-item__meta">
                          <span
                            className={`calendar-status-pill ${isUpcoming ? "is-upcoming" : "is-attended"}`}
                          >
                            {badgeText}
                          </span>
                          {event.doorsOpenTime || event.startTime ? (
                            <span className="calendar-event-item__time tabular-nums">
                              {event.doorsOpenTime ? `OPEN ${event.doorsOpenTime}` : ""}
                              {event.doorsOpenTime && event.startTime ? " · " : ""}
                              {event.startTime ? `START ${event.startTime}` : ""}
                            </span>
                          ) : null}
                        </div>
                        <h3>{event.title}</h3>
                        <p>
                          <MapPin size={13} aria-hidden="true" />
                          <span>
                            {[event.artist, event.venueName].filter(Boolean).join(" · ")}
                          </span>
                        </p>
                      </button>
                      <button
                        type="button"
                        className="icon-button calendar-ics-btn"
                        title={t("calendar.exportIcs")}
                        aria-label={t("calendar.exportIcs")}
                        onClick={() => downloadEventIcs(event)}
                      >
                        <CalendarPlus size={17} aria-hidden="true" />
                      </button>
                    </article>
                  );
                })}

                {selectedDayMilestones.map((milestone) => (
                  <div key={milestone.id} className="calendar-ticket-item">
                    <Bell size={16} aria-hidden="true" />
                    <div>
                      <strong>{milestone.title}</strong>
                      {milestone.subtitle ? <p>{milestone.subtitle}</p> : null}
                    </div>
                  </div>
                ))}
              </div>
            )}
            </div>
          </div>

          <div className="calendar-upcoming-card">
            <div className="calendar-upcoming-card__header">
              <Sparkles size={15} aria-hidden="true" />
              <h3>{t("calendar.upcomingTitle")}</h3>
            </div>
            {upcomingEvents.length === 0 ? (
              <p className="calendar-upcoming-empty">{t("calendar.upcomingEmpty")}</p>
            ) : (
              <ul className="calendar-upcoming-list">
                {upcomingEvents.map((event) => {
                  const daysLeft = diffDays(todayStr, event.date);
                  return (
                    <li key={event.id}>
                      <button
                        type="button"
                        className="calendar-upcoming-row"
                        onClick={() => handleJumpToDate(event.date)}
                      >
                        <div className="calendar-upcoming-row__copy">
                          <strong>{event.title}</strong>
                          <span className="tabular-nums">
                            {event.date}
                            {event.venueName ? ` · ${event.venueName}` : ""}
                          </span>
                        </div>
                        <span className="calendar-countdown-badge tabular-nums">
                          {daysLeft === 0 ? "TODAY" : `D-${daysLeft}`}
                        </span>
                      </button>
                    </li>
                  );
                })}
              </ul>
            )}
          </div>
        </div>
      </div>

      {/* Japan Event URL / Text Import Modal */}
      {isImportOpen
        ? createPortal(
            <div className="calendar-modal-backdrop" role="presentation">
              <div
                className="calendar-modal"
                role="dialog"
                aria-modal="true"
                aria-label={t("calendar.importModalTitle")}
              >
                <div className="calendar-modal__header">
                  <div>
                    <span className="eyebrow">JAPAN EVENT PARSER</span>
                    <h3>{t("calendar.importModalTitle")}</h3>
                  </div>
                  <button
                    className="icon-button"
                    type="button"
                    aria-label={t("mobile.closeMenu")}
                    onClick={() => setIsImportOpen(false)}
                  >
                    <X size={17} aria-hidden="true" />
                  </button>
                </div>
                <p className="calendar-modal__hint">{t("calendar.importModalHint")}</p>

                <form className="calendar-modal__form" onSubmit={handleImportSubmit}>
                  <textarea
                    rows={4}
                    value={importInput}
                    placeholder={t("calendar.importPlaceholder")}
                    onChange={(e) => setImportInput(e.target.value)}
                    disabled={isImporting}
                  />
                  {importError ? (
                    <p className="calendar-modal__error" role="alert">
                      {importError}
                    </p>
                  ) : null}
                  <div className="calendar-modal__actions">
                    <button
                      className="ghost-button"
                      type="button"
                      onClick={handlePasteAndImport}
                      disabled={isImporting}
                    >
                      <ClipboardPaste size={15} aria-hidden="true" />
                      {t("calendar.pasteAndParse")}
                    </button>
                    <button
                      className="ghost-button"
                      type="button"
                      onClick={() => setIsImportOpen(false)}
                      disabled={isImporting}
                    >
                      {t("common.cancel")}
                    </button>
                    <button
                      className="primary-button"
                      type="submit"
                      disabled={isImporting || !importInput.trim()}
                    >
                      {isImporting ? (
                        <>
                          <Loader2 size={15} className="spin" aria-hidden="true" />
                          {t("calendar.importing")}
                        </>
                      ) : (
                        <>
                          <Link2 size={15} aria-hidden="true" />
                          {t("calendar.importSubmit")}
                        </>
                      )}
                    </button>
                  </div>
                </form>
              </div>
            </div>,
            document.body,
          )
        : null}

      {/* Multi-Day Performance Date Picker Modal */}
      {pendingMultiDay
        ? createPortal(
            <div className="calendar-modal-backdrop" role="presentation">
              <div className="calendar-modal" role="dialog" aria-modal="true" aria-label="Select performance date">
                <div className="calendar-modal__header">
                  <div>
                    <span className="eyebrow">MULTI-DAY SCHEDULE</span>
                    <h3>检测到多日公演（共 {pendingMultiDay.dates.length} 天）</h3>
                  </div>
                  <button
                    className="icon-button"
                    type="button"
                    aria-label={t("mobile.closeMenu")}
                    onClick={() => setPendingMultiDay(null)}
                  >
                    <X size={17} aria-hidden="true" />
                  </button>
                </div>
                <p className="calendar-modal__hint">
                  <strong>{pendingMultiDay.title}</strong>
                  {pendingMultiDay.artist ? ` · ${pendingMultiDay.artist}` : ""}
                  <br />
                  请选择你要预记录的场次日期：
                </p>
                <div style={{ display: "flex", flexWrap: "wrap", gap: "0.5rem", marginBottom: "1rem" }}>
                  {pendingMultiDay.dates.map((day) => (
                    <button
                      key={day}
                      type="button"
                      className={day === pendingMultiDay.preset.date ? "primary-button" : "ghost-button"}
                      style={{ padding: "0.4rem 0.8rem", borderRadius: "999px", fontSize: "0.85rem" }}
                      onClick={() => {
                        const chosen = pendingMultiDay;
                        setPendingMultiDay(null);
                        onImportEventPreset({ ...chosen.preset, date: day }, chosen.sourceLabel);
                      }}
                    >
                      {day}
                    </button>
                  ))}
                </div>
                <div className="calendar-modal__actions">
                  <button
                    className="ghost-button"
                    type="button"
                    onClick={() => setPendingMultiDay(null)}
                  >
                    {t("common.cancel")}
                  </button>
                </div>
              </div>
            </div>,
            document.body,
          )
        : null}
    </section>
  );
}
