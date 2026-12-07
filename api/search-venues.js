export default async function handler(req, res) {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "GET, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type");

  if (req.method === "OPTIONS") {
    return res.status(204).end();
  }

  if (req.method !== "GET") {
    return res.status(405).json({ error: "Method not allowed" });
  }

  const rawQuery = typeof req.query?.q === "string" ? req.query.q.trim() : "";
  if (rawQuery.length < 2) {
    return res.status(200).json({ provider: "none", results: [] });
  }

  const apiKey = process.env.GOOGLE_PLACES_API_KEY || process.env.GOOGLE_MAPS_API_KEY;
  if (!apiKey) {
    res.setHeader("Cache-Control", "no-store");
    return res.status(200).json({
      provider: "unconfigured",
      results: [],
    });
  }

  const rawLang = typeof req.query?.lang === "string" ? req.query.lang.trim() : "ja";
  const languageCode = ["ja", "zh-CN", "zh-TW", "en"].includes(rawLang) ? rawLang : "ja";
  const limit = Math.min(Math.max(Number(req.query?.limit) || 8, 1), 10);

  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 8000);

  try {
    const response = await fetch("https://places.googleapis.com/v1/places:searchText", {
      method: "POST",
      signal: controller.signal,
      headers: {
        "Content-Type": "application/json",
        "X-Goog-Api-Key": apiKey,
        "X-Goog-FieldMask":
          "places.id,places.displayName,places.formattedAddress,places.location,places.addressComponents,places.primaryTypeDisplayName",
      },
      body: JSON.stringify({
        textQuery: rawQuery,
        languageCode,
        regionCode: "JP",
        maxResultCount: limit,
      }),
    });

    if (!response.ok) {
      const errText = await response.text().catch(() => "");
      console.error("Google Places API error", response.status, errText);
      return res.status(502).json({
        provider: "google-error",
        error: `Google Places upstream returned ${response.status}`,
        results: [],
      });
    }

    const payload = await response.json();
    const places = Array.isArray(payload?.places) ? payload.places : [];

    const results = places
      .map((place) => {
        const name = place?.displayName?.text;
        const lat = place?.location?.latitude;
        const lon = place?.location?.longitude;
        if (!name || typeof lat !== "number" || typeof lon !== "number") {
          return null;
        }

        const components = Array.isArray(place?.addressComponents) ? place.addressComponents : [];
        const pickComp = (types) =>
          components.find((c) => Array.isArray(c?.types) && types.some((t) => c.types.includes(t)))?.longText || "";

        const city = pickComp(["locality", "sublocality_level_1", "administrative_area_level_1"]);
        const country = pickComp(["country"]) || "Japan";
        const typeLabel = place?.primaryTypeDisplayName?.text || "";
        const address = place?.formattedAddress || "";
        const subtitle = [typeLabel, address].filter(Boolean).join(" · ") || "Google Maps";

        return {
          id: `gplace:${place.id}`,
          name,
          subtitle,
          city,
          country,
          latitude: lat,
          longitude: lon,
          provider: "google",
        };
      })
      .filter(Boolean);

    // Cache on Vercel Edge for 1 hour to minimize API quota usage
    res.setHeader("Cache-Control", "s-maxage=3600, stale-while-revalidate=86400");
    return res.status(200).json({
      provider: "google",
      results,
    });
  } catch (error) {
    console.error("Google Places search failed", error);
    return res.status(504).json({
      provider: "google-timeout",
      error: "Venue search request timed out",
      results: [],
    });
  } finally {
    clearTimeout(timeout);
  }
}
