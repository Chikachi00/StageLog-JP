import { Pencil, PlusCircle, Search, TicketCheck, Trash2 } from "lucide-react";
import { useCallback, useLayoutEffect, useMemo, useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import type { CustomVenueInput } from "../services/customVenueService";
import type { EventRecord, Venue } from "../types/event";
import type {
  TicketApplication,
  TicketApplicationFilters,
  TicketApplicationFormValues,
  TicketRoundPreset,
} from "../types/ticket";
import type { CustomVenue } from "../types/venue";
import { formatDate } from "../utils/dateUtils";
import {
  canCreateEventRecord,
  formatCurrencyAmount,
  formatTicketPrice,
  getAppliedQuantity,
  getTicketDisplayCurrency,
  getWonQuantity,
  groupTicketApplications,
  platformOptions,
  statusOptions,
  type TicketGroupSummary,
} from "../utils/ticketUtils";
import { TicketApplicationForm } from "./TicketApplicationForm";

interface TicketManagerProps {
  applications: TicketApplication[];
  events: EventRecord[];
  customVenues?: CustomVenue[];
  venues: Venue[];
  editingApplication: TicketApplication | null;
  isEditingApplicationLoading?: boolean;
  isEditingApplicationMissing?: boolean;
  roundPreset?: TicketRoundPreset | null;
  onSave: (
    values: TicketApplicationFormValues,
    editingApplication?: TicketApplication | null,
    options?: { addAnother?: boolean },
  ) => void | Promise<void>;
  onStartNewTicket: () => void;
  onAddRoundToGroup: (preset: TicketRoundPreset) => void;
  onEdit: (application: TicketApplication) => void;
  onCancelEditing: () => void;
  onDelete: (id: string) => void | Promise<void>;
  onCreateEventRecord: (application: TicketApplication) => void | Promise<void>;
  onCreateCustomVenue?: (input: CustomVenueInput) => Promise<CustomVenue> | CustomVenue;
}

const defaultFilters: TicketApplicationFilters = {
  status: "all",
  platform: "all",
  search: "",
};

const formatRate = (rate: number | null) => (rate === null ? "N/A" : `${rate}%`);

type TicketFormFocusTarget = "eventTitle" | "roundName";

const createPresetFromGroup = (group: TicketGroupSummary): TicketRoundPreset => {
  const firstApplication = group.applications[0];

  return {
    ticketGroupKey: group.key,
    eventTitle: group.eventTitle,
    artist: group.artist,
    eventDate: group.eventDate,
    venueId: group.venueId,
    venueName: group.venueName,
    city: firstApplication?.city,
    country: firstApplication?.country,
    prefecture: firstApplication?.prefecture,
    region: firstApplication?.region,
    latitude: firstApplication?.latitude,
    longitude: firstApplication?.longitude,
    isCustomVenue: firstApplication?.isCustomVenue,
    displayCurrency: group.displayCurrency,
  };
};

export function TicketManager({
  applications,
  events,
  customVenues = [],
  venues,
  editingApplication,
  isEditingApplicationLoading = false,
  isEditingApplicationMissing = false,
  roundPreset = null,
  onSave,
  onStartNewTicket,
  onAddRoundToGroup,
  onEdit,
  onCancelEditing,
  onDelete,
  onCreateEventRecord,
  onCreateCustomVenue,
}: TicketManagerProps) {
  const { t } = useTranslation();
  const [filters, setFilters] = useState<TicketApplicationFilters>(defaultFilters);
  const [selectedGroupKey, setSelectedGroupKey] = useState("");
  const [initialFocus, setInitialFocus] = useState<TicketFormFocusTarget | null>(null);
  const [focusRequestId, setFocusRequestId] = useState(0);
  const [isDrawerOpenManual, setIsDrawerOpenManual] = useState(false);
  const ticketDrawerRef = useRef<HTMLDialogElement | null>(null);
  const isTicketDrawerOpen =
    isDrawerOpenManual ||
    Boolean(editingApplication) ||
    Boolean(roundPreset) ||
    isEditingApplicationLoading ||
    isEditingApplicationMissing;

  const closeTicketDrawer = useCallback(() => {
    setIsDrawerOpenManual(false);
    onCancelEditing();
  }, [onCancelEditing]);

  useLayoutEffect(() => {
    const drawer = ticketDrawerRef.current;
    if (!isTicketDrawerOpen || !drawer) return;

    const page = document.documentElement;
    const previousOverflow = page.style.overflow;
    page.style.overflow = "hidden";
    if (!drawer.open) {
      drawer.showModal();
    }

    return () => {
      page.style.overflow = previousOverflow;
      if (drawer.open) {
        drawer.close();
      }
    };
  }, [isTicketDrawerOpen]);
  const filteredApplications = useMemo(() => {
    const search = filters.search.trim().toLowerCase();

    return applications.filter((application) => {
      const matchesStatus = filters.status === "all" || application.status === filters.status;
      const matchesPlatform = filters.platform === "all" || application.platform === filters.platform;
      const matchesSearch =
        !search ||
        [
          application.eventTitle,
          application.artist,
          application.companionName ?? "",
          application.venueName ?? "",
        ].some((value) => value.toLowerCase().includes(search));

      return matchesStatus && matchesPlatform && matchesSearch;
    });
  }, [applications, filters]);
  const allGroups = useMemo(() => groupTicketApplications(applications), [applications]);
  const groupedApplications = useMemo(() => groupTicketApplications(filteredApplications), [filteredApplications]);
  const selectedGroup = useMemo(
    () => allGroups.find((group) => group.key === selectedGroupKey) ?? null,
    [allGroups, selectedGroupKey],
  );
  const openTicketDrawer = useCallback((focusTarget: TicketFormFocusTarget) => {
    setInitialFocus(focusTarget);
    setFocusRequestId((current) => current + 1);
    setIsDrawerOpenManual(true);
  }, []);
  const handleStartNewTicket = () => {
    onStartNewTicket();
    openTicketDrawer("eventTitle");
  };
  const handleAddRound = (preset: TicketRoundPreset) => {
    onAddRoundToGroup(preset);
    openTicketDrawer("roundName");
  };
  const handleEditRound = (application: TicketApplication) => {
    onEdit(application);
    openTicketDrawer("roundName");
  };

  return (
    <section className="ticket-manager">
      <section className="ticket-creation-panel" aria-label={t("tickets.addApplication")}>
        <div>
          <span className="eyebrow">{t("tickets.addApplication")}</span>
          <h3>{t("tickets.newPerformanceTicket")}</h3>
          <p>
            {t("tickets.ticketRecordHint")} {t("tickets.ticketRecordGroupingHint")}
          </p>
        </div>
        <div className="ticket-creation-panel__actions">
          <button className="primary-button" type="button" onClick={handleStartNewTicket}>
            <PlusCircle size={17} aria-hidden="true" />
            {t("tickets.newPerformanceTicket")}
          </button>
          <label>
            {t("tickets.addRoundToExistingPerformance")}
            <select
              value={selectedGroupKey}
              onChange={(event) => setSelectedGroupKey(event.target.value)}
            >
              <option value="">{t("tickets.selectPerformance")}</option>
              {allGroups.map((group) => (
                <option key={group.key} value={group.key}>
                  {group.eventTitle} / {group.artist}
                  {group.eventDate ? ` / ${formatDate(group.eventDate)}` : ""}
                  {group.venueName ? ` / ${group.venueName}` : ""}
                </option>
              ))}
            </select>
          </label>
          <button
            className="ghost-button"
            type="button"
            disabled={!selectedGroup}
            onClick={() => {
              if (selectedGroup) {
                handleAddRound(createPresetFromGroup(selectedGroup));
              }
            }}
          >
            <PlusCircle size={17} aria-hidden="true" />
            {t("tickets.addAnotherRound")}
          </button>
        </div>
      </section>

      <dialog
        ref={ticketDrawerRef}
        className="slide-over-backdrop"
        aria-label={t(editingApplication ? "tickets.editApplication" : "tickets.addApplication")}
        onCancel={(event) => {
          event.preventDefault();
          closeTicketDrawer();
        }}
        onMouseDown={(event) => {
          if (event.target === event.currentTarget) closeTicketDrawer();
        }}
      >
        {isTicketDrawerOpen ? (
          <div className="slide-over-panel">
            {isEditingApplicationLoading ? (
              <section className="empty-state">
                <h2>{t("tickets.loadingCloudTickets")}</h2>
              </section>
            ) : isEditingApplicationMissing ? (
              <section className="empty-state">
                <h2>{t("tickets.notFound")}</h2>
                <button className="ghost-button" type="button" onClick={closeTicketDrawer}>
                  {t("common.cancel")}
                </button>
              </section>
            ) : (
              <TicketApplicationForm
                customVenues={customVenues}
                editingApplication={editingApplication}
                focusRequestId={focusRequestId}
                initialFocus={initialFocus}
                roundPreset={roundPreset}
                events={events}
                ticketApplications={applications}
                venues={venues}
                onCreateCustomVenue={onCreateCustomVenue}
                onCancel={closeTicketDrawer}
                onSave={async (values, options) => {
                  await onSave(values, editingApplication, options);

                  if (options?.addAnother) {
                    openTicketDrawer("roundName");
                  } else {
                    setIsDrawerOpenManual(false);
                  }
                }}
              />
            )}
          </div>
        ) : null}
      </dialog>

      <div className="section-heading">
        <div>
          <span className="eyebrow">{t("tickets.boardEyebrow")}</span>
          <h2>{t("tickets.manager")}</h2>
        </div>
      </div>

      <div className="ticket-status-tabs">
        <button
          className={filters.status === "all" ? "is-active" : undefined}
          type="button"
          onClick={() => setFilters((current) => ({ ...current, status: "all" }))}
        >
          {t("common.all")}
        </button>
        {statusOptions.map((status) => (
          <button
            className={filters.status === status ? "is-active" : undefined}
            key={status}
            type="button"
            onClick={() => setFilters((current) => ({ ...current, status }))}
          >
            {t(`status.${status}`)}
          </button>
        ))}
      </div>

      <section className="filter-bar ticket-filter-bar" aria-label={t("tickets.manager")}>
        <label className="search-field">
          <Search size={17} aria-hidden="true" />
          <input
            value={filters.search}
            onChange={(event) => setFilters((current) => ({ ...current, search: event.target.value }))}
            placeholder={t("tickets.searchPlaceholder")}
          />
        </label>
        <label>
          {t("tickets.platform")}
          <select
            value={filters.platform}
            onChange={(event) => setFilters((current) => ({ ...current, platform: event.target.value as TicketApplicationFilters["platform"] }))}
          >
            <option value="all">{t("tickets.allPlatforms")}</option>
            {platformOptions.map((platform) => (
              <option key={platform} value={platform}>
                {t(`platform.${platform}`)}
              </option>
            ))}
          </select>
        </label>
      </section>

      {groupedApplications.length > 0 ? (
        <section className="ticket-group-grid" aria-label={t("tickets.manager")}>
          {groupedApplications.map((group) => (
            <article className="ticket-group-card" key={group.key}>
              <div className="ticket-group-card__header">
                <div>
                  <span className="eyebrow">{t("tickets.ticketGroup")}</span>
                  <h3>{group.eventTitle || t("tickets.noApplications")}</h3>
                  <p>
                    {group.artist}
                    {group.eventDate ? ` / ${formatDate(group.eventDate)}` : ""}
                    {group.venueName ? ` / ${group.venueName}` : ""}
                    {group.applications[0]?.city ? ` / ${group.applications[0].city}` : ""}
                    {group.applications[0]?.country ? `, ${group.applications[0].country}` : ""}
                  </p>
                </div>
                {group.applications.length > 1 ? (
                  <span className="linked-event-badge">{t("tickets.multipleRounds")}</span>
                ) : null}
              </div>

              <div className="ticket-group-card__actions">
                <button
                  className="primary-button"
                  type="button"
                  onClick={() => handleAddRound(createPresetFromGroup(group))}
                >
                  <PlusCircle size={17} aria-hidden="true" />
                  {t("tickets.addRoundToPerformance")}
                </button>
              </div>

              <dl className="ticket-group-card__summary">
                <div>
                  <dt>{t("tickets.totalApplied")}</dt>
                  <dd>{group.totalAppliedQuantity}</dd>
                </div>
                <div>
                  <dt>{t("tickets.totalWon")}</dt>
                  <dd>{group.totalWonQuantity}</dd>
                </div>
                <div>
                  <dt>{t("tickets.resolvedRounds")}</dt>
                  <dd>
                    {group.wonRounds} / {group.resolvedRounds}
                  </dd>
                </div>
                <div>
                  <dt>{t("tickets.quantityWinRate")}</dt>
                  <dd>{formatRate(group.quantityWinRate)}</dd>
                </div>
                <div>
                  <dt>{t("tickets.roundWinRate")}</dt>
                  <dd>{formatRate(group.roundWinRate)}</dd>
                </div>
                <div>
                  <dt>{t("analytics.totalPaidAmount")}</dt>
                  <dd>{formatCurrencyAmount(group.totalPaidAmount, group.displayCurrency)}</dd>
                </div>
              </dl>

              <div className="ticket-round-list">
                {group.applications.map((application) => (
                  <article className="ticket-round-row" key={application.id}>
                    <div className="ticket-round-row__main">
                      <span className={`status-badge status-badge--${application.status}`}>
                        {t(`status.${application.status}`)}
                      </span>
                      <strong>
                        {application.roundName ||
                          (application.roundType ? t(`roundType.${application.roundType}`) : t("tickets.lotteryRound"))}
                      </strong>
                      <span>
                        {t(`platform.${application.platform}`)} / {t("tickets.appliedQuantity")}{" "}
                        {getAppliedQuantity(application)} / {t("tickets.wonQuantity")} {getWonQuantity(application)}
                      </span>
                      <span>
                        {formatTicketPrice(application)}
                        {getTicketDisplayCurrency(application) !== group.displayCurrency
                          ? ` (${getTicketDisplayCurrency(application)})`
                          : ""}
                      </span>
                    </div>
                    <div className="ticket-round-row__actions">
                      <button className="icon-button" type="button" onClick={() => handleEditRound(application)}>
                        <Pencil size={16} aria-hidden="true" />
                        {t("common.edit")}
                      </button>
                      <button className="icon-button" type="button" onClick={() => void onDelete(application.id)}>
                        <Trash2 size={16} aria-hidden="true" />
                        {t("common.delete")}
                      </button>
                      {application.linkedEventId ? (
                        <span className="linked-event-badge">{t("tickets.alreadyCreated")}</span>
                      ) : canCreateEventRecord(application) ? (
                        <button
                          className="icon-button icon-button--weather"
                          type="button"
                          onClick={() => void onCreateEventRecord(application)}
                        >
                          <PlusCircle size={16} aria-hidden="true" />
                          {t("tickets.createEventRecord")}
                        </button>
                      ) : null}
                    </div>
                  </article>
                ))}
              </div>
            </article>
          ))}
        </section>
      ) : (
        <section className="empty-state">
          <TicketCheck size={28} aria-hidden="true" />
          <h2>{t("tickets.noApplications")}</h2>
          <p>{t("tickets.noApplicationsDescription")}</p>
        </section>
      )}
    </section>
  );
}
