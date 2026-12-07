import type { EventRecord } from "../types/event";

export interface ParsedJapanEventDraft {
  sourceUrl: string;
  sourceLabel: string;
  title: string;
  artist: string;
  date: string;
  candidateDates: string[];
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
  html
    .replace(/<(script|style|noscript|svg|nav|footer)[^>]*>[\s\S]*?<\/\1>/gi, "\n")
    .replace(/<(br|p|div|li|tr|dd|dt|h[1-6]|section|article)[^>]*>/gi, "\n")
    .replace(/<[^>]+>/g, " ")
    .split("\n")
    .map((line) => decodeHtmlEntities(line).trim())
    .filter(Boolean)
    .join("\n");

const formatCastSummary = (names: string[]): string => {
  const unique = Array.from(new Set(names.map((n) => n.trim()).filter(Boolean)));
  if (unique.length === 0) return "";
  if (unique.length <= 4) return unique.join(" / ");
  return `${unique.slice(0, 4).join(" / ")} 等 ${unique.length} 人`;
};

const splitCastLine = (rawLine: string): string[] => {
  const clean = rawLine
    .replace(/^[・•●◆■▶▷\-*]\s*/, "")
    .replace(/（[^）]{1,20}）|\([^)]{1,20}\)/g, "")
    .trim();
  if (clean.length < 2 || /^https?:\/\//i.test(clean)) return [];
  if (/^\d{4}[/年.-]|^開場|^開演|^¥|^￥/.test(clean)) return [];

  const roleSplit = clean.split(/[:：]/);
  const target =
    roleSplit.length >= 2 && roleSplit[1].trim().length >= 2 && roleSplit[1].trim().length <= 40
      ? roleSplit[1].trim()
      : clean;

  return target
    .split(/[、,/／・|｜]|\s{2,}/)
    .map((n) => n.trim().replace(/(?:ほか|他)$/, "").trim())
    .filter((n) => n.length >= 2 && n.length <= 28 && !/^\d+$/.test(n));
};

const extractCastNames = (text: string): string => {
  const lines = text
    .replace(/\r/g, "")
    .split("\n")
    .map((l) => l.trim())
    .filter(Boolean);
  const headingRe = /^(?:キャスト|CAST|出演者|出演|登壇|Starring|ARTIST|アーティスト)\s*[:：]?\s*(.*)$/i;
  const stopRe = /^(?:スタッフ|STAFF|チケット|TICKET|料金|会場|劇場|公演日程|日程|スケジュール|あらすじ|STORY|お問い合わせ|主催|企画|制作|NEWS)/i;

  const collected: string[] = [];
  let capturing = false;
  let capturedLines = 0;

  for (const line of lines) {
    const head = line.match(headingRe);
    if (head) {
      capturing = true;
      capturedLines = 0;
      if (head[1]?.trim()) {
        collected.push(...splitCastLine(head[1].trim()));
      }
      continue;
    }
    if (capturing) {
      if (stopRe.test(line) || capturedLines >= 14 || collected.length >= 12) {
        capturing = false;
        if (collected.length > 0) break;
        continue;
      }
      collected.push(...splitCastLine(line));
      capturedLines += 1;
    }
  }

  if (collected.length === 0) {
    const fallback = text.match(/(?:出演(?:者)?|キャスト|CAST|アーティスト|ARTIST)\s*[:：]\s*([^\n\r。]{2,80})/i);
    if (fallback?.[1]) {
      collected.push(...splitCastLine(fallback[1]));
    }
  }

  return formatCastSummary(collected);
};

const extractPerformanceDates = (text: string): string[] => {
  const scored = new Map<string, number>();
  const positiveCtx = /公演日程|開催日|公演期間|日程|スケジュール|Schedule|Day\s*\d|開場|開演|OPEN|START|劇場|会場/i;
  const negativeCtx = /更新|発表|公開|受付|抽選|先行|発売|締切|Copyright|©|NEWS|お知らせ|記事|投稿/i;
  const weekdayCtx = /[（(]\s*[月火水木金土日祝]\s*[）)]/;

  const addDate = (iso: string, score: number) => {
    const prev = scored.get(iso);
    if (prev === undefined || score > prev) {
      scored.set(iso, score);
    }
  };

  // 1. Multi-day ranges e.g. 2026年5月1日(金)〜5月10日(日)
  const rangeRe =
    /(20\d{2})\s*[/年.-]\s*(\d{1,2})\s*[/月.-]\s*(\d{1,2})\s*日?(?:\s*[（(][月火水木金土日祝][）)])?\s*[〜～\-–—・]\s*(?:(20\d{2})\s*[/年.-]\s*)?(?:(\d{1,2})\s*[/月.-]\s*)?(\d{1,2})\s*日?/g;
  let rm: RegExpExecArray | null;
  while ((rm = rangeRe.exec(text)) !== null) {
    const ctx = text.slice(Math.max(0, rm.index - 50), Math.min(text.length, rm.index + rm[0].length + 50));
    let score = 4;
    if (positiveCtx.test(ctx)) score += 5;
    if (negativeCtx.test(ctx)) score -= 10;
    if (score < 0) continue;

    const y1 = Number(rm[1]);
    const m1 = Number(rm[2]);
    const d1 = Number(rm[3]);
    const y2 = rm[4] ? Number(rm[4]) : y1;
    const m2 = rm[5] ? Number(rm[5]) : m1;
    const d2 = Number(rm[6]);
    const start = new Date(Date.UTC(y1, m1 - 1, d1));
    const end = new Date(Date.UTC(y2, m2 - 1, d2));
    if (Number.isNaN(start.getTime()) || Number.isNaN(end.getTime()) || end < start) continue;

    const cur = new Date(start);
    let guard = 0;
    while (cur <= end && guard < 14) {
      addDate(`${cur.getUTCFullYear()}-${pad2(cur.getUTCMonth() + 1)}-${pad2(cur.getUTCDate())}`, score);
      cur.setUTCDate(cur.getUTCDate() + 1);
      guard += 1;
    }
  }

  // 2. Individual dates with context scoring
  const singleRe = /(20\d{2})\s*[/年.-]\s*(\d{1,2})\s*[/月.-]\s*(\d{1,2})\s*日?/g;
  let sm: RegExpExecArray | null;
  while ((sm = singleRe.exec(text)) !== null) {
    const y = Number(sm[1]);
    const mo = Number(sm[2]);
    const d = Number(sm[3]);
    if (mo < 1 || mo > 12 || d < 1 || d > 31) continue;
    const iso = `${y}-${pad2(mo)}-${pad2(d)}`;
    const ctx = text.slice(Math.max(0, sm.index - 55), Math.min(text.length, sm.index + sm[0].length + 55));
    const after = text.slice(sm.index, Math.min(text.length, sm.index + sm[0].length + 10));
    let score = 0;
    if (positiveCtx.test(ctx)) score += 5;
    if (weekdayCtx.test(after)) score += 3;
    if (negativeCtx.test(ctx)) score -= 10;
    addDate(iso, score);
  }

  const positive = Array.from(scored.entries())
    .filter(([, s]) => s > 0)
    .map(([d]) => d)
    .sort();
  if (positive.length > 0) return positive.slice(0, 20);

  return Array.from(scored.entries())
    .filter(([, s]) => s >= 0)
    .map(([d]) => d)
    .sort()
    .slice(0, 12);
};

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
    const performer = obj.performer ?? obj.actor;
    if (Array.isArray(performer)) {
      const names = performer
        .map((p) => (typeof p === "string" ? p : String((p as Record<string, unknown>)?.name ?? "")))
        .map(decodeHtmlEntities)
        .filter(Boolean);
      artist = formatCastSummary(names);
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

  const candidateDates = extractPerformanceDates(normalized);
  const todayIso = new Date().toISOString().slice(0, 10);
  const date = candidateDates.find((d) => d >= todayIso) ?? candidateDates[0] ?? "";
  const openMatch = normalized.match(/(?:開場|OPEN)\s*[:：]?\s*(\d{1,2}:\d{2})/i);
  const startMatch = normalized.match(/(?:開演|START)\s*[:：]?\s*(\d{1,2}:\d{2})/i);
  const venueMatch = normalized.match(/(?:会場|劇場|場所|開催場所|VENUE)\s*[:：]\s*([^\n\r。|｜]{2,60})/i);
  const artist = extractCastNames(normalized);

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
    artist,
    date,
    candidateDates,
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
  const combined = `${ogTitle}\n${ogDesc}\n${plainText.slice(0, 18000)}`;
  const textParsed = parseJapanEventText(combined, sourceUrl);

  const label = detectSourceLabel(sourceUrl);
  const title = cleanTitle(ld.title || ogTitle || htmlTitle || textParsed.title);
  const candidateDates = Array.from(
    new Set([ld.date, ...textParsed.candidateDates].filter((d): d is string => Boolean(d))),
  ).sort();
  const todayIso = new Date().toISOString().slice(0, 10);
  const date = ld.date || candidateDates.find((d) => d >= todayIso) || candidateDates[0] || "";

  return {
    sourceUrl,
    sourceLabel: label,
    title,
    artist: ld.artist || textParsed.artist,
    date,
    candidateDates,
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
