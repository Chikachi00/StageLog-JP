import type { EventRecord } from "../types/event";

const pad2 = (n: number) => String(n).padStart(2, "0");

const escapeIcsText = (value: string) =>
  value
    .replace(/\\/g, "\\\\")
    .replace(/\r?\n/g, "\\n")
    .replace(/,/g, "\\,")
    .replace(/;/g, "\\;");

const buildJstDateTime = (date: string, time: string | undefined, addHours = 0) => {
  const [y, m, d] = date.split("-").map((v) => Number(v));
  const [hh, mm] = (time && /^\d{1,2}:\d{2}$/.test(time) ? time : "18:00")
    .split(":")
    .map((v) => Number(v));
  const base = new Date(Date.UTC(y || 2026, (m || 1) - 1, d || 1, (hh || 18) + addHours, mm || 0, 0));
  return `${base.getUTCFullYear()}${pad2(base.getUTCMonth() + 1)}${pad2(base.getUTCDate())}T${pad2(base.getUTCHours())}${pad2(base.getUTCMinutes())}00`;
};

export const downloadEventIcs = (event: EventRecord) => {
  const startTime = event.startTime?.trim() || event.doorsOpenTime?.trim() || "18:00";
  const dtStart = buildJstDateTime(event.date, startTime, 0);
  const dtEnd = buildJstDateTime(event.date, startTime, 3);
  const nowStamp = new Date().toISOString().replace(/[-:]/g, "").replace(/\.\d{3}Z$/, "Z");

  const seatParts = [
    event.seat?.gate ? `Gate ${event.seat.gate}` : "",
    event.seat?.level || "",
    event.seat?.block ? `Block ${event.seat.block}` : "",
    event.seat?.row ? `Row ${event.seat.row}` : "",
    event.seat?.number ? `Seat ${event.seat.number}` : "",
  ].filter(Boolean);

  const descriptionLines = [
    event.artist ? `出演: ${event.artist}` : "",
    event.doorsOpenTime ? `開場: ${event.doorsOpenTime} / 開演: ${startTime}` : `開演: ${startTime}`,
    seatParts.length > 0 ? `座席: ${seatParts.join(" / ")}` : "",
    event.ticketType ? `票种: ${event.ticketType}` : "",
    event.notes ? `备注: ${event.notes}` : "",
  ].filter(Boolean);

  const location = [event.venueName, event.city, event.country].filter(Boolean).join(", ");
  const uid = `${event.id || Date.now()}@stagelog-jp`;

  const lines = [
    "BEGIN:VCALENDAR",
    "VERSION:2.0",
    "PRODID:-//StageLog JP//Event Calendar//JA",
    "CALSCALE:GREGORIAN",
    "METHOD:PUBLISH",
    "BEGIN:VEVENT",
    `UID:${uid}`,
    `DTSTAMP:${nowStamp}`,
    `DTSTART;TZID=Asia/Tokyo:${dtStart}`,
    `DTEND;TZID=Asia/Tokyo:${dtEnd}`,
    `SUMMARY:${escapeIcsText(event.title)}`,
    `LOCATION:${escapeIcsText(location)}`,
    `DESCRIPTION:${escapeIcsText(descriptionLines.join("\n"))}`,
    "BEGIN:VALARM",
    "TRIGGER:-P1D",
    "ACTION:DISPLAY",
    `DESCRIPTION:${escapeIcsText(`明天演出: ${event.title}`)}`,
    "END:VALARM",
    "BEGIN:VALARM",
    "TRIGGER:-PT2H",
    "ACTION:DISPLAY",
    `DESCRIPTION:${escapeIcsText(`2小时后开演: ${event.title}`)}`,
    "END:VALARM",
    "END:VEVENT",
    "END:VCALENDAR",
  ];

  const blob = new Blob([lines.join("\r\n")], { type: "text/calendar;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  const safeName = `${event.date}-${event.title}`.replace(/[\\/:*?"<>|]+/g, "_").slice(0, 60);
  link.download = `${safeName}.ics`;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
};
