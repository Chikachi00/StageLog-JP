import { lazy, Suspense, useCallback, useEffect, useMemo, useRef, useState } from "react";
import { BarChart3, CalendarDays, Clock3, LineChart, Map, MapPinned, Plus, Sparkles } from "lucide-react";
import { useTranslation } from "react-i18next";
import { EventList } from "./components/EventList";
import { FilterBar } from "./components/FilterBar";
import { Header } from "./components/Header";
import { FloatingAddButton } from "./components/FloatingAddButton";
import { MobileBottomNav } from "./components/MobileBottomNav";
import { SubViewTabs } from "./components/SubViewTabs";
import { Toast } from "./components/Toast";
import { ViewSkeleton } from "./components/ViewSkeleton";
import type { AppView } from "./components/Header";
import { getViewFromUrl, syncViewToUrl } from "./utils/viewRouting";

const EventForm = lazy(() =>
  import("./components/EventForm").then((m) => ({ default: m.EventForm })),
);
const Analytics = lazy(() =>
  import("./components/Analytics").then((m) => ({ default: m.Analytics })),
);
const FootprintMapPage = lazy(() =>
  import("./components/FootprintMapPage").then((m) => ({ default: m.FootprintMapPage })),
);
const SharePosterModal = lazy(() =>
  import("./components/SharePosterModal").then((m) => ({ default: m.SharePosterModal })),
);
const Statistics = lazy(() =>
  import("./components/Statistics").then((m) => ({ default: m.Statistics })),
);
const TicketManager = lazy(() =>
  import("./components/TicketManager").then((m) => ({ default: m.TicketManager })),
);
const CalendarView = lazy(() =>
  import("./components/CalendarView").then((m) => ({ default: m.CalendarView })),
);
const Timeline = lazy(() =>
  import("./components/Timeline").then((m) => ({ default: m.Timeline })),
);
const VenuesPage = lazy(() =>
  import("./components/VenuesPage").then((m) => ({ default: m.VenuesPage })),
);
import { useAuth } from "./context/AuthContext";
import { useUserSettings } from "./context/UserSettingsContext";
import { supabase } from "./lib/supabase";
import { createSampleEvents } from "./data/sampleEvents";
import { getVenueById, getVenueSearchText, venues } from "./data/venues";
import {
  addCloudEvent,
  deleteCloudEvent,
  getCloudEvents,
  updateCloudEvent,
} from "./services/cloudEventService";
import {
  addCloudTicketApplication,
  deleteCloudTicketApplication,
  getCloudTicketApplications,
  updateCloudTicketApplication,
} from "./services/cloudTicketService";
import {
  createCustomVenue,
  deleteCustomVenue,
  getLocalCustomVenues,
  listCustomVenues,
  saveLocalCustomVenues,
  updateCustomVenue,
  type CustomVenueInput,
  type CustomVenueUpdate,
} from "./services/customVenueService";
import {
  addEvent as addLocalEvent,
  deleteEvent as deleteLocalEvent,
  getEvents as getLocalEvents,
  saveEvents as saveLocalEvents,
  updateEvent as updateLocalEvent,
} from "./services/eventStorage";
import {
  addTicketApplication,
  deleteTicketApplication,
  getTicketApplications,
  saveTicketApplications,
  updateTicketApplication,
} from "./services/ticketStorage";
import {
  getEventBackupKey,
  getTicketBackupKey,
  normalizeBackupCustomVenue,
  normalizeBackupEvent,
  normalizeBackupTicketApplication,
} from "./services/backupService";
import { clearDraft, getEventDraftKey, getEventFromTicketDraftKey, getTicketDraftKey } from "./services/draftStorage";
import {
  deleteEventImage,
  getEventImageSignedUrl,
  uploadEventImage,
} from "./services/storageService";
import { fetchWeatherForEvent } from "./services/weatherService";
import type { EventFilters, EventFormPreset, EventFormValues, EventRecord } from "./types/event";
import { isAppTheme, type AppTheme } from "./types/theme";
import type { TicketApplication, TicketApplicationFormValues, TicketRoundPreset } from "./types/ticket";
import type { BackupImportMode, BackupImportResult, StageLogBackup } from "./types/backup";
import type { CustomVenue } from "./types/venue";
import { getEventYear, sortByDateDesc } from "./utils/dateUtils";
import {
  getAppliedQuantity,
  getPaidQuantity,
  getTicketAmountDisplay,
  getTicketAmountOriginal,
  getTicketDisplayCurrency,
  getWonQuantity,
  normalizeTicketGroupKey,
} from "./utils/ticketUtils";
import {
  buildCustomVenueId,
  extractHistoricalCustomVenues,
  isCustomVenueId,
  resolveVenueCoordinates,
} from "./utils/venueSearchUtils";

const defaultFilters: EventFilters = {
  year: "all",
  artist: "all",
  venue: "all",
  search: "",
};

const EVENT_FORM_SESSION_KEY = "stagelog-event-form-session";
const TICKET_FORM_SESSION_KEY = "stagelog-ticket-form-session";

type EventFormSession =
  | {
      version: 1;
      mode: "new";
      currentView: "add";
      sourceTicketId?: string;
      openedAt: string;
      updatedAt: string;
    }
  | {
      version: 1;
      mode: "edit";
      editingEventId: string;
      currentView: "add";
      openedAt: string;
      updatedAt: string;
    };

type TicketFormSession =
  | {
      version: 1;
      mode: "new";
      currentView: "tickets";
      openedAt: string;
      updatedAt: string;
    }
  | {
      version: 1;
      mode: "edit";
      editingTicketId: string;
      currentView: "tickets";
      openedAt: string;
      updatedAt: string;
    };

const isBrowser = () => typeof window !== "undefined" && Boolean(window.localStorage);

const VIEW_ORDER: Record<AppView, number> = {
  events: 0,
  calendar: 1,
  timeline: 1.5,
  footprint: 2,
  venues: 2.5,
  tickets: 3,
  statistics: 4,
  analytics: 4.5,
  add: 99,
};

type NavDirection = "forward" | "backward" | "sheet" | "fade";

const createNewEventFormSession = (sourceTicketId?: string): EventFormSession => {
  const now = new Date().toISOString();

  return {
    version: 1,
    mode: "new",
    currentView: "add",
    sourceTicketId,
    openedAt: now,
    updatedAt: now,
  };
};

const createEditEventFormSession = (editingEventId: string): EventFormSession => {
  const now = new Date().toISOString();

  return {
    version: 1,
    mode: "edit",
    editingEventId,
    currentView: "add",
    openedAt: now,
    updatedAt: now,
  };
};

const getStoredEventFormSession = (): EventFormSession | null => {
  if (!isBrowser()) {
    return null;
  }

  const raw = window.localStorage.getItem(EVENT_FORM_SESSION_KEY);

  if (!raw) {
    return null;
  }

  try {
    const parsed = JSON.parse(raw) as Partial<EventFormSession>;

    if (parsed.version !== 1 || parsed.currentView !== "add" || !parsed.openedAt) {
      window.localStorage.removeItem(EVENT_FORM_SESSION_KEY);
      return null;
    }

    if (parsed.mode === "new") {
      return {
        version: 1,
        mode: "new",
        currentView: "add",
        sourceTicketId: typeof parsed.sourceTicketId === "string" ? parsed.sourceTicketId : undefined,
        openedAt: parsed.openedAt,
        updatedAt: parsed.updatedAt ?? parsed.openedAt,
      };
    }

    if (parsed.mode === "edit" && typeof parsed.editingEventId === "string" && parsed.editingEventId) {
      return {
        version: 1,
        mode: "edit",
        editingEventId: parsed.editingEventId,
        currentView: "add",
        openedAt: parsed.openedAt,
        updatedAt: parsed.updatedAt ?? parsed.openedAt,
      };
    }
  } catch {
    window.localStorage.removeItem(EVENT_FORM_SESSION_KEY);
  }

  return null;
};

const saveEventFormSession = (session: EventFormSession | null) => {
  if (!isBrowser()) {
    return;
  }

  if (!session) {
    window.localStorage.removeItem(EVENT_FORM_SESSION_KEY);
    return;
  }

  window.localStorage.setItem(
    EVENT_FORM_SESSION_KEY,
    JSON.stringify({ ...session, updatedAt: new Date().toISOString() }),
  );
};

const createNewTicketFormSession = (): TicketFormSession => {
  const now = new Date().toISOString();

  return {
    version: 1,
    mode: "new",
    currentView: "tickets",
    openedAt: now,
    updatedAt: now,
  };
};

const createEditTicketFormSession = (editingTicketId: string): TicketFormSession => {
  const now = new Date().toISOString();

  return {
    version: 1,
    mode: "edit",
    editingTicketId,
    currentView: "tickets",
    openedAt: now,
    updatedAt: now,
  };
};

const getStoredTicketFormSession = (): TicketFormSession | null => {
  if (!isBrowser()) {
    return null;
  }

  const raw = window.localStorage.getItem(TICKET_FORM_SESSION_KEY);

  if (!raw) {
    return null;
  }

  try {
    const parsed = JSON.parse(raw) as Partial<TicketFormSession>;

    if (parsed.version !== 1 || parsed.currentView !== "tickets" || !parsed.openedAt) {
      window.localStorage.removeItem(TICKET_FORM_SESSION_KEY);
      return null;
    }

    if (parsed.mode === "new") {
      return {
        version: 1,
        mode: "new",
        currentView: "tickets",
        openedAt: parsed.openedAt,
        updatedAt: parsed.updatedAt ?? parsed.openedAt,
      };
    }

    if (parsed.mode === "edit" && typeof parsed.editingTicketId === "string" && parsed.editingTicketId) {
      return {
        version: 1,
        mode: "edit",
        editingTicketId: parsed.editingTicketId,
        currentView: "tickets",
        openedAt: parsed.openedAt,
        updatedAt: parsed.updatedAt ?? parsed.openedAt,
      };
    }
  } catch {
    window.localStorage.removeItem(TICKET_FORM_SESSION_KEY);
  }

  return null;
};

