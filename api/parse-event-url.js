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

function htmlToStructuredLines(html) {
  // Keep block boundaries as newlines so key/value structures (dt/dd, th/td, headings) stay intact
  const cleaned = html
    .replace(/<script[\s\S]*?<\/script>/gi, "\n")
    .replace(/<style[\s\S]*?<\/style>/gi, "\n")
    .replace(/<noscript[\s\S]*?<\/noscript>/gi, "\n")
    .replace(/<!--[\s\S]*?-->/g, "\n")
    .replace(/<\/(tr|p|div|li|dt|dd|th|td|h[1-6]|section|article|header|footer)>/gi, "\n")
    .replace(/<br\s*\/?>/gi, "\n")
    .replace(/<[^>]+>/g, " ");

  return decodeHtmlEntities(cleaned)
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

function extractPerformanceDates(text) {
  const scored = new Map();
  const addDate = (iso, score) => {
    const prev = scored.get(iso) ?? -999;
    if (score > prev) scored.set(iso, score);
  };

  const scoreContext = (idx) => {
    const start = Math.max(0, idx - 60);
    const end = Math.min(text.length, idx + 80);
    const ctx = text.slice(start, end);
    let score = 0;
    if (/(公演|日程|日時|開催|開場|開演|OPEN|START|DAY\s*\d|マチネ|ソワレ|SCHEDULE|DATE|公演期間)/i.test(ctx)) score += 6;
    if (/[（(][月火水木金土日](?:・祝)?[)）]/.test(ctx)) score += 3;
    if (/(お知らせ|NEWS|更新|公開|発売|受付|抽選|締切|先行|販売|当落|入金|Copyright|©)/i.test(ctx)) score -= 6;
    return score;
  };

  const fullDateRegex = /(20\d{2})\s*[年./\-]\s*(\d{1,2})\s*[月./\-]\s*(\d{1,2})\s*日?/g;
  const fullDates = [];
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

  // Multi-day ranges like 2026年5月3日(日)～5月6日(水) or 2026年5月3日～6日
  const rangeRegex =
    /(20\d{2})\s*[年./\-]\s*(\d{1,2})\s*[月./\-]\s*(\d{1,2})\s*日?(?:\s*[（(][^）)]{1,6}[)）])?\s*[〜～~\-–—]\s*(?:(\d{1,2})\s*[月./\-]\s*)?(\d{1,2})\s*日?/g;
  for (const m of text.matchAll(rangeRegex)) {
    const y = Number(m[1]);
    const sm = Number(m[2]);
    const sd = Number(m[3]);
    const em = m[4] ? Number(m[4]) : sm;
    const ed = Number(m[5]);
    const sc = scoreContext(m.index ?? 0) + 3;
    const startDt = new Date(Date.UTC(y, sm - 1, sd));
    const endDt = new Date(Date.UTC(y, em - 1, ed));
    const diffDays = Math.round((endDt - startDt) / 86400000);
    if (diffDays >= 0 && diffDays <= 21) {
      for (let i = 0; i <= diffDays; i++) {
        const dt = new Date(startDt.getTime() + i * 86400000);
        const iso = `${dt.getUTCFullYear()}-${pad2(dt.getUTCMonth() + 1)}-${pad2(dt.getUTCDate())}`;
        addDate(iso, sc);
      }
    }
  }

  // Month/Day without year when a clear year anchor exists in the page
  const anchorYear =
    fullDates.sort((a, b) => b.score - a.score)[0]?.y ||
    Number(text.match(/(202\d)\s*年/)?.[1]) ||
    new Date().getFullYear();

  const mdRegex = /(?:^|[^\d])(\d{1,2})\s*[月/]\s*(\d{1,2})\s*日?\s*[（(][月火水木金土日](?:・祝)?[)）]/g;
  for (const m of text.matchAll(mdRegex)) {
    const mo = Number(m[1]);
    const d = Number(m[2]);
    if (mo >= 1 && mo <= 12 && d >= 1 && d <= 31) {
      const iso = `${anchorYear}-${pad2(mo)}-${pad2(d)}`;
      addDate(iso, scoreContext(m.index ?? 0) + 2);
    }
  }

  const positive = [...scored.entries()].filter(([, sc]) => sc >= 1).sort((a, b) => b[1] - a[1]);
  const chosen = positive.length > 0 ? positive : [...scored.entries()].sort((a, b) => b[1] - a[1]).slice(0, 6);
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

async function fetchJinaMarkdown(url) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 7000);
  try {
    const r = await fetch(`https://r.jina.ai/${url}`, {
      signal: controller.signal,
      headers: {
        Accept: "text/plain",
        "X-Return-Format": "markdown",
      },
    });
    if (!r.ok) return "";
    return (await r.text()).slice(0, 24000);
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

async function extractWithGemini(url, pageText) {
  const apiKey = (process.env.GEMINI_API_KEY || process.env.GOOGLE_AI_API_KEY || "").trim();
  if (!apiKey) return { result: null, status: "no-key", model: "" };

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 8500);
  try {
    const prompt = `You are a Japanese live concert & stage-play event data extractor.
Extract structured event details from the following webpage text (${url}).
Rules:
1. "dates": array of ALL actual performance dates in YYYY-MM-DD format (expand date ranges like 5/3~5/5 into individual days). STRICTLY IGNORE news post dates, ticket sale/lottery deadlines, and copyright years.
2. "artist": main artist, band, idol group, or for stage plays / ensembles join up to 8 key cast names with " / ".
3. "venueName": official Japanese venue name (e.g. 東京ドーム, Zepp DiverCity (TOKYO), 天王洲 銀河劇場), without postal code or address clutter.
4. "doorsOpenTime" and "startTime": 24-hour HH:mm format (empty string if not found).
5. Return ONLY valid JSON with keys: title, artist, dates, doorsOpenTime, startTime, venueName, city.

Webpage content:
${pageText.slice(0, 12000)}`;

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
    const dates = Array.isArray(parsed.dates)
      ? [...new Set(parsed.dates.filter((d) => typeof d === "string" && /^\d{4}-\d{2}-\d{2}$/.test(d)))].sort()
      : [];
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

async function resolveVenueWithGooglePlaces(venueName, city) {
  const apiKey = process.env.GOOGLE_PLACES_API_KEY || process.env.GOOGLE_MAPS_API_KEY;
  if (!apiKey || !venueName || venueName.length < 2) return null;

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 4500);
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

  let parsedUrl;
  try {
    parsedUrl = new URL(rawUrl.trim());
  } catch {
    return res.status(400).json({ error: "Invalid URL format" });
  }

  if (parsedUrl.protocol !== "http:" && parsedUrl.protocol !== "https:") {
    return res.status(400).json({ error: "Only http/https URLs are supported" });
  }

  if (isPrivateIp(parsedUrl.hostname)) {
    return res.status(403).json({ error: "Blocked target host" });
  }

  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 9000);

  try {
    let finalUrl = parsedUrl.toString();
    let html = "";

    try {
      const upstream = await fetch(finalUrl, {
        method: "GET",
        redirect: "follow",
        signal: controller.signal,
        headers: {
          "User-Agent":
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36",
          Accept: "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
          "Accept-Language": "ja,zh-CN;q=0.9,en;q=0.8",
        },
      });
      if (upstream.ok) {
        finalUrl = upstream.url || finalUrl;
        html = (await upstream.text()).slice(0, 350000);
      }
    } catch {
      // will fall back to Jina Reader below
    }

    const structuredFromHtml = html ? htmlToStructuredLines(html) : "";
    const ld = html ? extractJsonLdEvent(html) : null;
    const ogTitle = html ? cleanSiteSuffix(extractMeta(html, "og:title") || extractHtmlTitle(html)) : "";

    // Heuristic pass on raw HTML
    let heuristicDates = extractPerformanceDates(structuredFromHtml);
    let heuristicTimes = extractTimes(structuredFromHtml);
    let heuristicVenue = ld?.venueName || extractVenueName(html, structuredFromHtml);
    let heuristicArtist = ld?.artist || extractCastNames(html, structuredFromHtml);

    // If page looks JS-rendered or missed core fields, render via free Jina Reader SPA proxy
    let combinedText = structuredFromHtml;
    const needsSpaRender =
      structuredFromHtml.length < 400 ||
      (!heuristicVenue && heuristicDates.length === 0) ||
      (!heuristicTimes.startTime && !heuristicVenue);

    if (needsSpaRender) {
      const jinaMd = await fetchJinaMarkdown(finalUrl);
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
      combinedText.length > 60 ? await extractWithGemini(finalUrl, combinedText) : { result: null, status: "short-text" };
    const aiResult = aiExtraction.result;

    const allDates = [
      ...new Set([
        ...(aiResult?.dates || []),
        ...(ld?.date ? [ld.date] : []),
        ...heuristicDates,
      ]),
    ].sort();

    const today = new Date().toISOString().slice(0, 10);
    const chosenDate = allDates.find((d) => d >= today) || allDates[0] || "";

    const rawVenueName = aiResult?.venueName || heuristicVenue || "";
    const rawCity = aiResult?.city || ld?.city || "";

    // Enrich extracted venue with Google Places exact coordinates + Japanese name
    const geoVenue = rawVenueName ? await resolveVenueWithGooglePlaces(rawVenueName, rawCity) : null;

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
    clearTimeout(timeout);
  }
}
