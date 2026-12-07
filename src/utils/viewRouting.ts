import type { AppView } from "../components/Header";

const VALID_VIEWS = new Set<AppView>([
  "events",
  "calendar",
  "timeline",
  "footprint",
  "venues",
  "statistics",
  "analytics",
  "tickets",
  "add",
]);

export const isAppView = (value: string | null): value is AppView =>
  Boolean(value && VALID_VIEWS.has(value as AppView));

export const getViewFromUrl = (): AppView | null => {
  if (typeof window === "undefined") {
    return null;
  }

  const params = new URLSearchParams(window.location.search);
  const raw = params.get("view");
  return isAppView(raw) ? raw : null;
};

export const syncViewToUrl = (view: AppView, replace = false) => {
  if (typeof window === "undefined") {
    return;
  }

  const url = new URL(window.location.href);
  if (view === "events") {
    url.searchParams.delete("view");
  } else {
    url.searchParams.set("view", view);
  }

  const nextUrl = `${url.pathname}${url.search}${url.hash}`;
  const currentUrl = `${window.location.pathname}${window.location.search}${window.location.hash}`;
  if (nextUrl === currentUrl) {
    return;
  }

  if (replace) {
    window.history.replaceState({ view }, "", nextUrl);
  } else {
    window.history.pushState({ view }, "", nextUrl);
  }
};
