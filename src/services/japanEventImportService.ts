import type { EventFormPreset, Venue } from "../types/event";
import type { CustomVenue } from "../types/venue";
import {
  extractFirstUrl,
  parseJapanEventHtml,
  parseJapanEventText,
  type ParsedJapanEventDraft,
} from "../utils/japanEventParser";

const matchVenueToPreset = (
  venueName: string,
  city: string,
  builtInVenues: Venue[],
  customVenues: CustomVenue[],
): Partial<EventFormPreset> => {
  const query = venueName.trim().toLowerCase();
  if (!query) {
    return city ? { city } : {};
  }

  const builtIn = builtInVenues.find((venue) => {
    const candidates = [venue.name, venue.nameJa, venue.nameZh, ...(venue.aliases ?? [])]
      .filter((v): v is string => Boolean(v))
      .map((v) => v.toLowerCase());
    return candidates.some((c) => c === query || c.includes(query) || query.includes(c));
  });

  if (builtIn) {
    return {
      venueId: builtIn.id,
      venueName: builtIn.name,
      city: builtIn.city,
      country: builtIn.country,
      prefecture: builtIn.prefecture,
      region: builtIn.region,
      latitude: builtIn.latitude,
      longitude: builtIn.longitude,
      isCustomVenue: false,
    };
  }

  const custom = customVenues.find((venue) => {
    const name = venue.name.toLowerCase();
    return name === query || name.includes(query) || query.includes(name);
  });

  if (custom) {
    return {
      venueId: custom.id,
      venueName: custom.name,
      city: custom.city,
      country: custom.country,
      prefecture: custom.prefecture,
      region: custom.region,
      latitude: custom.latitude,
      longitude: custom.longitude,
      isCustomVenue: true,
    };
  }

  return {
    venueName,
    city: city || "",
    country: "Japan",
  };
};

export interface JapanEventImportResult {
  draft: ParsedJapanEventDraft;
  preset: EventFormPreset;
}

export async function importJapanEventFromInput(
  rawInput: string,
  builtInVenues: Venue[],
  customVenues: CustomVenue[],
): Promise<JapanEventImportResult> {
  const trimmed = rawInput.trim();
  if (!trimmed) {
    throw new Error("EMPTY_INPUT");
  }

  const url = extractFirstUrl(trimmed);
  let draft: ParsedJapanEventDraft;

  if (url) {
    const response = await fetch(`/api/parse-event-url?url=${encodeURIComponent(url)}`);
    const payload = (await response.json().catch(() => ({}))) as {
      url?: string;
      html?: string;
      parsed?: {
        title?: string;
        artist?: string;
        date?: string;
        candidateDates?: string[];
        doorsOpenTime?: string;
        startTime?: string;
        venueId?: string;
        venueName?: string;
        city?: string;
        latitude?: number | null;
        longitude?: number | null;
        aiStatus?: string;
      };
      error?: string;
    };

    if (!response.ok || (!payload.html && !payload.parsed)) {
      throw new Error(payload.error || `HTTP_${response.status}`);
    }

    const fallbackDraft = payload.html
      ? parseJapanEventHtml(payload.url || url, payload.html)
      : {
          sourceUrl: payload.url || url,
          sourceLabel: "Event Site",
          title: "",
          artist: "",
          date: "",
          candidateDates: [],
          doorsOpenTime: "",
          startTime: "",
          venueName: "",
          city: "",
          notes: `Imported from ${payload.url || url}`,
        };

    const sp = payload.parsed;
    const trustServerDates = sp?.aiStatus === "ok";
    draft = sp
      ? {
          ...fallbackDraft,
          title: sp.title || fallbackDraft.title,
          artist: sp.artist || fallbackDraft.artist,
          date: sp.date || (trustServerDates ? "" : fallbackDraft.date),
          candidateDates: sp.candidateDates?.length
            ? sp.candidateDates
            : trustServerDates
              ? []
              : fallbackDraft.candidateDates,
          doorsOpenTime: sp.doorsOpenTime || fallbackDraft.doorsOpenTime,
          startTime: sp.startTime || fallbackDraft.startTime,
          venueName: sp.venueName || fallbackDraft.venueName,
          city: sp.city || fallbackDraft.city,
        }
      : fallbackDraft;

    const venueFields = matchVenueToPreset(draft.venueName, draft.city, builtInVenues, customVenues);
    const enrichedVenueFields: Partial<EventFormPreset> =
      !venueFields.latitude && typeof sp?.latitude === "number" && typeof sp?.longitude === "number"
        ? {
            ...venueFields,
            venueId: sp.venueId || venueFields.venueId,
            venueName: sp.venueName || venueFields.venueName,
            city: sp.city || venueFields.city,
            latitude: sp.latitude,
            longitude: sp.longitude,
            isCustomVenue: true,
          }
        : venueFields;

    const preset: EventFormPreset = {
      title: draft.title,
      artist: draft.artist,
      date: draft.date,
      candidateDates: draft.candidateDates,
      doorsOpenTime: draft.doorsOpenTime,
      startTime: draft.startTime || "18:00",
      notes: draft.notes,
      ...enrichedVenueFields,
    };

    return { draft, preset };
  } else {
    draft = parseJapanEventText(trimmed);
    if (!draft.title && !draft.date && !draft.venueName) {
      throw new Error("UNPARSEABLE_TEXT");
    }
  }

  const venueFields = matchVenueToPreset(draft.venueName, draft.city, builtInVenues, customVenues);

  const preset: EventFormPreset = {
    title: draft.title,
    artist: draft.artist,
    date: draft.date,
    candidateDates: draft.candidateDates,
    doorsOpenTime: draft.doorsOpenTime,
    startTime: draft.startTime || "18:00",
    notes: draft.notes,
    ...venueFields,
  };

  return { draft, preset };
}