const saveTicketFormSession = (session: TicketFormSession | null) => {
  if (!isBrowser()) {
    return;
  }

  if (!session) {
    window.localStorage.removeItem(TICKET_FORM_SESSION_KEY);
    return;
  }

  window.localStorage.setItem(
    TICKET_FORM_SESSION_KEY,
    JSON.stringify({ ...session, updatedAt: new Date().toISOString() }),
  );
};

const parseOptionalNumber = (value: string | undefined) => {
  if (!value?.trim()) {
    return undefined;
  }

  const nextValue = Number(value);
  return Number.isFinite(nextValue) && nextValue >= 0 ? nextValue : undefined;
};

const parseOptionalCoordinate = (value: string | undefined) => {
  if (!value?.trim()) {
    return undefined;
  }

  const nextValue = Number(value);
  return Number.isFinite(nextValue) ? nextValue : undefined;
};

const createRecord = (values: EventFormValues, editingEvent?: EventRecord | null): EventRecord => {
  const venue = getVenueById(values.venueId);
  const isBuiltInVenue = Boolean(venue && !values.isCustomVenue);
  const venueName = isBuiltInVenue ? venue!.name : values.venueName.trim();
  const city = isBuiltInVenue ? venue!.city : values.city.trim() || "Unknown";
  const country = isBuiltInVenue ? venue!.country : values.country.trim() || "Japan";
  const venueId = isBuiltInVenue
    ? venue!.id
    : values.venueId.trim() || buildCustomVenueId(venueName, city);

  if (!venueName) {
    throw new Error("Venue is required.");
  }

  const now = new Date().toISOString();

  return {
    id: editingEvent?.id ?? crypto.randomUUID(),
    title: values.title,
    artist: values.artist,
    date: values.date,
    doorsOpenTime: values.doorsOpenTime?.trim() || "",
    startTime: values.startTime,
    venueId,
    venueName,
    city,
    country,
    prefecture: isBuiltInVenue ? venue!.prefecture : values.prefecture,
    region: isBuiltInVenue ? venue!.region : values.region,
    latitude: isBuiltInVenue ? venue!.latitude : values.latitude,
    longitude: isBuiltInVenue ? venue!.longitude : values.longitude,
    isCustomVenue: !isBuiltInVenue,
    ticketType: values.ticketType,
    seat: values.seat,
    imageUrl: values.removeImage ? undefined : values.imageUrl || undefined,
    imagePath: values.removeImage ? undefined : values.imagePath ?? editingEvent?.imagePath,
    weather: editingEvent?.weather,
    notes: values.notes,
    createdAt: editingEvent?.createdAt ?? now,
    updatedAt: now,
  };
};

const createTicketApplication = (
  values: TicketApplicationFormValues,
  editingApplication?: TicketApplication | null,
): TicketApplication => {
  const venue = getVenueById(values.venueId);
  const now = new Date().toISOString();
  const unitPriceOriginal = parseOptionalNumber(values.unitPriceOriginal);
  const price = parseOptionalNumber(values.price) ?? unitPriceOriginal;
  const amountOriginal = parseOptionalNumber(values.amountOriginal);
  const exchangeRateToDisplay =
    values.currency === values.displayCurrency ? 1 : parseOptionalNumber(values.exchangeRateToDisplay);
  const amountDisplay =
    parseOptionalNumber(values.amountDisplay) ??
    (typeof amountOriginal === "number" && typeof exchangeRateToDisplay === "number"
      ? Math.round(amountOriginal * exchangeRateToDisplay * 100) / 100
      : undefined);
  const isBuiltInVenue = Boolean(venue && !values.isCustomVenue);
  const customVenueName = values.venueName.trim();
  const customCity = values.city.trim() || "Unknown";
  const customCountry = values.country.trim() || "Japan";
  const baseApplication: TicketApplication = {
    id: editingApplication?.id ?? crypto.randomUUID(),
    eventTitle: values.eventTitle.trim(),
    artist: values.artist.trim(),
    venueId: isBuiltInVenue
      ? venue!.id
      : customVenueName
        ? values.venueId.trim() || buildCustomVenueId(customVenueName, customCity)
        : undefined,
    venueName: isBuiltInVenue ? venue!.name : customVenueName || undefined,
    city: isBuiltInVenue ? venue!.city : customVenueName ? customCity : undefined,
    country: isBuiltInVenue ? venue!.country : customVenueName ? customCountry : undefined,
    prefecture: isBuiltInVenue ? venue!.prefecture : values.prefecture?.trim() || undefined,
    region: isBuiltInVenue ? venue!.region : values.region?.trim() || undefined,
    latitude: isBuiltInVenue ? venue!.latitude : parseOptionalCoordinate(values.latitude),
    longitude: isBuiltInVenue ? venue!.longitude : parseOptionalCoordinate(values.longitude),
    isCustomVenue: isBuiltInVenue ? false : Boolean(customVenueName || isCustomVenueId(values.venueId)),
    eventDate: values.eventDate || undefined,
    platform: values.platform,
    applicationDate: values.applicationDate || undefined,
    resultDate: values.resultDate || undefined,
    paymentDeadline: values.paymentDeadline || undefined,
    issueDate: values.issueDate || undefined,
    status: values.status,
    ticketType: values.ticketType.trim() || undefined,
    price,
    quantity: parseOptionalNumber(values.quantity),
    companionName: values.companionName.trim() || undefined,
    companionContact: values.companionContact.trim() || undefined,
    memo: values.memo.trim() || undefined,
    linkedEventId: editingApplication?.linkedEventId,
    roundName: values.roundName.trim() || undefined,
    roundType: values.roundType,
    appliedQuantity: parseOptionalNumber(values.appliedQuantity),
    wonQuantity: parseOptionalNumber(values.wonQuantity),
    paidQuantity: parseOptionalNumber(values.paidQuantity),
    currency: values.currency || "CNY",
    displayCurrency: values.displayCurrency || "CNY",
    amountOriginal,
    exchangeRateToDisplay,
    amountDisplay,
    unitPriceOriginal,
    createdAt: editingApplication?.createdAt ?? now,
    updatedAt: now,
  };

  return {
    ...baseApplication,
    ticketGroupKey: values.ticketGroupKey || normalizeTicketGroupKey(baseApplication),
    amountOriginal: getTicketAmountOriginal(baseApplication),
    amountDisplay: getTicketAmountDisplay(baseApplication),
  };
};

const getUniqueSorted = (values: string[]) =>
  Array.from(new Set(values.filter(Boolean))).sort((a, b) => a.localeCompare(b));

const getEventImportKey = (event: EventRecord) =>
  [event.title, event.artist, event.date, event.venueId].join("::").toLocaleLowerCase();

const getTicketImportKey = (application: TicketApplication) =>
  [application.eventTitle, application.artist, application.eventDate ?? "", application.platform]
    .join("::")
    .toLocaleLowerCase();

const createTicketRoundPreset = (application: TicketApplication): TicketRoundPreset => ({
  ticketGroupKey: application.ticketGroupKey || normalizeTicketGroupKey(application),
  eventTitle: application.eventTitle,
  artist: application.artist,
  eventDate: application.eventDate,
  venueId: application.venueId,
  venueName: application.venueName,
  city: application.city,
  country: application.country,
  prefecture: application.prefecture,
  region: application.region,
  latitude: application.latitude,
  longitude: application.longitude,
  isCustomVenue: application.isCustomVenue,
  displayCurrency: application.displayCurrency ?? "CNY",
});

const getErrorMessage = (error: unknown, fallback: string) => {
  if (error instanceof Error) {
    return error.message;
  }

  if (error && typeof error === "object") {
    const details = [
      "message" in error && typeof error.message === "string" ? error.message : "",
      "details" in error && typeof error.details === "string" ? error.details : "",
      "hint" in error && typeof error.hint === "string" ? error.hint : "",
      "code" in error && typeof error.code === "string" ? `(${error.code})` : "",
    ].filter(Boolean);

    if (details.length > 0) {
      return details.join(" ");
    }
  }

  return fallback;
};

const CLOUD_EVENTS_CACHE_KEY = "stagelog_cloud_events_cache_v1";
const CLOUD_TICKETS_CACHE_KEY = "stagelog_cloud_tickets_cache_v1";

