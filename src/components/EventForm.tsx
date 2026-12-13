import { Save, X } from "lucide-react";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import type { ChangeEvent, FormEvent } from "react";
import { useTranslation } from "react-i18next";
import { clearDraft, getDraft, getEventDraftKey, hasDraft, saveDraft } from "../services/draftStorage";
import { CLOUD_IMAGE_MAX_SIZE_BYTES, CLOUD_IMAGE_MIME_TYPES } from "../services/storageService";
import type { CustomVenueInput } from "../services/customVenueService";
import type { EventFormPreset, EventFormValues, EventRecord, SeatInfo, Venue } from "../types/event";
import type { CustomVenue } from "../types/venue";
import type { VenueValue } from "../utils/venueSearchUtils";
import { VenueCombobox } from "./VenueCombobox";

interface EventFormProps {
  venues: Venue[];
  customVenues?: CustomVenue[];
  events?: EventRecord[];
  editingEvent?: EventRecord | null;
  eventPreset?: EventFormPreset | null;
  draftKeyOverride?: string;
  initialFocus?: "title" | null;
  focusRequestId?: number;
  useCloudImages?: boolean;
  isSaving?: boolean;
  onCreateCustomVenue?: (input: CustomVenueInput) => Promise<CustomVenue> | CustomVenue;
  onSave: (values: EventFormValues) => void | Promise<void>;
  onCancelEditing: () => void;
}

const compressImageOnCanvas = (
  file: File,
  maxDim = 760,
  quality = 0.74,
): Promise<{ dataUrl: string; blob: Blob }> =>
  new Promise((resolve, reject) => {
    const objectUrl = URL.createObjectURL(file);
    const img = new Image();
    img.onload = () => {
      URL.revokeObjectURL(objectUrl);
      const scale = Math.min(maxDim / Math.max(img.width, 1), maxDim / Math.max(img.height, 1), 1);
      const targetW = Math.max(1, Math.round(img.width * scale));
      const targetH = Math.max(1, Math.round(img.height * scale));
      const canvas = document.createElement("canvas");
      canvas.width = targetW;
      canvas.height = targetH;
      const ctx = canvas.getContext("2d");
      if (!ctx) {
        reject(new Error("Canvas unavailable"));
        return;
      }
      ctx.drawImage(img, 0, 0, targetW, targetH);
      const dataUrl = canvas.toDataURL("image/jpeg", quality);
      canvas.toBlob(
        (blob) => {
          if (!blob) {
            reject(new Error("Compression failed"));
            return;
          }
          resolve({ dataUrl, blob });
        },
        "image/jpeg",
        quality,
      );
    };
    img.onerror = () => {
      URL.revokeObjectURL(objectUrl);
      reject(new Error("Image decode failed"));
    };
    img.src = objectUrl;
  });

const emptySeat: SeatInfo = {
  gate: "",
  level: "",
  block: "",
  row: "",
  number: "",
};

const MAX_IMAGE_SIZE_BYTES = 1.5 * 1024 * 1024;

type EventDraftPayload = EventFormValues & {
  imageFileName?: string;
};

