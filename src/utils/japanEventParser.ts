import type { EventRecord } from "../types/event";

export interface ParsedJapanEventDraft {
  sourceUrl: string;
  sourceLabel: string;
  title: string;
  artist: string;
  date: string;
  doorsOpenTime: string;
  startTime: string;
  venueName: string;
  city: string;
  notes: string;
}

const decodeHtmlEntities = (raw: string): string =>
  raw
    .replace(/&amp;/g, "&")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/&apos;/g, "'")
    .replace(/&nbsp;/g, " ")
    .replace(/&#(\d+);/g, (_, num) => String.fromCharCode(Number(num)))
    .replace(/\s+/g, " ")
    .trim();

export const extractFirstUrl = (input: string): string | null => {
  const match = input.match(/https?:\/\/[^\s"'<>]+/i);
  if (!match) return null;
  return match[0].replace(/[),.;!?]+$/, "");
};

export const detectSourceLabel = (url: string): string => {
  const lower = url.toLowerCase();
  if (lower.includes("eventernote.com")) return "Eventernote";
  if (lower.includes("livepocket.jp")) return "LivePocket";
  if (lower.includes("zaiko.io")) return "Zaiko";
  if (lower.includes("eplus.jp")) return "e+";
  if (lower.includes("pia.jp")) return "チケットぴあ";
  if (lower.includes("l-tike.com")) return "ローチケ";
  try {
    return new URL(url).hostname.replace(/^www\./, "");
  } catch {
    return "Event Link";
  }
};

const pad2 = (n: number) => String(n).padStart(2, "0");

export const normalizeJapaneseDate = (raw: string): string => {
  const iso = raw.match(/(20\d{2})[-/.年]\s*(\d{1,2})[-/.月]\s*(\d{1,2})/);
  if (!iso) return "";
  const year = Number(iso[1]);
  const month = Number(iso[2]);
  const day = Number(iso[3]);
  if (month < 1 || month > 12 || day < 1 || day > 31) return "";
  return `${year}-${pad2(month)}-${pad2(day)}`;
};

const extractTimeFromIso = (raw: string): string => {
  const m = raw.match(/T(\d{2}:\d{2})/);
  return m ? m[1] : "";
};

const findMetaContent = (html: string, key: string): string => {
  const escaped = key.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  const p1 = new RegExp(
    `<meta[^>]+(?:property|name)=["']${escaped}["'][^>]+content=["']([^"']+)["']`,
    "i",
  );
  const p2 = new RegExp(
    `<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']${escaped}["']`,
    "i",
  );
  const match = html.match(p1) ?? html.match(p2);
  return match ? decodeHtmlEntities(match[1]) : "";
};

const stripHtmlToText = (html: string): string =>
  decodeHtmlEntities(
    html
      .replace(/<script[\s\S]*?<\/script>/gi, " ")
      .replace(/<style[\s\S]*?<\/style>/gi, " ")
      .replace(/<[^>]+>/g, "\n"),
  );

const extractJsonLdEvent = (html: string): Partial<ParsedJapanEventDraft> => {
  const regex = /<script[^>]*type=["']application\/ld\+json["'][^>]*>([\s\S]*?)<\/script>/gi;
  let match: RegExpExecArray | null;

  const inspectNode = (node: unknown): Partial<ParsedJapanEventDraft> | null => {
    if (!node || typeof node !== "object") return null;
    if (Array.isArray(node)) {
      for (const item of node) {
        const res = inspectNode(item);
        if (res) return res;
      }
      return null;
    }

    const obj = node as Record<string, unknown>;
    if (Array.isArray(obj["@graph"])) {
      const res = inspectNode(obj["@graph"]);
      if (res) return res;
    }

    const typeVal = String(obj["@type"] ?? "");
    if (!/Event/i.test(typeVal)) return null;

    const title = typeof obj.name === "string" ? decodeHtmlEntities(obj.name) : "";
    const startDate = typeof obj.startDate === "string" ? obj.startDate : "";
    const doorTime = typeof obj.doorTime === "string" ? obj.doorTime : "";

    let venueName = "";
    let city = "";
    const loc = obj.location as Record<string, unknown> | undefined;
    if (loc && typeof loc === "object") {
      if (typeof loc.name === "string") venueName = decodeHtmlEntities(loc.name);
      const addr = loc.address as Record<string, unknown> | string | undefined;
      if (typeof addr === "string") {
        city = decodeHtmlEntities(addr);
      } else if (addr && typeof addr === "object") {
        city = decodeHtmlEntities(
          String(addr.addressLocality ?? addr.addressRegion ?? ""),
        );
      }
    }

    let artist = "";
    const performer = obj.performer;
    if (Array.isArray(performer)) {
      artist = performer
        .map((p) => (typeof p === "string" ? p : String((p as Record<string, unknown>)?.name ?? "")))
        .map(decodeHtmlEntities)
        .filter(Boolean)
        .slice(0, 3)
        .join(" / ");
    } else if (performer && typeof performer === "object") {
      artist = decodeHtmlEntities(String((performer as Record<string, unknown>).name ?? ""));
    } else if (typeof performer === "string") {
      artist = decodeHtmlEntities(performer);
    }

    return {
      title,
      artist,
      date: normalizeJapaneseDate(startDate),
      doorsOpenTime: extractTimeFromIso(doorTime),
      startTime: extractTimeFromIso(startDate),
      venueName,
      city,
    };
  };

  while ((match = regex.exec(html)) !== null) {
    try {
      const parsed = JSON.parse(match[1].trim());
      const result = inspectNode(parsed);
      if (result && (result.title || result.date || result.venueName)) {
        return result;
      }
    } catch {
      // Ignore malformed JSON-LD blocks
    }
  }
  return {};
};

const cleanTitle = (raw: string): string =>
  raw
    .replace(/\s*[|\-–—｜]\s*(?:イベンターノート|Eventernote|LivePocket[^|]*|ZAIKO|e\+|イープラス|チケットぴあ|ローチケ).*$/i, "")
    .trim();

export const parseJapanEventText = (
  text: string,
  sourceUrl = "",
): ParsedJapanEventDraft => {
  const normalized = text.replace(/\r/g, "");
  const lines = normalized
    .split("\n")
    .map((line) => line.trim())
    .filter(Boolean);

  const date = normalizeJapaneseDate(normalized);
  const openMatch = normalized.match(/(?:開場|OPEN)\s*[:：]?\s*(\d{1,2}:\d{2})/i);
  const startMatch = normalized.match(/(?:開演|START)\s*[:：]?\s*(\d{1,2}:\d{2})/i);
  const venueMatch = normalized.match(/(?:会場|場所|開催場所|VENUE)\s*[:：]\s*([^\n\r。|｜]{2,60})/i);
  const artistMatch = normalized.match(/(?:出演(?:者)?|アーティスト|ARTIST)\s*[:：]\s*([^\n\r。]{2,60})/i);

  const firstTitleLine =
    lines.find((line) => !/^https?:\/\//i.test(line) && line.length >= 3) ?? "";

  const padTime = (raw?: string) => {
    if (!raw) return "";
    const [h, m] = raw.split(":");
    return `${pad2(Number(h))}:${m}`;
  };

  const label = sourceUrl ? detectSourceLabel(sourceUrl) : "Text Import";

  return {
    sourceUrl,
    sourceLabel: label,
    title: cleanTitle(firstTitleLine),
    artist: artistMatch ? artistMatch[1].trim() : "",
    date,
    doorsOpenTime: padTime(openMatch?.[1]),
    startTime: padTime(startMatch?.[1]),
    venueName: venueMatch ? venueMatch[1].trim() : "",
    city: "",
    notes: sourceUrl ? `Source (${label}): ${sourceUrl}` : "",
  };
};

export const parseJapanEventHtml = (
  sourceUrl: string,
  html: string,
): ParsedJapanEventDraft => {
  const ld = extractJsonLdEvent(html);
  const ogTitle = findMetaContent(html, "og:title");
  const titleTagMatch = html.match(/<title[^>]*>([\s\S]*?)<\/title>/i);
  const htmlTitle = titleTagMatch ? decodeHtmlEntities(titleTagMatch[1]) : "";
  const ogDesc = findMetaContent(html, "og:description") || findMetaContent(html, "description");
  const plainText = stripHtmlToText(html);
  const combined = `${ogTitle}\n${ogDesc}\n${plainText.slice(0, 8000)}`;
  const textParsed = parseJapanEventText(combined, sourceUrl);

  const label = detectSourceLabel(sourceUrl);
  const title = cleanTitle(ld.title || ogTitle || htmlTitle || textParsed.title);

  return {
    sourceUrl,
    sourceLabel: label,
    title,
    artist: ld.artist || textParsed.artist,
    date: ld.date || textParsed.date,
    doorsOpenTime: ld.doorsOpenTime || textParsed.doorsOpenTime,
    startTime: ld.startTime || textParsed.startTime,
    venueName: ld.venueName || textParsed.venueName,
    city: ld.city || textParsed.city,
    notes: `Source (${label}): ${sourceUrl}`,
  };
};

const escapeIcsText = (raw: string): string =>
  raw
    .replace(/\\/g, "\\\\")
    .replace(/;/g, "\\;")
    .replace(/,/g, "\\,")
    .replace(/\n/g, "\\n");

export const buildEventIcsContent = (event: EventRecord): string => {
  const dateCompact = event.date.replace(/-/g, "");
  const startRaw = (event.startTime || event.doorsOpenTime || "18:00").replace(":", "");
  const startHour = Number(startRaw.slice(0, 2)) || 18;
  const startMin = Number(startRaw.slice(2, 4)) || 0;
  const endHour = Math.min(23, startHour + 3);
  const dtStart = `${dateCompact}T${pad2(startHour)}${pad2(startMin)}00`;
  const dtEnd = `${dateCompact}T${pad2(endHour)}${pad2(startMin)}00`;
  const stamp = new Date().toISOString().replace(/[-:]/g, "").split(".")[0] + "Z";

  const descriptionLines = [
    event.artist ? `Artist: ${event.artist}` : "",
    event.doorsOpenTime ? `OPEN: ${event.doorsOpenTime}` : "",
    event.startTime ? `START: ${event.startTime}` : "",
    event.ticketType ? `Ticket: ${event.ticketType}` : "",
    event.notes || "",
  ].filter(Boolean);

  const location = [event.venueName, event.city].filter(Boolean).join(", ");

  return [
    "BEGIN:VCALENDAR",
    "VERSION:2.0",
    "PRODID:-//StageLog JP//Live Schedule//EN",
    "CALSCALE:GREGORIAN",
    "BEGIN:VEVENT",
    `UID:stagelog-${event.id}@stagelog-jp.vercel.app`,
    `DTSTAMP:${stamp}`,
    `DTSTART;TZID=Asia/Tokyo:${dtStart}`,
    `DTEND;TZID=Asia/Tokyo:${dtEnd}`,
    `SUMMARY:${escapeIcsText(event.title)}`,
    location ? `LOCATION:${escapeIcsText(location)}` : "",
    descriptionLines.length > 0 ? `DESCRIPTION:${escapeIcsText(descriptionLines.join("\n"))}` : "",
    "END:VEVENT",
    "END:VCALENDAR",
  ]
    .filter(Boolean)
    .join("\r\n");
};

export const downloadEventIcs = (event: EventRecord): void => {
  const ics = buildEventIcsContent(event);
  const blob = new Blob([ics], { type: "text/calendar;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement("a");
  const safeSlug = event.title.replace(/[^\w\u3040-\u30ff\u4e00-\u9faf-]+/g, "_").slice(0, 48) || "live-event";
  anchor.href = url;
  anchor.download = `${event.date}_${safeSlug}.ics`;
  document.body.appendChild(anchor);
  anchor.click();
  document.body.removeChild(anchor);
  URL.revokeObjectURL(url);
};