function readCachedCloudEvents(): EventRecord[] {
  try {
    const raw = window.localStorage.getItem(CLOUD_EVENTS_CACHE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? (parsed as EventRecord[]) : [];
  } catch {
    return [];
  }
}

function writeCachedCloudEvents(items: EventRecord[]) {
  try {
    if (items.length === 0) {
      window.localStorage.removeItem(CLOUD_EVENTS_CACHE_KEY);
    } else {
      window.localStorage.setItem(CLOUD_EVENTS_CACHE_KEY, JSON.stringify(items));
    }
  } catch {
    // ignore storage quota errors
  }
}

function readCachedCloudTickets(): TicketApplication[] {
  try {
    const raw = window.localStorage.getItem(CLOUD_TICKETS_CACHE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? (parsed as TicketApplication[]) : [];
  } catch {
    return [];
  }
}

function writeCachedCloudTickets(items: TicketApplication[]) {
  try {
    if (items.length === 0) {
      window.localStorage.removeItem(CLOUD_TICKETS_CACHE_KEY);
    } else {
      window.localStorage.setItem(CLOUD_TICKETS_CACHE_KEY, JSON.stringify(items));
    }
  } catch {
    // ignore storage quota errors
  }
}

function App() {
  const { t } = useTranslation();
  const { user, loading: authLoading, isSupabaseConfigured } = useAuth();
  const { language, profile, theme, updateLanguageSetting, updateThemeSetting } = useUserSettings();
  const initialEventFormSession = useMemo(() => getStoredEventFormSession(), []);
  const initialTicketFormSession = useMemo(() => getStoredTicketFormSession(), []);
  const isCloudMode = Boolean(user && isSupabaseConfigured);
  const [events, setEvents] = useState<EventRecord[]>(() => {
    const cached = readCachedCloudEvents();
    if (cached.length > 0) return sortByDateDesc(cached);
    return sortByDateDesc(getLocalEvents());
  });
  const [hasResolvedEventsOnce, setHasResolvedEventsOnce] = useState(() => {
    return readCachedCloudEvents().length > 0 || getLocalEvents().length > 0;
  });
  const [ticketApplications, setTicketApplications] = useState<TicketApplication[]>(() => {
    const cached = readCachedCloudTickets();
    return cached.length > 0 ? cached : getTicketApplications();
  });
  const [customVenues, setCustomVenues] = useState<CustomVenue[]>(() => getLocalCustomVenues());
  const [eventsLoading, setEventsLoading] = useState(false);
  const [ticketsLoading, setTicketsLoading] = useState(false);
  const [customVenuesLoading, setCustomVenuesLoading] = useState(false);
  const [customVenueError, setCustomVenueError] = useState("");
  const [cloudError, setCloudError] = useState("");
  const [localEventCount, setLocalEventCount] = useState(() => getLocalEvents().length);
  const [localTicketCount, setLocalTicketCount] = useState(() => getTicketApplications().length);
  const [isImportingLocalEvents, setIsImportingLocalEvents] = useState(false);
  const [isImportingLocalTickets, setIsImportingLocalTickets] = useState(false);
  const [isSavingEvent, setIsSavingEvent] = useState(false);
  const [activeView, setActiveView] = useState<AppView>(() => getViewFromUrl() ?? "events");
  const prevViewRef = useRef<AppView>(activeView);
  const navDirectionRef = useRef<NavDirection>("fade");

  if (prevViewRef.current !== activeView) {
    const prev = prevViewRef.current;
    if (activeView === "add") {
      navDirectionRef.current = "sheet";
    } else if (prev === "add") {
      navDirectionRef.current = "fade";
    } else {
      navDirectionRef.current = VIEW_ORDER[activeView] >= VIEW_ORDER[prev] ? "forward" : "backward";
    }
    prevViewRef.current = activeView;
  }
  const navDirection = navDirectionRef.current;
  const [eventFormSession, setEventFormSession] = useState<EventFormSession | null>(
    initialEventFormSession,
  );
  const [editingEvent, setEditingEvent] = useState<EventRecord | null>(null);
  const [editingEventId, setEditingEventId] = useState<string | null>(
    initialEventFormSession?.mode === "edit" ? initialEventFormSession.editingEventId : null,
  );
  const eventFormSessionRef = useRef<EventFormSession | null>(initialEventFormSession);
  const eventFormRef = useRef<HTMLDivElement | null>(null);
  const [eventFormPreset, setEventFormPreset] = useState<EventFormPreset | null>(null);
  const [eventFormFocusRequestId, setEventFormFocusRequestId] = useState(0);
  const [editingApplication, setEditingApplication] = useState<TicketApplication | null>(null);
  const [ticketFormSession, setTicketFormSession] = useState<TicketFormSession | null>(
    initialTicketFormSession,
  );
  const [editingTicketId, setEditingTicketId] = useState<string | null>(
    initialTicketFormSession?.mode === "edit" ? initialTicketFormSession.editingTicketId : null,
  );
  const ticketFormSessionRef = useRef<TicketFormSession | null>(initialTicketFormSession);
  const [ticketRoundPreset, setTicketRoundPreset] = useState<TicketRoundPreset | null>(null);
  const [selectedVenueId, setSelectedVenueId] = useState<string | undefined>();
  const [filters, setFilters] = useState<EventFilters>(defaultFilters);
  const [fetchingWeatherId, setFetchingWeatherId] = useState<string | null>(null);
  const [weatherErrors, setWeatherErrors] = useState<Record<string, string>>({});
  const [notice, setNotice] = useState<string>("");
  const [isSharePosterOpen, setIsSharePosterOpen] = useState(false);

  const scrollToEventForm = useCallback(() => {
    setEventFormFocusRequestId((current) => current + 1);

    requestAnimationFrame(() => {
      const prefersReducedMotion =
        typeof window !== "undefined" &&
        window.matchMedia("(prefers-reduced-motion: reduce)").matches;

      eventFormRef.current?.scrollIntoView({
        behavior: prefersReducedMotion ? "auto" : "smooth",
        block: "start",
      });
    });
  }, []);
  const eventSourceTicketId =
    eventFormPreset?.sourceTicketId ??
    (eventFormSession?.mode === "new" ? eventFormSession.sourceTicketId : undefined);

  const filterOptions = useMemo(
    () => ({
      years: getUniqueSorted(events.map((event) => getEventYear(event.date))).sort((a, b) => b.localeCompare(a)),
      artists: getUniqueSorted(events.map((event) => event.artist)),
      venues: getUniqueSorted(events.map((event) => event.venueName)),
    }),
    [events],
  );

  const filteredEvents = useMemo(() => {
    const search = filters.search.trim().toLowerCase();

    return events.filter((event) => {
      const venue = getVenueById(event.venueId);
      const matchesYear = filters.year === "all" || getEventYear(event.date) === filters.year;
      const matchesArtist = filters.artist === "all" || event.artist === filters.artist;
      const matchesVenue = filters.venue === "all" || event.venueName === filters.venue;
      const matchesSearch =
        !search ||
        [event.title, event.artist, event.venueName, event.city, event.country].some((value) =>
          value.toLowerCase().includes(search),
        ) ||
        (venue ? getVenueSearchText(venue).includes(search) : false);

      return matchesYear && matchesArtist && matchesVenue && matchesSearch;
    });
  }, [events, filters]);

  const getSaveFailureMessage = useCallback(
    (error: unknown) => {
      const message = getErrorMessage(error, t("auth.failedSaveEvent"));
      console.error("Failed to save event", error);
      return `${t("auth.failedSaveEvent")} ${message}`;
    },
    [t],
  );

  const validateEventValues = useCallback(
    (values: EventFormValues) => {
      if (!values.title.trim()) {
        return t("eventForm.titleRequired");
      }

      if (!values.artist.trim()) {
        return t("eventForm.artistRequired");
      }

      if (!values.date.trim()) {
        return t("eventForm.dateRequired");
      }

      if (!values.venueName.trim() && (!values.venueId.trim() || !getVenueById(values.venueId))) {
        return t("eventForm.venueRequired");
      }

      return "";
    },
    [t],
  );

  const refreshEvents = useCallback(async (options?: { silent?: boolean }) => {
    setLocalEventCount(getLocalEvents().length);

    if (authLoading) {
      return;
    }

    if (!isCloudMode || !user) {
      setCloudError("");
      writeCachedCloudEvents([]);
      setEvents(sortByDateDesc(getLocalEvents()));
      setHasResolvedEventsOnce(true);
      return;
    }

    const silent = Boolean(options?.silent);
    if (!silent) {
      setEventsLoading(true);
    }
    setCloudError("");

    try {
      const cloudEvents = await getCloudEvents(user.id);
      const eventsWithImages = await Promise.all(
        cloudEvents.map(async (event) => {
          if (!event.imagePath) {
            return event;
          }

          try {
            return { ...event, imageUrl: await getEventImageSignedUrl(event.imagePath) };
          } catch (error) {
            const message = getErrorMessage(error, t("storage.signedUrlFailed"));
            console.error("Failed to create signed URL for event image", {
              eventId: event.id,
              imagePath: event.imagePath,
              error,
            });
            if (!silent) {
              setNotice(`${t("storage.signedUrlFailed")} ${message}`);
            }
            return event;
          }
        }),
      );
      const sorted = sortByDateDesc(eventsWithImages);
      writeCachedCloudEvents(sorted);
      setEvents((prev) => {
        if (prev.length === sorted.length && JSON.stringify(prev) === JSON.stringify(sorted)) {
          return prev;
        }
        return sorted;
      });
      setHasResolvedEventsOnce(true);
    } catch (error) {
      const message = getErrorMessage(error, t("auth.failedLoadCloudEvents"));
      console.error("Failed to load cloud events", error);
      if (!silent) {
        setCloudError(`${t("auth.failedLoadCloudEvents")} ${message}`);
      }
      setHasResolvedEventsOnce(true);
    } finally {
      if (!silent) {
        setEventsLoading(false);
      }
    }
  }, [authLoading, isCloudMode, t, user]);

  useEffect(() => {
    void refreshEvents({ silent: hasResolvedEventsOnce });
    setFilters(defaultFilters);
  }, [refreshEvents]);

  const refreshTicketApplications = useCallback(async (options?: { silent?: boolean }) => {
    setLocalTicketCount(getTicketApplications().length);

    if (authLoading) {
      return;
    }

    if (!isCloudMode || !user) {
      writeCachedCloudTickets([]);
      setTicketApplications(getTicketApplications());
      return;
    }

    const silent = Boolean(options?.silent);
    if (!silent) {
      setTicketsLoading(true);
    }

    try {
      const cloudTickets = await getCloudTicketApplications(user.id);
      writeCachedCloudTickets(cloudTickets);
      setTicketApplications((prev) => {
        if (prev.length === cloudTickets.length && JSON.stringify(prev) === JSON.stringify(cloudTickets)) {
          return prev;
        }
        return cloudTickets;
      });
    } catch (error) {
      if (!silent) {
        setNotice(getErrorMessage(error, t("tickets.failedLoadCloudTickets")));
      }
    } finally {
      if (!silent) {
        setTicketsLoading(false);
      }
    }
  }, [authLoading, isCloudMode, t, user]);

  useEffect(() => {
    void refreshTicketApplications({ silent: readCachedCloudTickets().length > 0 });
  }, [refreshTicketApplications]);

  const refreshCustomVenues = useCallback(async () => {
    if (authLoading) {
      return;
    }

    setCustomVenueError("");

    if (!isCloudMode || !user) {
      setCustomVenues(getLocalCustomVenues());
      return;
    }

    setCustomVenuesLoading(true);

    try {
      setCustomVenues(await listCustomVenues(user.id));
    } catch (error) {
      const message = getErrorMessage(error, t("venueSearch.failedLoadCustomVenues"));
      setCustomVenueError(message);
      setCustomVenues([]);
    } finally {
      setCustomVenuesLoading(false);
    }
  }, [authLoading, isCloudMode, t, user]);

  useEffect(() => {
    void refreshCustomVenues();
  }, [refreshCustomVenues]);

  useEffect(() => {
    eventFormSessionRef.current = eventFormSession;
    saveEventFormSession(eventFormSession);
    setEditingEventId(eventFormSession?.mode === "edit" ? eventFormSession.editingEventId : null);
  }, [eventFormSession]);

  useEffect(() => {
    ticketFormSessionRef.current = ticketFormSession;
    saveTicketFormSession(ticketFormSession);
    setEditingTicketId(ticketFormSession?.mode === "edit" ? ticketFormSession.editingTicketId : null);
  }, [ticketFormSession]);

  useEffect(() => {
    const persistCurrentSession = () => {
      saveEventFormSession(eventFormSessionRef.current);
      saveTicketFormSession(ticketFormSessionRef.current);
    };

    const handleVisibilityChange = () => {
      if (document.visibilityState === "hidden") {
        persistCurrentSession();
      }
    };

    const handlePageShow = () => {
      const storedSession = getStoredEventFormSession();
      const storedTicketSession = getStoredTicketFormSession();

      if (storedSession) {
        setEventFormSession(storedSession);
      }

      if (storedTicketSession) {
        setTicketFormSession(storedTicketSession);
      }
    };

    document.addEventListener("visibilitychange", handleVisibilityChange);
    window.addEventListener("pagehide", persistCurrentSession);
    window.addEventListener("beforeunload", persistCurrentSession);
    window.addEventListener("pageshow", handlePageShow);

    return () => {
      document.removeEventListener("visibilitychange", handleVisibilityChange);
      window.removeEventListener("pagehide", persistCurrentSession);
      window.removeEventListener("beforeunload", persistCurrentSession);
      window.removeEventListener("pageshow", handlePageShow);
    };
  }, []);

  const handleThemeChange = (nextTheme: AppTheme) => {
    void updateThemeSetting(nextTheme);
  };

  const handleNavigate = (view: AppView) => {
    if (view === "add") {
      setEventFormPreset(null);
      if (!eventFormSession || (eventFormSession.mode === "new" && eventFormSession.sourceTicketId)) {
        const session = createNewEventFormSession();
        setEventFormSession(session);
        saveEventFormSession(session);
      }

      setActiveView("add");
      setNotice("");
      return;
    }

    if (view === "tickets" && !ticketFormSession) {
      setTicketFormSession(createNewTicketFormSession());
    }

    setActiveView(view);
    setNotice("");
  };

  const handleSaveEvent = async (values: EventFormValues) => {
    setIsSavingEvent(true);

    try {
      const validationError = validateEventValues(values);

      if (validationError) {
        setNotice(validationError);
        return;
      }

      const activeEditingEvent =
        eventFormSession?.mode === "edit"
          ? events.find((event) => event.id === eventFormSession.editingEventId) ?? editingEvent
          : null;
      const record = createRecord(values, activeEditingEvent);
      let savedEvent: EventRecord | null = null;

      if (isCloudMode && user) {
        let savedRecord = record;

        if (activeEditingEvent) {
          savedRecord = await updateCloudEvent(record, user.id);
          setNotice(t("notice.eventUpdated"));
        } else {
          savedRecord = await addCloudEvent(record, user.id);
          setNotice(t("notice.eventSaved"));
        }

        if (values.removeImage && activeEditingEvent?.imagePath) {
          try {
            await deleteEventImage(activeEditingEvent.imagePath);
          } catch (error) {
            console.warn("Failed to delete event image", error);
          }
          savedRecord = await updateCloudEvent({ ...savedRecord, imagePath: undefined, imageUrl: undefined }, user.id);
        }

        if (values.imageFile) {
          let uploadedImagePath = "";

          try {
            const imagePath = await uploadEventImage(user.id, savedRecord.id, values.imageFile);
            uploadedImagePath = imagePath;
            let imageNotice = t("storage.imageUploaded");

            savedRecord = await updateCloudEvent(
              { ...savedRecord, imagePath, imageUrl: undefined, updatedAt: new Date().toISOString() },
              user.id,
            );

            if (activeEditingEvent?.imagePath && activeEditingEvent.imagePath !== imagePath) {
              try {
                await deleteEventImage(activeEditingEvent.imagePath);
              } catch (error) {
                console.warn("Failed to delete replaced event image", error);
              }
            }

            try {
              const signedUrl = await getEventImageSignedUrl(imagePath);
              savedRecord = { ...savedRecord, imageUrl: signedUrl };
            } catch (error) {
              const message = getErrorMessage(error, t("storage.signedUrlFailed"));
              console.error("Failed to create signed URL after image upload", {
                eventId: savedRecord.id,
                imagePath,
                error,
              });
              imageNotice = `${t("storage.imageUploaded")} ${t("storage.signedUrlFailed")} ${message}`;
            }

            setNotice(imageNotice);
          } catch (error) {
            if (uploadedImagePath && !savedRecord.imagePath) {
              try {
                await deleteEventImage(uploadedImagePath);
              } catch (deleteError) {
                console.warn("Failed to clean up uploaded image after event update failure", deleteError);
              }
            }

            setNotice(`${t("storage.uploadFailed")} ${getErrorMessage(error, t("storage.uploadFailed"))}`);
          }
        }
        savedEvent = savedRecord;
      } else if (activeEditingEvent) {
        savedEvent = updateLocalEvent(record);
        setNotice(t("notice.eventUpdated"));
      } else {
        savedEvent = addLocalEvent(record);
        setNotice(t("notice.eventSaved"));
      }

      if (!activeEditingEvent && eventSourceTicketId && savedEvent) {
        const sourceTicket = ticketApplications.find((ticket) => ticket.id === eventSourceTicketId);

        if (sourceTicket && !sourceTicket.linkedEventId) {
          const linkedApplication = {
            ...sourceTicket,
            linkedEventId: savedEvent.id,
            updatedAt: new Date().toISOString(),
          };

          try {
            if (isCloudMode && user) {
              await updateCloudTicketApplication(linkedApplication, user.id);
            } else {
              updateTicketApplication(linkedApplication);
            }
            setNotice(t("notice.eventCreatedFromTicket"));
          } catch (error) {
            setNotice(getErrorMessage(error, t("notice.ticketSaveFailed")));
          }
        }
      }

      clearDraft(getEventDraftKey(eventFormSession?.mode === "edit" ? eventFormSession.editingEventId : undefined));
      if (eventSourceTicketId) {
        clearDraft(getEventFromTicketDraftKey(eventSourceTicketId));
      }
      setEventFormPreset(null);
      setEditingEvent(null);
      setEditingEventId(null);
      setEventFormSession(null);
      await refreshEvents();
      if (eventSourceTicketId) {
        await refreshTicketApplications();
      }
      setActiveView("events");
    } catch (error) {
      setNotice(getSaveFailureMessage(error));
    } finally {
      setIsSavingEvent(false);
    }
  };

  const handleSaveTicketApplication = async (
    values: TicketApplicationFormValues,
    currentEditingApplication?: TicketApplication | null,
    options: { addAnother?: boolean } = {},
  ) => {
    try {
      let application = createTicketApplication(values, currentEditingApplication);

      if (isCloudMode && user) {
        if (currentEditingApplication) {
          application = await updateCloudTicketApplication(application, user.id);
          setNotice(t("notice.ticketUpdated"));
        } else {
          application = await addCloudTicketApplication(application, user.id);
          setNotice(t("notice.ticketSaved"));
        }
      } else if (currentEditingApplication) {
        application = updateTicketApplication(application);
        setNotice(t("notice.ticketUpdated"));
      } else {
        application = addTicketApplication(application);
        setNotice(t("notice.ticketSaved"));
      }

      clearDraft(getTicketDraftKey(currentEditingApplication?.id));
      setEditingApplication(null);
      setEditingTicketId(null);
      await refreshTicketApplications();

      if (!currentEditingApplication && options.addAnother) {
        const session = createNewTicketFormSession();
        setTicketRoundPreset(createTicketRoundPreset(application));
        setTicketFormSession(session);
        saveTicketFormSession(session);
        setActiveView("tickets");
        setNotice(t("notice.ticketSavedContinueRound"));
        return;
      }

      setTicketRoundPreset(null);
      setTicketFormSession(null);
    } catch (error) {
      const message = getErrorMessage(error, t("notice.ticketSaveFailed"));
      setNotice(message);
      throw new Error(message);
    }
  };

  const handleEditTicketApplication = (application: TicketApplication) => {
    const session = createEditTicketFormSession(application.id);
    saveTicketFormSession(session);
    setTicketFormSession(session);
    setEditingTicketId(application.id);
    setEditingApplication(application);
    setTicketRoundPreset(null);
    setActiveView("tickets");
    setNotice("");
  };

  const handleStartNewTicketApplication = () => {
    if (ticketFormSession?.mode === "edit") {
      clearDraft(getTicketDraftKey(ticketFormSession.editingTicketId));
    } else {
      clearDraft(getTicketDraftKey());
    }

    const session = createNewTicketFormSession();
    setEditingApplication(null);
    setEditingTicketId(null);
    setTicketRoundPreset(null);
    setTicketFormSession(session);
    saveTicketFormSession(session);
    setActiveView("tickets");
    setNotice("");
  };

  const handleAddTicketRoundToGroup = (preset: TicketRoundPreset) => {
    clearDraft(getTicketDraftKey());
    const session = createNewTicketFormSession();
    setEditingApplication(null);
    setEditingTicketId(null);
    setTicketRoundPreset(preset);
    setTicketFormSession(session);
    saveTicketFormSession(session);
    setActiveView("tickets");
    setNotice(t("tickets.addingRoundToPerformance"));
  };

  const handleCancelTicketEditing = () => {
    if (ticketFormSession?.mode === "edit") {
      clearDraft(getTicketDraftKey(ticketFormSession.editingTicketId));
    } else {
      clearDraft(getTicketDraftKey());
    }

    setEditingApplication(null);
    setEditingTicketId(null);
    setTicketRoundPreset(null);
    setTicketFormSession(null);
  };

  const handleEdit = (event: EventRecord) => {
    const session = createEditEventFormSession(event.id);
    saveEventFormSession(session);
    setEventFormSession(session);
    setEditingEvent(event);
    setEditingEventId(event.id);
    setEventFormPreset(null);
    setActiveView("add");
    setNotice("");
  };

  const handleDuplicate = (event: EventRecord) => {
    clearDraft(getEventDraftKey(undefined));
    const session = createNewEventFormSession();
    saveEventFormSession(session);
    setEventFormSession(session);
    setEditingEvent(null);
    setEditingEventId(null);
    setEventFormPreset({
      title: event.title,
      artist: event.artist,
      date: event.date,
      doorsOpenTime: event.doorsOpenTime ?? "",
      startTime: event.startTime,
      venueId: event.venueId,
      venueName: event.venueName,
      city: event.city,
      country: event.country,
      prefecture: event.prefecture,
      region: event.region,
      latitude: event.latitude,
      longitude: event.longitude,
      isCustomVenue: event.isCustomVenue,
      ticketType: event.ticketType,
      seat: { ...event.seat },
      notes: event.notes,
      imageUrl: event.imageUrl,
    });
    setActiveView("add");
    setNotice(t("notice.duplicatedForEdit", { defaultValue: "已复制场次，可修改日期或昼夜部时间后保存。" }));
  };

  const handleDelete = async (id: string) => {
    const event = events.find((item) => item.id === id);
    const confirmed = window.confirm(
      t("notice.deleteEventConfirm", { title: event?.title ?? t("notice.thisEvent") }),
    );

    if (!confirmed) {
      return;
    }

    try {
      if (isCloudMode && user) {
        if (event?.imagePath) {
          try {
            await deleteEventImage(event.imagePath);
          } catch (error) {
            console.warn("Failed to delete event image", error);
          }
        }
        await deleteCloudEvent(id, user.id);
      } else {
        deleteLocalEvent(id);
      }
    } catch (error) {
      setNotice(getSaveFailureMessage(error));
      return;
    }

    setWeatherErrors((current) => {
      const next = { ...current };
      delete next[id];
      return next;
    });
    clearDraft(getEventDraftKey(id));
    if (eventFormSession?.mode === "edit" && eventFormSession.editingEventId === id) {
      setEditingEvent(null);
      setEditingEventId(null);
      setEventFormSession(null);
    }
    await refreshEvents();
    setNotice(t("notice.eventDeleted"));
  };

  const translateWeatherError = (message: string) => {
    if (message === "Weather data is only available after the event date.") {
      return t("weather.unavailableFuture");
    }

    if (message === "Venue is required to fetch weather.") {
      return t("weather.venueRequired");
    }

    if (message === "Venue coordinates are required to fetch weather.") {
      return t("weather.coordinatesRequired");
    }

    if (
      message === "This venue does not have coordinates. Please add latitude / longitude to the custom venue before fetching weather." ||
      message === "Custom venue lacks coordinates, weather cannot be fetched automatically."
    ) {
      return t("weather.customVenueMissingCoordinates");
    }

    if (message === "Unable to fetch weather right now. Please check your network connection.") {
      return t("weather.networkError");
    }

    if (message === "Weather service returned an unreadable response.") {
      return t("weather.unreadable");
    }

    if (message === "No hourly weather data was returned for this event.") {
      return t("weather.noHourly");
    }

    if (message === "No temperature data was returned for the selected event time.") {
      return t("weather.noTemperature");
    }

    return message;
  };

  const handleFetchWeather = async (event: EventRecord) => {
    const resolvedCoordinates = resolveVenueCoordinates({
      ...event,
      venues,
      customVenues,
      historicalVenues: extractHistoricalCustomVenues(events, ticketApplications, venues),
    });
    const builtInVenue = getVenueById(event.venueId);
    const venue = resolvedCoordinates
      ? {
          id: event.venueId,
          name: event.venueName || builtInVenue?.name || "",
          city: event.city || builtInVenue?.city || "",
          country: event.country || builtInVenue?.country || "Japan",
          latitude: resolvedCoordinates.latitude,
          longitude: resolvedCoordinates.longitude,
          prefecture: event.prefecture || builtInVenue?.prefecture,
          region: event.region || builtInVenue?.region,
          category: builtInVenue?.category ?? "other",
        }
      : undefined;
    setFetchingWeatherId(event.id);
    setWeatherErrors((current) => ({ ...current, [event.id]: "" }));
    setNotice("");

    try {
      if (!venue) {
        throw new Error("This venue does not have coordinates. Please add latitude / longitude to the custom venue before fetching weather.");
      }

      const weather = await fetchWeatherForEvent(event, venue);
      const updatedEvent = {
        ...event,
        weather,
        updatedAt: new Date().toISOString(),
      };

      if (isCloudMode && user) {
        await updateCloudEvent(updatedEvent, user.id);
      } else {
        updateLocalEvent(updatedEvent);
      }

      await refreshEvents();
      setNotice(t("notice.weatherSaved", { title: event.title }));
    } catch (error) {
      const message = translateWeatherError(
        error instanceof Error ? error.message : t("weather.networkError"),
      );
      setWeatherErrors((current) => ({ ...current, [event.id]: message }));
      setNotice(message);
    } finally {
      setFetchingWeatherId(null);
    }
  };

  const handleLoadSampleData = async () => {
    const sampleEvents = createSampleEvents(venues);

    try {
      if (isCloudMode && user) {
        await Promise.all(sampleEvents.map((event) => addCloudEvent(event, user.id)));
        await refreshEvents();
      } else {
        saveLocalEvents(sampleEvents);
        setEvents(sortByDateDesc(sampleEvents));
        setLocalEventCount(sampleEvents.length);
      }

      setFilters(defaultFilters);
      setNotice(t("notice.sampleLoaded"));
    } catch (error) {
      setNotice(getSaveFailureMessage(error));
    }
  };

  const handleViewVenueMap = (venueId: string) => {
    setSelectedVenueId(venueId);
    setActiveView("venues");
    setNotice("");
  };

  const handlePreRecordDate = (date: string) => {
    clearDraft(getEventDraftKey());
    setEditingEvent(null);
    setEditingEventId(null);
    setEventFormPreset({ date });
    setEventFormSession({
      version: 1,
      mode: "new",
      currentView: "add",
      openedAt: new Date().toISOString(),
      updatedAt: new Date().toISOString(),
    });
    setEventFormFocusRequestId((current) => current + 1);
    setActiveView("add");
    setNotice("");
  };

  const handleImportEventPreset = (preset: EventFormPreset, sourceLabel: string) => {
    clearDraft(getEventDraftKey());
    setEditingEvent(null);
    setEditingEventId(null);
    setEventFormPreset(preset);
    setEventFormSession({
      version: 1,
      mode: "new",
      currentView: "add",
      openedAt: new Date().toISOString(),
      updatedAt: new Date().toISOString(),
    });
    setEventFormFocusRequestId((current) => current + 1);
    setActiveView("add");
    setNotice(t("calendar.importSuccessNotice", { source: sourceLabel }));
  };

  const handleImportLocalDataToCloud = async () => {
    if (!isCloudMode || !user) {
      return;
    }

    const localEvents = getLocalEvents();
    const seenKeys = new Set(events.map(getEventImportKey));
    const eventsToImport = localEvents.filter((event) => {
      const key = getEventImportKey(event);

      if (seenKeys.has(key)) {
        return false;
      }

      seenKeys.add(key);
      return true;
    });

    setIsImportingLocalEvents(true);
    setNotice("");

    try {
      for (const event of eventsToImport) {
        await addCloudEvent(event, user.id);
      }

      await refreshEvents();
      setLocalEventCount(getLocalEvents().length);
      setNotice(t("auth.importedEvents", { count: eventsToImport.length }));
    } catch (error) {
      setNotice(getSaveFailureMessage(error));
    } finally {
      setIsImportingLocalEvents(false);
    }
  };

  const handleDeleteTicketApplication = async (id: string) => {
    const application = ticketApplications.find((item) => item.id === id);
    const confirmed = window.confirm(
      t("notice.deleteTicketConfirm", {
        title: application?.eventTitle ?? t("notice.thisTicket"),
      }),
    );

    if (!confirmed) {
      return;
    }

    try {
      if (isCloudMode && user) {
        await deleteCloudTicketApplication(id, user.id);
      } else {
        deleteTicketApplication(id);
      }

      await refreshTicketApplications();
      clearDraft(getTicketDraftKey(id));
      if (ticketFormSession?.mode === "edit" && ticketFormSession.editingTicketId === id) {
        setEditingApplication(null);
        setEditingTicketId(null);
        setTicketRoundPreset(null);
        setTicketFormSession(null);
      }
      setNotice(t("notice.ticketDeleted"));
    } catch (error) {
      setNotice(getErrorMessage(error, t("notice.ticketSaveFailed")));
    }
  };

  const handleCreateEventFromApplication = (application: TicketApplication) => {
    if (application.linkedEventId) {
      const linkedEvent = events.find((event) => event.id === application.linkedEventId);

      if (linkedEvent) {
        handleEdit(linkedEvent);
        scrollToEventForm();
      }

      setNotice(t("notice.alreadyCreated"));
      return;
    }

    const venue = application.venueId ? getVenueById(application.venueId) : undefined;
    const amountDisplay = getTicketAmountDisplay(application);
    const displayCurrency = getTicketDisplayCurrency(application);
    const ticketNotes = [
      t("notice.createdFromTicket"),
      `- Round: ${
        application.roundName ||
        (application.roundType ? t(`roundType.${application.roundType}`) : t("tickets.lotteryRound"))
      }`,
      application.roundType ? `- Type: ${t(`roundType.${application.roundType}`)}` : "",
      `- Platform: ${t(`platform.${application.platform}`)}`,
      `- Status: ${t(`status.${application.status}`)}`,
      `- Applied: ${getAppliedQuantity(application)}`,
      `- Won: ${getWonQuantity(application)}`,
      `- Paid: ${getPaidQuantity(application)}`,
      typeof amountDisplay === "number" ? `- Amount: ${amountDisplay} ${displayCurrency}` : "",
      application.memo ? `- Memo: ${application.memo}` : "",
    ].filter(Boolean);
    const preset: EventFormPreset = {
      sourceTicketId: application.id,
      title: application.eventTitle ?? "",
      artist: application.artist ?? "",
      date: application.eventDate ?? "",
      doorsOpenTime: "",
      startTime: "",
      venueId: venue?.id ?? application.venueId ?? (application.venueName ? buildCustomVenueId(application.venueName, application.city) : ""),
      venueName: venue?.name ?? application.venueName ?? "",
      city: venue?.city ?? application.city ?? (application.venueName ? "Unknown" : ""),
      country: venue?.country ?? application.country ?? "Japan",
      prefecture: venue?.prefecture ?? application.prefecture,
      region: venue?.region ?? application.region,
      latitude: venue?.latitude ?? application.latitude,
      longitude: venue?.longitude ?? application.longitude,
      isCustomVenue: venue ? false : Boolean(application.isCustomVenue || application.venueId?.startsWith("custom:") || application.venueName),
      ticketType: application.ticketType ?? "",
      seat: {
        gate: "",
        level: "",
        block: "",
        row: "",
        number: "",
      },
      notes: ticketNotes.join("\n"),
    };

    const session = createNewEventFormSession(application.id);
    clearDraft(getEventFromTicketDraftKey(application.id));
    saveEventFormSession(session);
    setEventFormSession(session);
    setEditingEvent(null);
    setEditingEventId(null);
    setEventFormPreset(preset);
    setActiveView("add");
    setNotice("");
    scrollToEventForm();
  };

  const handleImportLocalTicketsToCloud = async () => {
    if (!isCloudMode || !user) {
      return;
    }

    const localTickets = getTicketApplications();
    const seenKeys = new Set(ticketApplications.map(getTicketImportKey));
    const ticketsToImport = localTickets.filter((application) => {
      const key = getTicketImportKey(application);

      if (seenKeys.has(key)) {
        return false;
      }

      seenKeys.add(key);
      return true;
    });

    setIsImportingLocalTickets(true);
    setNotice("");

    try {
      for (const application of ticketsToImport) {
        await addCloudTicketApplication(application, user.id);
      }

      await refreshTicketApplications();
      setLocalTicketCount(getTicketApplications().length);
      setNotice(t("auth.importedTickets", { count: ticketsToImport.length }));
    } catch (error) {
      setNotice(getErrorMessage(error, t("notice.ticketSaveFailed")));
    } finally {
      setIsImportingLocalTickets(false);
    }
  };

  const handleCreateCustomVenue = async (input: CustomVenueInput) => {
    try {
      const savedVenue = await createCustomVenue(input, isCloudMode && user ? user.id : undefined);
      setCustomVenues((current) => {
        const nextVenues = [savedVenue, ...current.filter((venue) => venue.id !== savedVenue.id)];
        return nextVenues.sort(
          (first, second) =>
            second.updatedAt.localeCompare(first.updatedAt) || first.name.localeCompare(second.name),
        );
      });
      setCustomVenueError("");
      setNotice(t("venueSearch.savedToCustomVenues"));
      return savedVenue;
    } catch (error) {
      const message = getErrorMessage(error, t("venueSearch.failedSaveCustomVenue"));
      setCustomVenueError(message);
      setNotice(message);
      throw error instanceof Error ? error : new Error(message);
    }
  };

  const handleUpdateCustomVenue = async (id: string, updates: CustomVenueUpdate) => {
    try {
      const savedVenue = await updateCustomVenue(id, updates, isCloudMode && user ? user.id : undefined);
      setCustomVenues((current) =>
        current
          .map((venue) => (venue.id === id ? savedVenue : venue))
          .sort(
            (first, second) =>
              second.updatedAt.localeCompare(first.updatedAt) || first.name.localeCompare(second.name),
          ),
      );
      setCustomVenueError("");
      setNotice(t("customVenues.updated"));
      return savedVenue;
    } catch (error) {
      const message = getErrorMessage(error, t("customVenues.saveFailed"));
      setCustomVenueError(message);
      setNotice(message);
      throw error instanceof Error ? error : new Error(message);
    }
  };

  const handleDeleteCustomVenue = async (id: string) => {
    try {
      await deleteCustomVenue(id, isCloudMode && user ? user.id : undefined);
      setCustomVenues((current) => current.filter((venue) => venue.id !== id));
      setCustomVenueError("");
      setNotice(t("customVenues.deleted"));
    } catch (error) {
      const message = getErrorMessage(error, t("customVenues.deleteFailed"));
      setCustomVenueError(message);
      setNotice(message);
      throw error instanceof Error ? error : new Error(message);
    }
  };

  const handleImportBackup = async (
    backup: StageLogBackup,
    importMode: BackupImportMode,
  ): Promise<BackupImportResult> => {
    const backupEvents = backup.data.events.map(normalizeBackupEvent);
    const backupTickets = (backup.data.ticketApplications ?? []).map(normalizeBackupTicketApplication);
    const backupCustomVenues = (backup.data.customVenues ?? []).map(normalizeBackupCustomVenue);
    let importedEvents = 0;
    let importedTickets = 0;
    let skippedDuplicates = 0;
    const errors: string[] = [];

    const applyBackupSettings = async () => {
      const backupLanguage = backup.data.settings?.language;
      const backupTheme = backup.data.settings?.theme;

      if (backupLanguage === "en" || backupLanguage === "zh") {
        await updateLanguageSetting(backupLanguage);
      }

      if (isAppTheme(backupTheme ?? null)) {
        await updateThemeSetting(backupTheme as AppTheme);
      }
    };

    if (isCloudMode && user) {
      const existingEventKeys = new Set(events.map(getEventBackupKey));
      const existingTicketKeys = new Set(ticketApplications.map(getTicketBackupKey));
      const existingCustomVenueIds = new Set(customVenues.map((venue) => venue.id));

      for (const event of backupEvents) {
        const key = getEventBackupKey(event);

        if (existingEventKeys.has(key)) {
          skippedDuplicates += 1;
          continue;
        }

        existingEventKeys.add(key);

        try {
          await addCloudEvent(event, user.id);
          importedEvents += 1;
        } catch (error) {
          errors.push(getErrorMessage(error, t("auth.failedSaveEvent")));
        }
      }

      for (const application of backupTickets) {
        const key = getTicketBackupKey(application);

        if (existingTicketKeys.has(key)) {
          skippedDuplicates += 1;
          continue;
        }

        existingTicketKeys.add(key);

        try {
          await addCloudTicketApplication(application, user.id);
          importedTickets += 1;
        } catch (error) {
          errors.push(getErrorMessage(error, t("notice.ticketSaveFailed")));
        }
      }

      for (const venue of backupCustomVenues) {
        if (existingCustomVenueIds.has(venue.id)) {
          skippedDuplicates += 1;
          continue;
        }

        existingCustomVenueIds.add(venue.id);

        try {
          await createCustomVenue({ ...venue, userId: undefined }, user.id);
        } catch (error) {
          errors.push(getErrorMessage(error, t("venueSearch.failedSaveCustomVenue")));
        }
      }

      await applyBackupSettings();
      await refreshEvents();
      await refreshTicketApplications();
      await refreshCustomVenues();
    } else if (importMode === "replace-local") {
      const importedLocalEvents = backupEvents.map((event) => ({ ...event, id: event.id || crypto.randomUUID() }));
      const importedLocalTickets = backupTickets.map((application) => ({
        ...application,
        id: application.id || crypto.randomUUID(),
      }));
      const importedLocalCustomVenues = backupCustomVenues.map((venue) => ({ ...venue, userId: undefined }));

      saveLocalEvents(sortByDateDesc(importedLocalEvents));
      saveTicketApplications(importedLocalTickets);
      saveLocalCustomVenues(importedLocalCustomVenues);
      setEvents(sortByDateDesc(importedLocalEvents));
      setTicketApplications(importedLocalTickets);
      setCustomVenues(importedLocalCustomVenues);
      setLocalEventCount(importedLocalEvents.length);
      setLocalTicketCount(importedLocalTickets.length);
      importedEvents = importedLocalEvents.length;
      importedTickets = importedLocalTickets.length;
      await applyBackupSettings();
    } else {
      const existingEvents = getLocalEvents();
      const existingTickets = getTicketApplications();
      const existingCustomVenues = getLocalCustomVenues();
      const existingEventKeys = new Set(existingEvents.map(getEventBackupKey));
      const existingTicketKeys = new Set(existingTickets.map(getTicketBackupKey));
      const existingCustomVenueIds = new Set(existingCustomVenues.map((venue) => venue.id));
      const existingEventIds = new Set(existingEvents.map((event) => event.id));
      const existingTicketIds = new Set(existingTickets.map((application) => application.id));
      const eventsToImport: EventRecord[] = [];
      const ticketsToImport: TicketApplication[] = [];
      const customVenuesToImport: CustomVenue[] = [];

      for (const event of backupEvents) {
        const key = getEventBackupKey(event);

        if (existingEventKeys.has(key)) {
          skippedDuplicates += 1;
          continue;
        }

        const nextEvent = { ...event };

        if (!nextEvent.id || existingEventIds.has(nextEvent.id)) {
          nextEvent.id = crypto.randomUUID();
        }

        existingEventKeys.add(key);
        existingEventIds.add(nextEvent.id);
        eventsToImport.push(nextEvent);
      }

      for (const application of backupTickets) {
        const key = getTicketBackupKey(application);

        if (existingTicketKeys.has(key)) {
          skippedDuplicates += 1;
          continue;
        }

        const nextApplication = { ...application };

        if (!nextApplication.id || existingTicketIds.has(nextApplication.id)) {
          nextApplication.id = crypto.randomUUID();
        }

        existingTicketKeys.add(key);
        existingTicketIds.add(nextApplication.id);
        ticketsToImport.push(nextApplication);
      }

      for (const venue of backupCustomVenues) {
        if (existingCustomVenueIds.has(venue.id)) {
          skippedDuplicates += 1;
          continue;
        }

        existingCustomVenueIds.add(venue.id);
        customVenuesToImport.push({ ...venue, userId: undefined });
      }

      const nextEvents = sortByDateDesc([...eventsToImport, ...existingEvents]);
      const nextTickets = [...ticketsToImport, ...existingTickets];
      const nextCustomVenues = [...customVenuesToImport, ...existingCustomVenues].sort(
        (first, second) =>
          second.updatedAt.localeCompare(first.updatedAt) || first.name.localeCompare(second.name),
      );
      saveLocalEvents(nextEvents);
      saveTicketApplications(nextTickets);
      saveLocalCustomVenues(nextCustomVenues);
      setEvents(nextEvents);
      setTicketApplications(nextTickets);
      setCustomVenues(nextCustomVenues);
      setLocalEventCount(nextEvents.length);
      setLocalTicketCount(nextTickets.length);
      importedEvents = eventsToImport.length;
      importedTickets = ticketsToImport.length;
      await applyBackupSettings();
    }

    if (errors.length > 0) {
      throw new Error(errors.slice(0, 3).join(" / "));
    }

    return {
      importedEvents,
      importedTickets,
      skippedDuplicates,
    };
  };

  useEffect(() => {
    syncViewToUrl(activeView, false);
  }, [activeView]);

  // Cross-device real-time & foreground sync (Supabase Realtime + focus/visibility + gentle foreground interval)
  useEffect(() => {
    if (!isCloudMode || !user || !supabase) {
      return undefined;
    }

    let lastSyncAt = Date.now();
    const triggerRefresh = (force = false) => {
      const now = Date.now();
      if (!force && now - lastSyncAt < 6000) return;
      lastSyncAt = now;
      void refreshEvents({ silent: true });
      void refreshTicketApplications({ silent: true });
    };

    const channel = supabase
      .channel(`stagelog-sync-${user.id}`)
      .on(
        "postgres_changes",
        { event: "*", schema: "public", table: "events", filter: `user_id=eq.${user.id}` },
        () => triggerRefresh(true),
      )
      .on(
        "postgres_changes",
        { event: "*", schema: "public", table: "ticket_applications", filter: `user_id=eq.${user.id}` },
        () => triggerRefresh(true),
      )
      .subscribe();

    const handleFocus = () => triggerRefresh(false);
    const handleVisibility = () => {
      if (document.visibilityState === "visible") {
        triggerRefresh(false);
      }
    };

    window.addEventListener("focus", handleFocus);
    document.addEventListener("visibilitychange", handleVisibility);
    const intervalId = window.setInterval(() => {
      if (document.visibilityState === "visible") {
        triggerRefresh(false);
      }
    }, 20000);

    return () => {
      window.removeEventListener("focus", handleFocus);
      document.removeEventListener("visibilitychange", handleVisibility);
      window.clearInterval(intervalId);
      void supabase?.removeChannel(channel);
    };
  }, [isCloudMode, user, refreshEvents, refreshTicketApplications]);

  useEffect(() => {
    const handlePopState = () => {
      const nextView = getViewFromUrl() ?? "events";
      setActiveView(nextView);
    };

    window.addEventListener("popstate", handlePopState);
    return () => window.removeEventListener("popstate", handlePopState);
  }, []);

  const heroSummary = useMemo(() => {
    const currentYear = String(new Date().getFullYear());
    const thisYearCount = events.filter((event) => getEventYear(event.date) === currentYear).length;
    const uniqueVenues = new Set(
      events.map((event) => event.venueId || event.venueName).filter(Boolean),
    ).size;

    return {
      total: events.length,
      thisYear: thisYearCount,
      venues: uniqueVenues,
    };
  }, [events]);

  const isEventsResolving = !hasResolvedEventsOnce && (authLoading || eventsLoading);
  const currentEditingEvent = editingEventId
    ? events.find((event) => event.id === editingEventId) ?? null
    : null;
  const isEditingEventLoading = activeView === "add" && Boolean(editingEventId) && isEventsResolving && !currentEditingEvent;
  const isEditingEventMissing = activeView === "add" && Boolean(editingEventId) && !isEventsResolving && !currentEditingEvent;
  const currentEditingApplication = editingTicketId
    ? ticketApplications.find((application) => application.id === editingTicketId) ??
      (editingApplication?.id === editingTicketId ? editingApplication : null)
    : null;
  const isEditingTicketLoading =
    activeView === "tickets" && Boolean(editingTicketId) && (authLoading || ticketsLoading) && !currentEditingApplication;
  const isEditingTicketMissing =
    activeView === "tickets" && Boolean(editingTicketId) && !authLoading && !ticketsLoading && !currentEditingApplication;

  return (
    <div className="app-shell" data-theme={theme}>
      <Header
        activeView={activeView}
        theme={theme}
        totalEvents={events.length}
        isCloudMode={isCloudMode}
        isSyncing={eventsLoading || ticketsLoading || customVenuesLoading}
        hasSyncError={Boolean(cloudError || customVenueError)}
        localEventCount={localEventCount}
        localTicketCount={localTicketCount}
        events={events}
        customVenues={customVenues}
        ticketApplications={ticketApplications}
        profile={profile}
        language={language}
        userEmail={user?.email}
        isImportingLocalEvents={isImportingLocalEvents}
        isImportingLocalTickets={isImportingLocalTickets}
        onNavigate={handleNavigate}
        onThemeChange={handleThemeChange}
        onImportLocalEvents={handleImportLocalDataToCloud}
        onImportLocalTickets={handleImportLocalTicketsToCloud}
        onImportBackup={handleImportBackup}
      />
      <MobileBottomNav activeView={activeView} onNavigate={handleNavigate} />
      <FloatingAddButton onNavigate={handleNavigate} />

      <main className="app-main">
        {cloudError || customVenueError ? (
          <div className="sync-error-banner" role="alert">
            <span>{cloudError || customVenueError}</span>
          </div>
        ) : null}

        {isSharePosterOpen ? (
          <Suspense fallback={null}>
            <SharePosterModal
              events={events}
              isOpen={isSharePosterOpen}
              theme={theme}
              ticketApplications={ticketApplications}
              onClose={() => setIsSharePosterOpen(false)}
            />
          </Suspense>
        ) : null}

        <div className="view-stage" key={activeView === "add" ? "events" : activeView} data-nav-dir={navDirection}>
          {activeView === "events" || activeView === "add" ? (
            <>
              <section className="workspace-header">
                <div className="workspace-header__left">
                  <h2 className="workspace-header__title">{t("nav.events")}</h2>
                  <div className="workspace-header__kpis tabular-nums" aria-label={t("events.savedRecords")}>
                    <span className="workspace-kpi">
                      <strong>{heroSummary.total}</strong>
                      <span>{t("app.statTotal")}</span>
                    </span>
                    <span className="workspace-kpi__dot" aria-hidden="true">·</span>
                    <span className="workspace-kpi">
                      <strong>{heroSummary.thisYear}</strong>
                      <span>{t("app.statThisYear")}</span>
                    </span>
                    <span className="workspace-kpi__dot" aria-hidden="true">·</span>
                    <span className="workspace-kpi">
                      <strong>{heroSummary.venues}</strong>
                      <span>{t("app.statVenues")}</span>
                    </span>
                  </div>
                </div>
                <div className="workspace-header__actions">
                  <button
                    className="ghost-button workspace-header__btn"
                    type="button"
                    onClick={() => setIsSharePosterOpen(true)}
                  >
                    <Sparkles size={15} aria-hidden="true" />
                    {t("sharePoster.cta")}
                  </button>
                  <button
                    className="primary-button workspace-header__btn"
                    type="button"
                    onClick={() => handleNavigate("add")}
                  >
                    <Plus size={15} aria-hidden="true" />
                    {t("nav.add")}
                  </button>
                </div>
              </section>

              <FilterBar
                artists={filterOptions.artists}
                filters={filters}
                venues={filterOptions.venues}
                years={filterOptions.years}
                onChange={setFilters}
                onClear={() => setFilters(defaultFilters)}
              />
              {isEventsResolving ? (
                <ViewSkeleton variant="cards" label={t("auth.loadingCloudEvents")} />
              ) : (
                <EventList
                  customVenues={customVenues}
                  events={filteredEvents}
                  fetchingWeatherId={fetchingWeatherId}
                  isCompletelyEmpty={events.length === 0}
                  weatherErrors={weatherErrors}
                  onDelete={handleDelete}
                  onDuplicate={handleDuplicate}
                  onEdit={handleEdit}
                  onFetchWeather={handleFetchWeather}
                  onLoadSampleData={handleLoadSampleData}
                  onViewVenueMap={handleViewVenueMap}
                />
              )}
            </>
          ) : null}

          {activeView === "calendar" || activeView === "timeline" ? (
            <>
              <SubViewTabs
                activeId={activeView}
                ariaLabel={t("nav.calendar")}
                items={[
                  { id: "calendar", label: t("nav.calendar"), icon: CalendarDays },
                  { id: "timeline", label: t("nav.timeline"), icon: Clock3 },
                ]}
                onChange={(nextTab) => handleNavigate(nextTab)}
              />
              {activeView === "calendar" ? (
                <Suspense fallback={<ViewSkeleton variant="panel" label={t("nav.calendar")} />}>
                  <CalendarView
                    customVenues={customVenues}
                    events={events}
                    ticketApplications={ticketApplications}
                    venues={venues}
                    onEditEvent={handleEdit}
                    onImportEventPreset={handleImportEventPreset}
                    onPreRecordDate={handlePreRecordDate}
                  />
                </Suspense>
              ) : (
                <Suspense fallback={<ViewSkeleton variant="panel" label={t("nav.timeline")} />}>
                  <Timeline events={events} onEdit={handleEdit} />
                </Suspense>
              )}
            </>
          ) : null}

          {activeView === "footprint" || activeView === "venues" ? (
            <>
              <SubViewTabs
                activeId={activeView}
                ariaLabel={t("nav.explore")}
                items={[
                  { id: "footprint", label: t("nav.footprint"), icon: Map },
                  { id: "venues", label: t("nav.venues"), icon: MapPinned },
                ]}
                onChange={(nextTab) => handleNavigate(nextTab)}
              />
              {activeView === "footprint" ? (
                <Suspense fallback={<ViewSkeleton variant="map" label={t("nav.footprint")} />}>
                  <FootprintMapPage customVenues={customVenues} events={events} venues={venues} />
                </Suspense>
              ) : (
                <Suspense fallback={<ViewSkeleton variant="cards" label={t("nav.venues")} />}>
                  <VenuesPage
                    customVenueError={customVenueError}
                    customVenues={customVenues}
                    customVenuesLoading={customVenuesLoading}
                    events={events}
                    selectedVenueId={selectedVenueId}
                    ticketApplications={ticketApplications}
                    onCreateCustomVenue={handleCreateCustomVenue}
                    onDeleteCustomVenue={handleDeleteCustomVenue}
                    onEdit={handleEdit}
                    onUpdateCustomVenue={handleUpdateCustomVenue}
                  />
                </Suspense>
              )}
            </>
          ) : null}

          {activeView === "statistics" || activeView === "analytics" ? (
            <>
              <SubViewTabs
                activeId={activeView}
                ariaLabel={t("nav.insights")}
                items={[
                  { id: "statistics", label: t("nav.statistics"), icon: BarChart3 },
                  { id: "analytics", label: t("nav.analytics"), icon: LineChart },
                ]}
                onChange={(nextTab) => handleNavigate(nextTab)}
              />
              {activeView === "statistics" ? (
                <Suspense fallback={<ViewSkeleton variant="panel" label={t("nav.statistics")} />}>
                  <Statistics events={events} ticketApplications={ticketApplications} />
                </Suspense>
              ) : (
                <Suspense fallback={<ViewSkeleton variant="panel" label={t("nav.analytics")} />}>
                  <Analytics events={events} ticketApplications={ticketApplications} venues={venues} />
                </Suspense>
              )}
            </>
          ) : null}

          {activeView === "tickets" ? (
            <Suspense fallback={<ViewSkeleton variant="panel" label={t("nav.tickets")} />}>
              <TicketManager
                applications={ticketApplications}
                customVenues={customVenues}
                editingApplication={currentEditingApplication}
                events={events}
                isEditingApplicationLoading={isEditingTicketLoading}
                isEditingApplicationMissing={isEditingTicketMissing}
                roundPreset={ticketRoundPreset}
                venues={venues}
                onAddRoundToGroup={handleAddTicketRoundToGroup}
                onCancelEditing={handleCancelTicketEditing}
                onCreateEventRecord={handleCreateEventFromApplication}
                onCreateCustomVenue={handleCreateCustomVenue}
                onDelete={handleDeleteTicketApplication}
                onEdit={handleEditTicketApplication}
                onSave={handleSaveTicketApplication}
                onStartNewTicket={handleStartNewTicketApplication}
              />
            </Suspense>
          ) : null}

          {activeView === "add" ? (
            <div
              className="slide-over-backdrop"
              role="dialog"
              aria-modal="true"
              onClick={(event) => {
                if (event.target === event.currentTarget) {
                  setEditingEvent(null);
                  setEditingEventId(null);
                  setEventFormPreset(null);
                  setEventFormSession(null);
                  setActiveView("events");
                }
              }}
            >
              <div ref={eventFormRef} className="slide-over-panel event-form-anchor">
                {isEditingEventLoading ? (
                  <ViewSkeleton variant="form" label={t("auth.loadingCloudEvents")} />
                ) : isEditingEventMissing ? (
                  <section className="empty-state">
                    <h2>{t("eventForm.notFound")}</h2>
                  </section>
                ) : (
                  <Suspense fallback={<ViewSkeleton variant="form" label={t("nav.add")} />}>
                    <EventForm
                      customVenues={customVenues}
                      draftKeyOverride={
                        eventSourceTicketId ? getEventFromTicketDraftKey(eventSourceTicketId) : undefined
                      }
                      editingEvent={currentEditingEvent}
                      eventPreset={eventFormPreset}
                      events={events}
                      focusRequestId={eventFormFocusRequestId}
                      initialFocus={eventSourceTicketId ? "title" : null}
                      isSaving={isSavingEvent}
                      useCloudImages={isCloudMode}
                      venues={venues}
                      onCreateCustomVenue={handleCreateCustomVenue}
                      onCancelEditing={() => {
                        if (eventFormSession?.mode === "edit") {
                          clearDraft(getEventDraftKey(eventFormSession.editingEventId));
                        } else {
                          clearDraft(getEventDraftKey());
                        }
                        if (eventSourceTicketId) {
                          clearDraft(getEventFromTicketDraftKey(eventSourceTicketId));
                        }
                        setEditingEvent(null);
                        setEditingEventId(null);
                        setEventFormPreset(null);
                        setEventFormSession(null);
                        setActiveView("events");
                      }}
                      onSave={handleSaveEvent}
                    />
                  </Suspense>
                )}
              </div>
            </div>
          ) : null}
        </div>
      </main>

      <Toast message={notice} onDismiss={() => setNotice("")} />
    </div>
  );
}

export default App;
