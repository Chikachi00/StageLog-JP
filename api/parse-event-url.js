const BLOCKED_HOSTS = new Set([
  "localhost",
  "127.0.0.1",
  "0.0.0.0",
  "::1",
  "169.254.169.254",
]);

function isPrivateIp(hostname) {
  if (BLOCKED_HOSTS.has(hostname.toLowerCase())) return true;
  if (/^(10\.|127\.|192\.168\.|172\.(1[6-9]|2\d|3[0-1])\.)/.test(hostname)) return true;
  if (hostname.endsWith(".local") || hostname.endsWith(".internal")) return true;
  return false;
}

function decodeHtmlEntities(str = "") {
  return str
    .replace(/&amp;/g, "&")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&quot;/g, '"')
    .replace(/&#39;|&apos;/g, "'")
    .replace(/&nbsp;/g, " ")
    .replace(/&#(\d+);/g, (_, n) => {
      const code = Number(n);
      return Number.isFinite(code) ? String.fromCharCode(code) : "";
    })
    .replace(/&#x([0-9a-fA-F]+);/g, (_, h) => {
      const code = parseInt(h, 16);
      return Number.isFinite(code) ? String.fromCharCode(code) : "";
    });
}

function pad2(n) {
  return String(n).padStart(2, "0");
}

function normalizeTime(raw) {
  if (!raw) return "";
  const m = raw.match(/(\d{1,2})\s*[:：時]\s*(\d{2})?/);
  if (!m) return "";
  const h = Number(m[1]);
  const min = m[2] ? Number(m[2]) : 0;
  if (h < 0 || h > 29 || min < 0 || min > 59) return "";
  return `${pad2(h % 24)}:${pad2(min)}`;
}

function normalizeFullWidth(text) {
  return text
    .replace(/[０-９]/g, (c) => String.fromCharCode(c.charCodeAt(0) - 0xfee0))
    .replace(/：/g, ":")
    .replace(/／/g, "/");
}

function htmlToStructuredLines(html) {
  // Keep block boundaries as newlines so key/value structures (dt/dd, th/td, headings) stay intact
  const cleaned = html
    .replace(/<script[\s\S]*?<\/script>/gi, "\n")
    .replace(/<style[\s\S]*?<\/style>/gi, "\n")
    .replace(/<noscript[\s\S]*?<\/noscript>/gi, "\n")
    .replace(/<svg[\s\S]*?<\/svg>/gi, "\n")
    .replace(/<nav[\s\S]*?<\/nav>/gi, "\n")
    .replace(/<footer[\s\S]*?<\/footer>/gi, "\n")
    .replace(/<!--[\s\S]*?-->/g, "\n")
    .replace(/<\/(tr|p|div|li|dt|dd|th|td|h[1-6]|section|article|header|footer)>/gi, "\n")
    .replace(/<br\s*\/?>/gi, "\n")
    .replace(/<[^>]+>/g, " ");

  return normalizeFullWidth(decodeHtmlEntities(cleaned))
    .replace(/\u3000/g, " ")
    .replace(/[ \t\r]+/g, " ")
    .split("\n")
    .map((line) => line.trim())
    .filter((line) => line.length > 0)
    .join("\n");
}

function extractMeta(html, prop) {
  const escaped = prop.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  const r1 = new RegExp(`<meta[^>]+(?:property|name)=["']${escaped}["'][^>]+content=["']([^"']+)["']`, "i");
  const r2 = new RegExp(`<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']${escaped}["']`, "i");
  return decodeHtmlEntities((html.match(r1)?.[1] || html.match(r2)?.[1] || "").trim());
}

function extractHtmlTitle(html) {
  return decodeHtmlEntities((html.match(/<title[^>]*>([\s\S]*?)<\/title>/i)?.[1] || "").replace(/\s+/g, " ").trim());
}

function cleanSiteSuffix(title) {
  return title
    .replace(/\s*[|｜\-–—]\s*(イープラス|e\+|チケットぴあ|ローチケ|ローソンチケット|LivePocket|ZAIKO|公式サイト|公式|Official).*$/i, "")
    .trim();
}

