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

export default async function handler(req, res) {
  res.setHeader("Cache-Control", "no-store");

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
  const timeout = setTimeout(() => controller.abort(), 10000);

  try {
    const upstream = await fetch(parsedUrl.toString(), {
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

    if (!upstream.ok) {
      return res.status(502).json({
        error: `Upstream returned HTTP ${upstream.status}`,
      });
    }

    const html = (await upstream.text()).slice(0, 350000);
    return res.status(200).json({
      url: upstream.url || parsedUrl.toString(),
      html,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Failed to fetch target page";
    return res.status(502).json({ error: message });
  } finally {
    clearTimeout(timeout);
  }
}