const createInitialValues = (
  venues: Venue[],
  editingEvent?: EventRecord | null,
  eventPreset?: EventFormPreset | null,
): EventFormValues => {
  const defaultVenue = venues[0];

  if (editingEvent) {
    return {
      title: editingEvent.title,
      artist: editingEvent.artist,
      date: editingEvent.date,
      doorsOpenTime: editingEvent.doorsOpenTime ?? "",
      startTime: editingEvent.startTime,
      venueId: editingEvent.venueId,
      venueName: editingEvent.venueName,
      city: editingEvent.city,
      country: editingEvent.country,
      prefecture: editingEvent.prefecture,
      region: editingEvent.region,
      latitude: editingEvent.latitude,
      longitude: editingEvent.longitude,
      isCustomVenue: editingEvent.isCustomVenue ?? editingEvent.venueId.startsWith("custom:"),
      ticketType: editingEvent.ticketType,
      seat: { ...emptySeat, ...(editingEvent.seat ?? {}) },
      imageUrl: editingEvent.imageUrl,
      imagePath: editingEvent.imagePath,
      notes: editingEvent.notes,
    };
  }

  const newValues: EventFormValues = {
    title: "",
    artist: "",
    date: "",
    doorsOpenTime: "",
    startTime: "",
    venueId: defaultVenue?.id ?? "",
    venueName: defaultVenue?.name ?? "",
    city: defaultVenue?.city ?? "",
    country: defaultVenue?.country ?? "Japan",
    prefecture: defaultVenue?.prefecture,
    region: defaultVenue?.region,
    latitude: defaultVenue?.latitude,
    longitude: defaultVenue?.longitude,
    isCustomVenue: false,
    ticketType: "",
    seat: emptySeat,
    imageUrl: undefined,
    imagePath: undefined,
    notes: "",
  };

  if (!eventPreset) {
    return newValues;
  }

  const { sourceTicketId: _sourceTicketId, ...presetValues } = eventPreset;

  return {
    ...newValues,
    ...presetValues,
    seat: { ...emptySeat, ...(eventPreset.seat ?? {}) },
    imageFile: undefined,
    removeImage: false,
  };
};