function extractJsonLdEvent(html) {
  const blocks = [...html.matchAll(/<script[^>]*type=["']application\/ld\+json["'][^>]*>([\s\S]*?)<\/script>/gi)];
  const findEvent = (node) => {
    if (!node || typeof node !== "object") return null;
    if (Array.isArray(node)) {
      for (const item of node) {
        const found = findEvent(item);
        if (found) return found;
      }
      return null;
    }
    const typeVal = String(node["@type"] || "");
    if (/Event/i.test(typeVal)) return node;
    if (Array.isArray(node["@graph"])) return findEvent(node["@graph"]);
    return null;
  };

  for (const match of blocks) {
    try {
      const parsed = JSON.parse(match[1].trim());
      const ev = findEvent(parsed);
      if (!ev) continue;
      const startIso = String(ev.startDate || "");
      const dateMatch = startIso.match(/(\d{4}-\d{2}-\d{2})/);
      const timeMatch = startIso.match(/T(\d{2}:\d{2})/);
      const loc = ev.location && typeof ev.location === "object" ? ev.location : {};
      const addr = loc.address && typeof loc.address === "object" ? loc.address : {};
      const performerList = Array.isArray(ev.performer) ? ev.performer : ev.performer ? [ev.performer] : [];
      const artists = performerList
        .map((p) => (typeof p === "string" ? p : p?.name || ""))
        .filter(Boolean);
      return {
        title: String(ev.name || "").trim(),
        artist: artists.slice(0, 8).join(" / "),
        date: dateMatch ? dateMatch[1] : "",
        startTime: timeMatch ? timeMatch[1] : "",
        doorsOpenTime: "",
        venueName: String(loc.name || "").trim(),
        city: String(addr.addressLocality || addr.addressRegion || "").trim(),
      };
    } catch {
      // ignore invalid JSON-LD
    }
  }
  return null;
}

function extractKeyValueFromHtml(html, keyPattern) {
  // Match <th>key</th><td>value</td> or <dt>key</dt><dd>value</dd>
  const tableRegex = new RegExp(
    `<(?:th|dt)[^>]*>[^<]*(?:${keyPattern})[^<]*<\\/(?:th|dt)>\\s*<(?:td|dd)[^>]*>([\\s\\S]{1,500}?)<\\/(?:td|dd)>`,
    "i",
  );
  const m = html.match(tableRegex);
  if (!m) return "";
  return decodeHtmlEntities(m[1].replace(/<br\s*\/?>/gi, " / ").replace(/<[^>]+>/g, " "))
    .replace(/\u3000/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

function extractLabeledValue(linesText, labelRegex) {
  const lines = linesText.split("\n");
  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    const inlineMatch = line.match(
      new RegExp(`^[■◆●★▼・【\\[<＜\\s]*(?:${labelRegex})[】\\]>＞\\s]*[:：]?\\s*(.{2,100})$`, "i"),
    );
    if (inlineMatch) {
      const val = inlineMatch[1].trim();
      if (val.length >= 2 && !/^(について|一覧|情報|詳細|はこちら|を見る)$/.test(val)) {
        return val;
      }
    }
    const headerOnly = line.match(new RegExp(`^[■◆●★▼・【\\[<＜\\s]*(?:${labelRegex})[】\\]>＞\\s:：]*$`, "i"));
    if (headerOnly && i + 1 < lines.length) {
      const next = lines[i + 1].trim();
      if (next.length >= 2 && next.length <= 120) {
        return next;
      }
    }
  }
  return "";
}

function expandDateRange(startIso, endIso, maxDays = 60) {
  const startDt = new Date(`${startIso}T00:00:00Z`);
  const endDt = new Date(`${endIso}T00:00:00Z`);
  if (Number.isNaN(startDt.getTime()) || Number.isNaN(endDt.getTime())) return [];
  const diffDays = Math.round((endDt - startDt) / 86400000);
  if (diffDays < 0 || diffDays > maxDays) return [];
  const out = [];
  for (let i = 0; i <= diffDays; i++) {
    const dt = new Date(startDt.getTime() + i * 86400000);
    out.push(`${dt.getUTCFullYear()}-${pad2(dt.getUTCMonth() + 1)}-${pad2(dt.getUTCDate())}`);
  }
  return out;
}

function extractPerformanceDates(rawText) {
  const text = normalizeFullWidth(rawText);
  const scored = new Map();
  const addDate = (iso, score) => {
    const prev = scored.get(iso) ?? -999;
    if (score > prev) scored.set(iso, score);
  };

  const negativeRe = /(お知らせ|NEWS|更新|公開|掲載|発売|受付|抽選|締切|先行|販売|当落|入金|発券|申込|応募|物販|グッズ|Copyright|©|配信期間|アーカイブ)/i;
  const positiveRe = /(公演|日程|日時|開催|開場|開演|OPEN|START|DAY\s*\d|マチネ|ソワレ|SCHEDULE|DATE|公演期間|スケジュール|東京公演|大阪公演|愛知公演|福岡公演|千秋楽|初日)/i;

  const scoreContext = (idx) => {
    // Immediate line / ±28 chars has strongest signal (especially for disqualifying lottery/news dates)
    const lineStart = Math.max(0, text.lastIndexOf("\n", idx) + 1);
    const lineEndIdx = text.indexOf("\n", idx);
    const lineEnd = lineEndIdx === -1 ? text.length : lineEndIdx;
    const sameLine = text.slice(lineStart, lineEnd);
    const nearCtx = text.slice(Math.max(0, idx - 32), Math.min(text.length, idx + 48));
    const wideCtx = text.slice(Math.max(0, idx - 90), Math.min(text.length, idx + 90));

    let score = 0;
    if (negativeRe.test(sameLine) || negativeRe.test(nearCtx)) return -15;
    if (positiveRe.test(sameLine)) score += 8;
    else if (positiveRe.test(wideCtx)) score += 5;
    if (/[（(][月火水木金土日](?:・祝)?[)）]/.test(nearCtx)) score += 3;
    if (negativeRe.test(wideCtx)) score -= 4;
    return score;
  };

  // 1) Full-year ranges: 2026年5月3日(日)～2026年5月17日(日) / 2026年5月3日(日)～5月17日(日) / 2026.5.3～17
  const fullRangeRegex =
    /(20\d{2})\s*[年./\-]\s*(\d{1,2})\s*[月./\-]\s*(\d{1,2})\s*日?(?:\s*[（(][^）)]{1,6}[)）])?\s*[〜～~\-–—]\s*(?:(20\d{2})\s*[年./\-]\s*)?(?:(\d{1,2})\s*[月./\-]\s*)?(\d{1,2})\s*日?(?:\s*[（(][^）)]{1,6}[)）])?/g;
  const fullDates = [];
  for (const m of text.matchAll(fullRangeRegex)) {
    const sy = Number(m[1]);
    const sm = Number(m[2]);
    const sd = Number(m[3]);
    const ey = m[4] ? Number(m[4]) : sy;
    const em = m[5] ? Number(m[5]) : sm;
    const ed = Number(m[6]);
    const sc = scoreContext(m.index ?? 0);
    if (sc < 0) continue;
    const startIso = `${sy}-${pad2(sm)}-${pad2(sd)}`;
    const resolvedEy = !m[4] && em < sm ? sy + 1 : ey;
    const endIso = `${resolvedEy}-${pad2(em)}-${pad2(ed)}`;
    const expanded = expandDateRange(startIso, endIso, 60);
    for (const iso of expanded) {
      addDate(iso, sc + 4);
    }
    if (expanded.length > 0) {
      fullDates.push({ y: sy, mo: sm, d: sd, index: m.index ?? 0, score: sc + 4 });
    }
  }

  // 2) Individual full dates: 2026年5月3日 / 2026.05.03 / 2026/5/3
  const fullDateRegex = /(20\d{2})\s*[年./\-]\s*(\d{1,2})\s*[月./\-]\s*(\d{1,2})\s*日?/g;
  for (const m of text.matchAll(fullDateRegex)) {
    const y = Number(m[1]);
    const mo = Number(m[2]);
    const d = Number(m[3]);
    if (mo >= 1 && mo <= 12 && d >= 1 && d <= 31) {
      const iso = `${y}-${pad2(mo)}-${pad2(d)}`;
      const sc = scoreContext(m.index ?? 0);
      addDate(iso, sc);
      fullDates.push({ y, mo, d, index: m.index ?? 0, score: sc });
    }
  }

  // Infer anchor year from highest-scoring performance date or explicit year heading
  const anchorYear =
    fullDates.filter((d) => d.score >= 0).sort((a, b) => b.score - a.score)[0]?.y ||
    Number(text.match(/(202\d)\s*年/)?.[1]) ||
    new Date().getFullYear();

  // 3) Yearless M/D ranges (very common on stage-play schedules: 5月3日(日)～5月17日(日) or 5/3(日)～17(日))
  const mdRangeRegex =
    /(?:^|[^\d])(\d{1,2})\s*[月/]\s*(\d{1,2})\s*日?(?:\s*[（(][月火水木金土日](?:・祝)?[)）])?\s*[〜～~\-–—]\s*(?:(\d{1,2})\s*[月/]\s*)?(\d{1,2})\s*日?(?:\s*[（(][月火水木金土日](?:・祝)?[)）])?/g;
  for (const m of text.matchAll(mdRangeRegex)) {
    const sm = Number(m[1]);
    const sd = Number(m[2]);
    const em = m[3] ? Number(m[3]) : sm;
    const ed = Number(m[4]);
    if (sm < 1 || sm > 12 || sd < 1 || sd > 31 || em < 1 || em > 12 || ed < 1 || ed > 31) continue;
    const sc = scoreContext(m.index ?? 0);
    if (sc < 0) continue;
    const startIso = `${anchorYear}-${pad2(sm)}-${pad2(sd)}`;
    const endYear = em < sm ? anchorYear + 1 : anchorYear;
    const endIso = `${endYear}-${pad2(em)}-${pad2(ed)}`;
    for (const iso of expandDateRange(startIso, endIso, 60)) {
      addDate(iso, sc + 3);
    }
  }

  // 4) Single yearless M/D with Japanese weekday: 5月3日(日) or 5/3(日)
  const mdRegex = /(?:^|[^\d])(\d{1,2})\s*[月/]\s*(\d{1,2})\s*日?\s*[（(][月火水木金土日](?:・祝)?[)）]/g;
  for (const m of text.matchAll(mdRegex)) {
    const mo = Number(m[1]);
    const d = Number(m[2]);
    if (mo >= 1 && mo <= 12 && d >= 1 && d <= 31) {
      const sc = scoreContext(m.index ?? 0);
      if (sc < 0) continue;
      const iso = `${anchorYear}-${pad2(mo)}-${pad2(d)}`;
      addDate(iso, sc + 2);
    }
  }

  const positive = [...scored.entries()].filter(([, sc]) => sc >= 2).sort((a, b) => b[1] - a[1]);
  const chosen = positive.length > 0 ? positive : [...scored.entries()].filter(([, sc]) => sc >= 0).sort((a, b) => b[1] - a[1]).slice(0, 6);
  return [...new Set(chosen.map(([iso]) => iso))].sort();
}

function extractTimes(text) {
  let doorsOpenTime = "";
  let startTime = "";

  // Pattern A: 開場 17:00 / OPEN 17:00 / 開場 17時00分
  const openAfter = text.match(/(?:開場|OPEN|Open)\s*[:：]?\s*(\d{1,2}\s*[:：時]\s*\d{2})/);
  // Pattern B: 17:00開場 / 17:00 OPEN / 17時00分開場
  const openBefore = text.match(/(\d{1,2}\s*[:：時]\s*\d{2})\s*分?\s*(?:開場|OPEN|Open)/);
  doorsOpenTime = normalizeTime(openAfter?.[1] || openBefore?.[1] || "");

  // Pattern A: 開演 18:00 / START 18:00 / 開演 18時00分
  const startAfter = text.match(/(?:開演|START|Start)\s*[:：]?\s*(\d{1,2}\s*[:：時]\s*\d{2})/);
  // Pattern B: 18:00開演 / 18:00 START / 18時00分開演
  const startBefore = text.match(/(\d{1,2}\s*[:：時]\s*\d{2})\s*分?\s*(?:開演|START|Start)/);
  startTime = normalizeTime(startAfter?.[1] || startBefore?.[1] || "");

  // Pattern C: 17:00 / 18:00 right next to 開場/開演
  if (!doorsOpenTime && !startTime) {
    const pair = text.match(/(?:開場\s*[/／]\s*開演|OPEN\s*[/／]\s*START)[^0-9]{0,12}(\d{1,2}:\d{2})\s*[/／]\s*(\d{1,2}:\d{2})/i);
    if (pair) {
      doorsOpenTime = normalizeTime(pair[1]);
      startTime = normalizeTime(pair[2]);
    }
  }

  // Pattern D: 昼公演 / 夜公演 / マチネ / ソワレ
  if (!startTime) {
    const stageTime = text.match(/(?:昼公演|夜公演|マチネ|ソワレ|1部|2部|公演時間)\s*[:：]?\s*(\d{1,2}\s*[:：時]\s*\d{2})/);
    if (stageTime) startTime = normalizeTime(stageTime[1]);
  }

  return { doorsOpenTime, startTime };
}

function extractCastNames(html, linesText) {
  const fromTable = extractKeyValueFromHtml(html, "出演|出演者|キャスト|CAST|アーティスト|Artist|Actor");
  const fromLabel = extractLabeledValue(linesText, "出演|出演者|キャスト|CAST|アーティスト|Artist|STARS");
  const raw = fromTable || fromLabel;
  if (!raw) return "";

  const cleaned = raw
    .replace(/(?:ほか|他|など|※.*|詳細は.*|敬称略)/g, "")
    .replace(/[（(][^）)]{1,20}[)）]/g, "")
    .split(/[/／、,，・\n]+/)
    .map((s) => s.trim())
    .filter((s) => s.length >= 2 && s.length <= 24 && !/^(出演|キャスト|CAST|日時|会場|チケット)$/i.test(s));

  return [...new Set(cleaned)].slice(0, 8).join(" / ");
}

function extractVenueName(html, linesText) {
  const fromTable = extractKeyValueFromHtml(html, "会場|劇場|開催場所|場所|公演場所|VENUE|PLACE");
  const fromLabel = extractLabeledValue(linesText, "会場|劇場|開催場所|場所|公演場所|VENUE|PLACE");
  const raw = (fromTable || fromLabel)
    .replace(/^(?:〒\d{3}-\d{4}\s*)/, "")
    .split(/\s*(?:※|住所|アクセス|地図|MAP|〒|http|https)/i)[0]
    .trim();
  return raw.slice(0, 60);
}

async function decodeHtmlResponse(response) {
  const buf = await response.arrayBuffer();
  const contentType = response.headers.get("content-type") || "";
  const headerCharset = contentType.match(/charset=([^;\s]+)/i)?.[1]?.trim().toLowerCase() || "";

  let charset = headerCharset;
  if (!charset) {
    // Peek first 2KB as ASCII/Latin-1 to read <meta charset=...>
    const headLatin = new TextDecoder("latin1").decode(buf.slice(0, 2048));
    const metaCharset =
      headLatin.match(/<meta[^>]+charset=["']?\s*([a-zA-Z0-9._-]+)/i)?.[1]?.trim().toLowerCase() || "";
    charset = metaCharset;
  }

  let normalized = "utf-8";
  if (/shift[_-]?jis|sjis|x-sjis|windows-31j|ms932/.test(charset)) {
    normalized = "shift_jis";
  } else if (/euc[_-]?jp/.test(charset)) {
    normalized = "euc-jp";
  }

  try {
    return new TextDecoder(normalized, { fatal: false }).decode(buf).slice(0, 350000);
  } catch {
    return new TextDecoder("utf-8", { fatal: false }).decode(buf).slice(0, 350000);
  }
}

function isAntiBotBlockPage(text) {
  if (!text) return true;
  const trimmed = text.trim();
  if (trimmed.length < 40) return true;
  if (
    trimmed.length < 1800 &&
    /(Just a moment\.\.\.|Access Denied|Attention Required!|Cloudflare|Checking your browser|403 Forbidden|Enable JavaScript and cookies to continue|Pardon Our Interruption)/i.test(
      trimmed,
    )
  ) {
    return true;
  }
  return false;
}

async function fetchJinaMarkdown(url, timeoutMs = 3200) {
  if (timeoutMs < 600) return "";
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const r = await fetch(`https://r.jina.ai/${url}`, {
      signal: controller.signal,
      headers: {
        Accept: "text/plain",
        "X-Return-Format": "markdown",
      },
    });
    if (!r.ok) return "";
    const md = (await r.text()).slice(0, 24000);
    return isAntiBotBlockPage(md) ? "" : md;
  } catch {
    return "";
  } finally {
    clearTimeout(timer);
  }
}

let cachedGeminiModel = "";

async function discoverFlashModel(apiKey, signal) {
  try {
    const res = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models?key=${encodeURIComponent(apiKey)}&pageSize=100`,
      { method: "GET", signal },
    );
    if (!res.ok) return "";
    const data = await res.json();
    const models = Array.isArray(data?.models) ? data.models : [];
    const candidates = models
      .filter((m) => {
        const name = String(m?.name || "").toLowerCase();
        const methods = Array.isArray(m?.supportedGenerationMethods) ? m.supportedGenerationMethods : [];
        return (
          methods.includes("generateContent") &&
          name.includes("gemini") &&
          name.includes("flash") &&
          !/(tts|image|audio|video|embedding|live|robotics|computer-use|exp)/.test(name)
        );
      })
      .map((m) => String(m.name).replace(/^models\//, ""));

    // Prefer gemini-flash-latest, then highest version flash (non-lite first, then lite)
    const latest = candidates.find((n) => n === "gemini-flash-latest");
    if (latest) return latest;
    const sorted = candidates.sort((a, b) => {
      const aLite = a.includes("lite") ? 1 : 0;
      const bLite = b.includes("lite") ? 1 : 0;
      if (aLite !== bLite) return aLite - bLite;
      return b.localeCompare(a, undefined, { numeric: true });
    });
    return sorted[0] || "";
  } catch {
    return "";
  }
}

async function callGeminiModel(apiKey, modelName, prompt, signal, useThinkingBudget = true) {
  const generationConfig = {
    temperature: 0.1,
    responseMimeType: "application/json",
  };
  if (useThinkingBudget) {
    generationConfig.thinkingConfig = { thinkingBudget: 0 };
  }
  return fetch(
    `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(modelName)}:generateContent?key=${encodeURIComponent(apiKey)}`,
    {
      method: "POST",
      signal,
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        contents: [{ parts: [{ text: prompt }] }],
        generationConfig,
      }),
    },
  );
}

function buildGeminiContext(rawText, maxChars = 18000) {
  const text = normalizeFullWidth(rawText);
  if (text.length <= maxChars) return text;

  const chunks = [];
  const ranges = [[0, Math.min(3600, text.length)]];
  const anchorRe = /(?:公演日程|公演期間|公演概要|スケジュール|開催日時|日時|会場|劇場|出演|キャスト|開演|開場|東京公演|大阪公演|SCHEDULE|TICKET|VENUE|CAST)/gi;
  for (const m of text.matchAll(anchorRe)) {
    const idx = m.index ?? 0;
    const s = Math.max(0, idx - 300);
    const e = Math.min(text.length, idx + 1500);
    ranges.push([s, e]);
    if (ranges.length >= 16) break;
  }

  // Merge overlapping intervals
  ranges.sort((a, b) => a[0] - b[0]);
  const merged = [];
  for (const [s, e] of ranges) {
    if (merged.length === 0 || s > merged[merged.length - 1][1]) {
      merged.push([s, e]);
    } else {
      merged[merged.length - 1][1] = Math.max(merged[merged.length - 1][1], e);
    }
  }

  let total = 0;
  for (const [s, e] of merged) {
    if (total >= maxChars) break;
    const piece = text.slice(s, Math.min(e, s + (maxChars - total)));
    chunks.push(piece);
    total += piece.length;
  }
  return chunks.join("\n...\n");
}

async function extractWithGemini(url, pageText, timeoutMs = 4800) {
  const apiKey = (process.env.GEMINI_API_KEY || process.env.GOOGLE_AI_API_KEY || "").trim();
  if (!apiKey) return { result: null, status: "no-key", model: "" };
  if (timeoutMs < 900) return { result: null, status: "budget-skip", model: "" };

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const focusedContent = buildGeminiContext(pageText, 18000);
    const prompt = `You are a Japanese live concert & stage-play (舞台・ミュージカル) event data extractor.
Extract structured event details from the following webpage text (${url}).
Rules:
1. "dates": array of actual performance dates in YYYY-MM-DD format.
2. "dateRanges": array of [startDate, endDate] pairs (YYYY-MM-DD) for multi-day stage play runs (e.g. 2026年5月3日〜5月17日 -> [["2026-05-03","2026-05-17"]], or Tokyo + Osaka runs -> two pairs). If a M/D date omits the year, infer the year from the page's event/header year.
3. STRICTLY EXCLUDE news/article post dates (お知らせ/NEWS/更新日), ticket sale/lottery/application/payment deadlines (発売日/先行/抽選/受付/締切/当落/入金/発券), merchandise dates, and copyright years.
4. "artist": main artist, band, idol group, or for stage plays / ensembles join up to 8 key cast names with " / ".
5. "venueName": official Japanese venue/theater name (e.g. 東京ドーム, Zepp DiverCity (TOKYO), 天王洲 銀河劇場), without postal code or address clutter.
6. "doorsOpenTime" and "startTime": 24-hour HH:mm format (empty string if not found).
7. Return ONLY valid JSON with keys: title, artist, dates, dateRanges, doorsOpenTime, startTime, venueName, city.

Webpage content:
${focusedContent}`;

    let modelName = cachedGeminiModel || "gemini-flash-latest";
    let res = await callGeminiModel(apiKey, modelName, prompt, controller.signal, true);

    if (res.status === 400) {
      res = await callGeminiModel(apiKey, modelName, prompt, controller.signal, false);
    }

    if ((res.status === 404 || res.status === 429 || res.status === 503) && modelName !== "gemini-flash-lite-latest") {
      modelName = "gemini-flash-lite-latest";
      res = await callGeminiModel(apiKey, modelName, prompt, controller.signal, true);
      if (res.status === 400) {
        res = await callGeminiModel(apiKey, modelName, prompt, controller.signal, false);
      }
    }

    if (res.status === 404 || res.status === 429 || res.status === 503) {
      const discovered = await discoverFlashModel(apiKey, controller.signal);
      if (discovered && discovered !== modelName) {
        modelName = discovered;
        res = await callGeminiModel(apiKey, modelName, prompt, controller.signal, true);
        if (res.status === 400) {
          res = await callGeminiModel(apiKey, modelName, prompt, controller.signal, false);
        }
      }
    }

    if (!res.ok) return { result: null, status: `http-${res.status}`, model: modelName };
    cachedGeminiModel = modelName;
    const data = await res.json();
    const parts = Array.isArray(data?.candidates?.[0]?.content?.parts) ? data.candidates[0].content.parts : [];
    const rawJson = parts.find((p) => p && !p.thought && typeof p.text === "string")?.text || parts[0]?.text;
    if (!rawJson) return { result: null, status: "empty-response", model: modelName };
    const cleanedJson = rawJson.trim().replace(/^```(?:json)?\s*/i, "").replace(/\s*```$/i, "");
    const parsed = JSON.parse(cleanedJson);
    const directDates = Array.isArray(parsed.dates)
      ? parsed.dates.filter((d) => typeof d === "string" && /^\d{4}-\d{2}-\d{2}$/.test(d))
      : [];
    const rangeDates = Array.isArray(parsed.dateRanges)
      ? parsed.dateRanges.flatMap((pair) => {
          if (
            Array.isArray(pair) &&
            pair.length >= 2 &&
            typeof pair[0] === "string" &&
            typeof pair[1] === "string" &&
            /^\d{4}-\d{2}-\d{2}$/.test(pair[0]) &&
            /^\d{4}-\d{2}-\d{2}$/.test(pair[1])
          ) {
            return expandDateRange(pair[0], pair[1], 60);
          }
          return [];
        })
      : [];
    const dates = [...new Set([...directDates, ...rangeDates])].sort();
    return {
      status: "ok",
      model: modelName,
      result: {
        title: String(parsed.title || "").trim(),
        artist: String(parsed.artist || "").trim(),
        dates,
        doorsOpenTime: normalizeTime(String(parsed.doorsOpenTime || "")),
        startTime: normalizeTime(String(parsed.startTime || "")),
        venueName: String(parsed.venueName || "").trim(),
        city: String(parsed.city || "").trim(),
      },
    };
  } catch (err) {
    const isAbort = err instanceof Error && err.name === "AbortError";
    return { result: null, status: isAbort ? "timeout" : "error", model: cachedGeminiModel };
  } finally {
    clearTimeout(timer);
  }
}

async function resolveVenueWithGooglePlaces(venueName, city, timeoutMs = 2200) {
  const apiKey = process.env.GOOGLE_PLACES_API_KEY || process.env.GOOGLE_MAPS_API_KEY;
  if (!apiKey || !venueName || venueName.length < 2 || timeoutMs < 400) return null;

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const query = city ? `${venueName} ${city}` : venueName;
    const res = await fetch("https://places.googleapis.com/v1/places:searchText", {
      method: "POST",
      signal: controller.signal,
      headers: {
        "Content-Type": "application/json",
        "X-Goog-Api-Key": apiKey,
        "X-Goog-FieldMask": "places.id,places.displayName,places.location,places.addressComponents",
      },
      body: JSON.stringify({
        textQuery: query,
        languageCode: "ja",
        regionCode: "JP",
        maxResultCount: 1,
      }),
    });
    if (!res.ok) return null;
    const data = await res.json();
    const place = data?.places?.[0];
    if (!place?.location) return null;
    const comps = Array.isArray(place.addressComponents) ? place.addressComponents : [];
    const pick = (types) => comps.find((c) => Array.isArray(c?.types) && types.some((t) => c.types.includes(t)))?.longText || "";
    return {
      venueId: place.id ? `gplace:${place.id}` : "",
      venueName: place.displayName?.text || venueName,
      city: pick(["locality", "sublocality_level_1", "administrative_area_level_1"]) || city,
      latitude: place.location.latitude,
      longitude: place.location.longitude,
    };
  } catch {
    return null;
  } finally {
    clearTimeout(timer);
  }
}

export default async function handler(req, res) {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type");
  res.setHeader("Cache-Control", "no-store");

  if (req.method === "OPTIONS") {
    return res.status(204).end();
  }

  if (req.method !== "GET" && req.method !== "POST") {
    return res.status(405).json({ error: "Method not allowed" });
  }

  const rawUrl =
    req.method === "POST"
      ? typeof req.body === "string"
        ? JSON.parse(req.body || "{}").url
        : req.body?.url
      : req.query?.url;

  if (!rawUrl || typeof rawUrl !== "string") {
    return res.status(400).json({ error: "Missing url parameter" });
  }

  const sanitizedRawUrl = rawUrl
    .trim()
    .replace(/[】」』）)>、。.,;!?]+$/g, "");

  let parsedUrl;
  try {
    parsedUrl = new URL(sanitizedRawUrl);
  } catch {
    return res.status(400).json({ error: "Invalid URL format" });
  }

  if (parsedUrl.protocol !== "http:" && parsedUrl.protocol !== "https:") {
    return res.status(400).json({ error: "Only http/https URLs are supported" });
  }

  if (isPrivateIp(parsedUrl.hostname)) {
    return res.status(403).json({ error: "Blocked target host" });
  }

  // Strict 8.8s budget so Vercel Hobby 10s limit never returns 504 FUNCTION_INVOCATION_TIMEOUT
  const startedAt = Date.now();
  const remainingMs = () => Math.max(0, 8800 - (Date.now() - startedAt));

  const upstreamController = new AbortController();
  const upstreamTimeout = setTimeout(() => upstreamController.abort(), 3800);

  try {
    let finalUrl = parsedUrl.toString();
    let html = "";

    try {
      const upstream = await fetch(finalUrl, {
        method: "GET",
        redirect: "follow",
        signal: upstreamController.signal,
        headers: {
          "User-Agent":
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36",
          Accept: "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
          "Accept-Language": "ja,zh-CN;q=0.9,en;q=0.8",
        },
      });
      if (upstream.ok) {
        finalUrl = upstream.url || finalUrl;
        const decoded = await decodeHtmlResponse(upstream);
        if (!isAntiBotBlockPage(htmlToStructuredLines(decoded))) {
          html = decoded;
        }
      }
    } catch {
      // will fall back to Jina Reader below
    } finally {
      clearTimeout(upstreamTimeout);
    }

    const structuredFromHtml = html ? htmlToStructuredLines(html) : "";
    const ld = html ? extractJsonLdEvent(html) : null;
    const ogTitle = html ? cleanSiteSuffix(extractMeta(html, "og:title") || extractHtmlTitle(html)) : "";

    // Heuristic pass on raw HTML
    let heuristicDates = extractPerformanceDates(structuredFromHtml);
    let heuristicTimes = extractTimes(structuredFromHtml);
    let heuristicVenue = ld?.venueName || extractVenueName(html, structuredFromHtml);
    let heuristicArtist = ld?.artist || extractCastNames(html, structuredFromHtml);

    // If page looks JS-rendered or missed core fields (especially performance dates), render via free Jina Reader SPA proxy
    let combinedText = structuredFromHtml;
    const needsSpaRender =
      structuredFromHtml.length < 400 ||
      heuristicDates.length === 0 ||
      (!heuristicTimes.startTime && !heuristicVenue);

    if (needsSpaRender && remainingMs() > 3400) {
      const jinaMd = await fetchJinaMarkdown(finalUrl, Math.min(3200, remainingMs() - 2800));
      if (jinaMd.length > 150) {
        combinedText = `${jinaMd}\n\n${structuredFromHtml}`.trim();
        if (heuristicDates.length === 0) heuristicDates = extractPerformanceDates(jinaMd);
        if (!heuristicTimes.doorsOpenTime || !heuristicTimes.startTime) {
          const jt = extractTimes(jinaMd);
          heuristicTimes = {
            doorsOpenTime: heuristicTimes.doorsOpenTime || jt.doorsOpenTime,
            startTime: heuristicTimes.startTime || jt.startTime,
          };
        }
        if (!heuristicVenue) heuristicVenue = extractVenueName("", jinaMd);
        if (!heuristicArtist) heuristicArtist = extractCastNames("", jinaMd);
      }
    }

    // Optional Gemini Flash AI structured extraction (auto-activates when GEMINI_API_KEY is set)
    const aiExtraction =
      combinedText.length > 60
        ? await extractWithGemini(finalUrl, combinedText, Math.min(4800, remainingMs() - 1000))
        : { result: null, status: "short-text", model: "" };
    const aiResult = aiExtraction.result;

    // Trust Gemini dates exclusively when present so dirty heuristic/news/lottery dates never pollute the result
    const aiDates = aiResult?.dates?.length ? aiResult.dates : [];
    const allDates = aiDates.length > 0
      ? [...new Set(aiDates)].sort()
      : [
          ...new Set([
            ...(ld?.date ? [ld.date] : []),
            ...heuristicDates,
          ]),
        ].sort();

    const today = new Date().toISOString().slice(0, 10);
    const chosenDate = allDates.find((d) => d >= today) || allDates[0] || "";

    const rawVenueName = aiResult?.venueName || heuristicVenue || "";
    const rawCity = aiResult?.city || ld?.city || "";

    // Enrich extracted venue with Google Places exact coordinates + Japanese name
    const geoVenue = rawVenueName
      ? await resolveVenueWithGooglePlaces(rawVenueName, rawCity, Math.min(2200, remainingMs() - 200))
      : null;

    const parsed = {
      title: aiResult?.title || ld?.title || ogTitle || "",
      artist: aiResult?.artist || heuristicArtist || "",
      date: chosenDate,
      candidateDates: allDates,
      doorsOpenTime: aiResult?.doorsOpenTime || heuristicTimes.doorsOpenTime || "",
      startTime: aiResult?.startTime || ld?.startTime || heuristicTimes.startTime || "",
      venueId: geoVenue?.venueId || "",
      venueName: geoVenue?.venueName || rawVenueName,
      city: geoVenue?.city || rawCity,
      latitude: geoVenue?.latitude ?? null,
      longitude: geoVenue?.longitude ?? null,
      parserMode: aiResult ? "gemini" : needsSpaRender ? "spa-structured" : "structured",
      aiStatus: aiExtraction.status,
      aiModel: aiExtraction.model || "",
      blockedBySite: combinedText.length < 60,
    };

    return res.status(200).json({
      url: finalUrl,
      html: html.slice(0, 180000),
      parsed,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Failed to fetch target page";
    return res.status(502).json({ error: message });
  } finally {
    clearTimeout(upstreamTimeout);
  }
}