export function EventForm({
  venues,
  customVenues = [],
  events = [],
  editingEvent,
  eventPreset = null,
  draftKeyOverride,
  initialFocus = null,
  focusRequestId = 0,
  useCloudImages = false,
  isSaving = false,
  onCreateCustomVenue,
  onSave,
  onCancelEditing,
}: EventFormProps) {
  const { t } = useTranslation();
  const [values, setValues] = useState<EventFormValues>(() => createInitialValues(venues, editingEvent, eventPreset));
  const [imageError, setImageError] = useState("");
  const [draftStatus, setDraftStatus] = useState("");
  const [hasAutoRestoredDraft, setHasAutoRestoredDraft] = useState(false);
  const [isDirty, setIsDirty] = useState(false);
  const [isCalibratingVenue, setIsCalibratingVenue] = useState(false);
  const [calibrationNote, setCalibrationNote] = useState("");
  const valuesRef = useRef(values);
  const isDirtyRef = useRef(false);
  const titleRef = useRef<HTMLInputElement | null>(null);
  const draftKey = useMemo(
    () => draftKeyOverride ?? getEventDraftKey(editingEvent?.id),
    [draftKeyOverride, editingEvent?.id],
  );

  useEffect(() => {
    const initialValues = createInitialValues(venues, editingEvent, eventPreset);
    const draft = getDraft<EventDraftPayload>(draftKey);

    if (draft) {
      setValues({
        ...initialValues,
        ...draft,
        imageFile: undefined,
        seat: { ...emptySeat, ...(draft.seat ?? {}) },
      });
      setImageError(draft.imageFileName ? t("draft.imageReload") : "");
      setDraftStatus(t("draft.autoRestored"));
      setHasAutoRestoredDraft(true);
      setIsDirty(true);
      isDirtyRef.current = true;
      return;
    }

    setValues(initialValues);
    setImageError("");
    setDraftStatus("");
    setHasAutoRestoredDraft(false);
    setIsDirty(false);
    isDirtyRef.current = false;
  }, [draftKey, editingEvent, eventPreset, t, venues]);

  useEffect(() => {
    valuesRef.current = values;
  }, [values]);

  useEffect(() => {
    isDirtyRef.current = isDirty;
  }, [isDirty]);

  useEffect(() => {
    if (initialFocus !== "title") {
      return;
    }

    const timer = window.setTimeout(() => {
      titleRef.current?.focus();
    }, 300);

    return () => window.clearTimeout(timer);
  }, [focusRequestId, initialFocus]);

  const selectedVenue = useMemo(
    () => venues.find((venue) => venue.id === values.venueId),
    [venues, values.venueId],
  );

  useEffect(() => {
    if (!values.venueId || !values.isCustomVenue) {
      return;
    }

    const selectedCustomVenue = customVenues.find((venue) => venue.id === values.venueId);

    if (!selectedCustomVenue) {
      return;
    }

    const shouldSyncLatitude =
      typeof values.latitude !== "number" && typeof selectedCustomVenue.latitude === "number";
    const shouldSyncLongitude =
      typeof values.longitude !== "number" && typeof selectedCustomVenue.longitude === "number";

    if (!shouldSyncLatitude && !shouldSyncLongitude) {
      return;
    }

    setValues((current) => ({
      ...current,
      latitude: shouldSyncLatitude ? selectedCustomVenue.latitude : current.latitude,
      longitude: shouldSyncLongitude ? selectedCustomVenue.longitude : current.longitude,
    }));
  }, [
    customVenues,
    values.isCustomVenue,
    values.latitude,
    values.longitude,
    values.venueId,
  ]);

  const updateValue = (field: keyof Omit<EventFormValues, "seat">, value: string) => {
    setIsDirty(true);
    setValues((current) => ({ ...current, [field]: value }));
  };

  const updateSeat = (field: keyof SeatInfo, value: string) => {
    setIsDirty(true);
    setValues((current) => ({
      ...current,
      seat: {
        ...current.seat,
        [field]: value,
      },
    }));
  };

  const updateVenue = (venue: VenueValue) => {
    setIsDirty(true);
    setValues((current) => ({
      ...current,
      venueId: venue.venueId ?? "",
      venueName: venue.venueName ?? "",
      city: venue.city ?? "",
      country: venue.country ?? "Japan",
      prefecture: venue.prefecture,
      region: venue.region,
      latitude: venue.latitude,
      longitude: venue.longitude,
      isCustomVenue: venue.isCustomVenue ?? false,
      seat: venue.isCustomVenue
        ? {
            gate: current.seat.gate,
            level: current.seat.level,
            block: current.seat.block,
            row: current.seat.row,
            number: current.seat.number,
          }
        : current.seat,
    }));
  };

  const createDraftPayload = useCallback(
    (currentValues: EventFormValues): EventDraftPayload => {
      const venue = venues.find((item) => item.id === currentValues.venueId);
      const imageUrl =
        currentValues.imageUrl && !currentValues.imageUrl.startsWith("blob:")
          ? currentValues.imageUrl
          : undefined;

      return {
        ...currentValues,
        imageUrl,
        imageFile: undefined,
        imageFileName: currentValues.imageFile?.name,
        venueName: currentValues.venueName || venue?.name || "",
        city: currentValues.city || venue?.city || "",
        country: currentValues.country || venue?.country || "Japan",
      };
    },
    [venues],
  );

  const saveCurrentDraft = useCallback(() => {
    if (!isDirtyRef.current) {
      return;
    }

    saveDraft(draftKey, createDraftPayload(valuesRef.current));
    setDraftStatus(t("draft.saved"));
  }, [createDraftPayload, draftKey, t]);

  useEffect(() => {
    if (!isDirty) {
      return undefined;
    }

    const timer = window.setTimeout(() => {
      saveCurrentDraft();
    }, 500);

    return () => window.clearTimeout(timer);
  }, [isDirty, saveCurrentDraft, values]);

  useEffect(() => {
    const handleVisibilityChange = () => {
      if (document.visibilityState === "hidden") {
        saveCurrentDraft();
      }
    };

    const handlePageHide = () => {
      saveCurrentDraft();
    };

    const handleBeforeUnload = (event: BeforeUnloadEvent) => {
      if (!isDirtyRef.current) {
        return;
      }

      saveCurrentDraft();
      event.preventDefault();
      event.returnValue = "";
    };

    document.addEventListener("visibilitychange", handleVisibilityChange);
    window.addEventListener("pagehide", handlePageHide);
    window.addEventListener("beforeunload", handleBeforeUnload);

    return () => {
      document.removeEventListener("visibilitychange", handleVisibilityChange);
      window.removeEventListener("pagehide", handlePageHide);
      window.removeEventListener("beforeunload", handleBeforeUnload);
    };
  }, [saveCurrentDraft]);

  useEffect(
    () => () => {
      saveCurrentDraft();
    },
    [saveCurrentDraft],
  );

  const discardDraft = () => {
    clearDraft(draftKey);
    setValues(createInitialValues(venues, editingEvent));
    setImageError("");
    setDraftStatus(t("draft.discarded"));
    setHasAutoRestoredDraft(false);
    setIsDirty(false);
    isDirtyRef.current = false;
  };

  const handleCancelEditing = () => {
    if (isDirty && hasDraft(draftKey)) {
      const confirmed = window.confirm(`${t("draft.unsavedChanges")}. ${t("draft.saved")}`);

      if (!confirmed) {
        return;
      }
    }

    clearDraft(draftKey);
    onCancelEditing();
  };

  const handleImageChange = async (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    setImageError("");

    if (!file) {
      return;
    }

    if (!file.type.startsWith("image/") || (useCloudImages && !CLOUD_IMAGE_MIME_TYPES.includes(file.type))) {
      setImageError(t("storage.onlyImages"));
      event.target.value = "";
      return;
    }

    try {
      const { dataUrl, blob } = await compressImageOnCanvas(file, 760, 0.74);
      const maxSize = useCloudImages ? CLOUD_IMAGE_MAX_SIZE_BYTES : MAX_IMAGE_SIZE_BYTES;
      if (blob.size > maxSize) {
        setImageError(t("storage.imageTooLarge"));
        event.target.value = "";
        return;
      }

      if (useCloudImages) {
        const baseName = file.name.replace(/\.[^.]+$/, "") || "ticket-photo";
        const compressedFile = new File([blob], `${baseName}.jpg`, { type: "image/jpeg" });
        updateValue("imageUrl", dataUrl);
        setValues((current) => ({ ...current, imageFile: compressedFile, removeImage: false }));
        return;
      }

      updateValue("imageUrl", dataUrl);
      setValues((current) => ({ ...current, imageFile: undefined, removeImage: false }));
    } catch {
      setImageError(t("eventForm.imageReadError"));
    }
  };

  const handleCalibrateVenueCoordinates = async () => {
    const query = [values.venueName, values.city].filter(Boolean).join(" ").trim();
    if (!query || isCalibratingVenue) return;
    setIsCalibratingVenue(true);
    setCalibrationNote("");
    try {
      const response = await fetch(`/api/search-venues?q=${encodeURIComponent(query)}`);
      if (!response.ok) throw new Error("Calibration request failed");
      const data = (await response.json()) as {
        results?: Array<{
          name?: string;
          city?: string;
          latitude?: number;
          longitude?: number;
        }>;
      };
      const best = data.results?.[0];
      if (!best || typeof best.latitude !== "number" || typeof best.longitude !== "number") {
        setCalibrationNote("未在 Google Maps 找到该场馆坐标");
        return;
      }
      setIsDirty(true);
      setValues((current) => ({
        ...current,
        latitude: best.latitude,
        longitude: best.longitude,
        city: best.city || current.city,
        isCustomVenue: true,
      }));
      setCalibrationNote(`已校准：${best.name || values.venueName} (${best.latitude.toFixed(4)}, ${best.longitude.toFixed(4)})`);
    } catch {
      setCalibrationNote("校准失败，请稍后重试");
    } finally {
      setIsCalibratingVenue(false);
    }
  };

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    saveCurrentDraft();
    setIsDirty(false);
    isDirtyRef.current = false;
    void onSave({
      ...values,
      title: values.title.trim(),
      artist: values.artist.trim(),
      doorsOpenTime: values.doorsOpenTime?.trim() ?? "",
      startTime: values.startTime.trim(),
      ticketType: values.ticketType.trim(),
      notes: values.notes.trim(),
      seat: {
        gate: values.seat.gate?.trim() ?? "",
        level: values.seat.level?.trim() ?? "",
        block: values.seat.block?.trim() ?? "",
        row: values.seat.row?.trim() ?? "",
        number: values.seat.number?.trim() ?? "",
        sectionId: values.seat.sectionId,
        sectionLabel: values.seat.sectionLabel,
        x: values.seat.x,
        y: values.seat.y,
      },
    });
  };

  return (
    <section className="form-panel" aria-labelledby="event-form-title">
      <div className="section-heading">
        <div>
          <span className="eyebrow">{editingEvent ? t("eventForm.editing") : t("eventForm.newRecord")}</span>
          <h2 id="event-form-title">{editingEvent ? t("eventForm.edit") : t("eventForm.add")}</h2>
        </div>
        <button className="ghost-button" type="button" onClick={handleCancelEditing}>
          <X size={16} aria-hidden="true" />
          {editingEvent ? t("eventForm.cancelEditing") : t("common.cancel", { defaultValue: "关闭" })}
        </button>
      </div>

      {hasAutoRestoredDraft ? (
        <section className="draft-banner" aria-label={t("draft.eventDraft")}>
          <strong>{draftStatus}</strong>
          <div>
            <button className="ghost-button" type="button" onClick={discardDraft}>
              {t("draft.discard")}
            </button>
          </div>
        </section>
      ) : draftStatus ? (
        <p className="draft-status">{draftStatus}</p>
      ) : null}

      <form className="event-form" onSubmit={handleSubmit}>
        <label>
          {t("eventForm.title")}
          <input
            ref={titleRef}
            required
            value={values.title}
            onChange={(event) => updateValue("title", event.target.value)}
            placeholder={t("eventForm.titlePlaceholder")}
          />
        </label>

        <label>
          {t("eventForm.artist")}
          <input
            required
            value={values.artist}
            onChange={(event) => updateValue("artist", event.target.value)}
            placeholder={t("eventForm.artistPlaceholder")}
          />
        </label>

        <label>
          {t("eventForm.date")}
          <input
            required
            type="date"
            value={values.date}
            onChange={(event) => updateValue("date", event.target.value)}
          />
        </label>

        {eventPreset?.candidateDates && eventPreset.candidateDates.length > 1 ? (
          <div className="candidate-dates-strip event-form__wide">
            <span className="candidate-dates-strip__label">
              检测到 {eventPreset.candidateDates.length} 天公演日，点击切换：
            </span>
            <div className="candidate-dates-strip__chips">
              {eventPreset.candidateDates.map((d) => (
                <button
                  key={d}
                  type="button"
                  className={`candidate-date-chip tabular-nums ${values.date === d ? "is-active" : ""}`}
                  onClick={() => updateValue("date", d)}
                >
                  {d}
                </button>
              ))}
            </div>
          </div>
        ) : null}

        <label>
          {t("eventForm.doorsOpenTime")}
          <input
            type="time"
            value={values.doorsOpenTime ?? ""}
            onChange={(event) => updateValue("doorsOpenTime", event.target.value)}
          />
        </label>

        <label>
          {t("eventForm.startTime")}
          <input
            type="time"
            value={values.startTime}
            onChange={(event) => updateValue("startTime", event.target.value)}
          />
        </label>

        <VenueCombobox
          customVenues={customVenues}
          events={events}
          label={t("eventForm.venue")}
          value={values}
          venues={venues}
          onCreateCustomVenue={onCreateCustomVenue}
          onChange={updateVenue}
        />

        <label>
          {t("eventForm.ticketType")}
          <input
            value={values.ticketType}
            onChange={(event) => updateValue("ticketType", event.target.value)}
            placeholder={t("eventForm.ticketTypePlaceholder")}
          />
        </label>

        <div className="venue-readout">
          <span>{t("eventForm.venueDetails")}</span>
          <strong>
            {selectedVenue
              ? `${selectedVenue.city}, ${selectedVenue.prefecture ?? selectedVenue.country} · ${
                  selectedVenue.category ? t(`venues.categories.${selectedVenue.category}`) : t("venues.categories.other")
                }`
              : values.venueName
                ? `${values.city || "Unknown"}, ${values.country || "Japan"} / ${t("venueSearch.customVenue")}`
                : t("eventForm.selectVenue")}
          </strong>
          {values.venueName ? (
            <div style={{ display: "flex", alignItems: "center", gap: "8px", flexWrap: "wrap", marginTop: "6px" }}>
              <button
                className="ghost-button"
                type="button"
                disabled={isCalibratingVenue}
                onClick={() => void handleCalibrateVenueCoordinates()}
              >
                {isCalibratingVenue ? "校准中..." : "📍 Google 校准坐标"}
              </button>
              {typeof values.latitude === "number" && typeof values.longitude === "number" ? (
                <small style={{ opacity: 0.75 }}>
                  {values.latitude.toFixed(4)}, {values.longitude.toFixed(4)}
                </small>
              ) : null}
              {calibrationNote ? <small style={{ color: "var(--accent, #c84b31)" }}>{calibrationNote}</small> : null}
            </div>
          ) : null}
        </div>

        <fieldset className="seat-fieldset">
          <legend>{t("eventForm.seatInfo")}</legend>
          <label>
            {t("eventForm.gate")}
            <input value={values.seat.gate} onChange={(event) => updateSeat("gate", event.target.value)} />
          </label>
          <label>
            {t("eventForm.level")}
            <input value={values.seat.level} onChange={(event) => updateSeat("level", event.target.value)} />
          </label>
          <label>
            {t("eventForm.block")}
            <input value={values.seat.block} onChange={(event) => updateSeat("block", event.target.value)} />
          </label>
          <label>
            {t("eventForm.row")}
            <input value={values.seat.row} onChange={(event) => updateSeat("row", event.target.value)} />
          </label>
          <label>
            {t("eventForm.seatNumber")}
            <input value={values.seat.number} onChange={(event) => updateSeat("number", event.target.value)} />
          </label>
        </fieldset>

        <div className="image-upload">
          <label>
            {t("eventForm.image")}
            <input accept="image/*" type="file" onChange={handleImageChange} />
          </label>
          {imageError ? <p className="form-error">{imageError}</p> : null}
          {values.imageUrl ? (
            <div className="image-preview-row">
              <img src={values.imageUrl} alt={t("eventForm.imagePreviewAlt")} />
              <button
                className="ghost-button"
                type="button"
                onClick={() => {
                  setIsDirty(true);
                  setValues((current) => ({
                    ...current,
                    imageUrl: "",
                    imagePath: undefined,
                    imageFile: undefined,
                    removeImage: true,
                  }));
                }}
              >
                <X size={16} aria-hidden="true" />
                {t("eventForm.removeImage")}
              </button>
            </div>
          ) : null}
        </div>

        <label className="event-form__wide">
          {t("eventForm.notes")}
          <textarea
            rows={5}
            value={values.notes}
            onChange={(event) => updateValue("notes", event.target.value)}
            placeholder={t("eventForm.notesPlaceholder")}
          />
        </label>

        <button className="primary-button event-form__submit" type="submit" disabled={isSaving}>
          <Save size={18} aria-hidden="true" />
          {isSaving ? t("common.saving") : editingEvent ? t("eventForm.update") : t("eventForm.save")}
        </button>
      </form>
    </section>
  );
}
