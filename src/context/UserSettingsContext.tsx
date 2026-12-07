import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import type { ReactNode } from "react";
import { useTranslation } from "react-i18next";
import { LANGUAGE_STORAGE_KEY } from "../i18n";
import { supabase } from "../lib/supabase";
import { getProfile, updateProfile, upsertProfile } from "../services/profileService";
import type { AppLanguage, UserProfile } from "../types/profile";
import type { AppTheme } from "../types/theme";
import { isAppTheme, THEME_STORAGE_KEY } from "../types/theme";
import { useAuth } from "./AuthContext";

interface UserSettingsContextValue {
  profile: UserProfile | null;
  profileLoading: boolean;
  profileError: string;
  theme: AppTheme;
  language: AppLanguage;
  avatarUrl: string;
  bio: string;
  venueIcons: Record<string, string>;
  updateThemeSetting: (theme: AppTheme) => Promise<void>;
  updateLanguageSetting: (language: AppLanguage) => Promise<void>;
  updateAvatar: (dataUrl: string) => Promise<void>;
  updateBio: (nextBio: string) => Promise<void>;
  updateVenueIcon: (venueKey: string, icon: string) => Promise<void>;
  saveProfile: (updates: Pick<UserProfile, "displayName" | "username" | "homeRegion" | "avatarUrl">) => Promise<void>;
  reloadProfile: () => Promise<void>;
}

const LOCAL_AVATAR_STORAGE_KEY = "stagelog_local_avatar_v1";
const LOCAL_BIO_STORAGE_KEY = "stagelog_local_bio_v1";
const LOCAL_VENUE_ICONS_STORAGE_KEY = "stagelog_venue_icons_v1";

const getLocalBio = (): string => {
  if (typeof window === "undefined") return "";
  try {
    return window.localStorage.getItem(LOCAL_BIO_STORAGE_KEY) || "";
  } catch {
    return "";
  }
};

const setLocalBio = (value: string) => {
  if (typeof window === "undefined") return;
  try {
    if (!value) window.localStorage.removeItem(LOCAL_BIO_STORAGE_KEY);
    else window.localStorage.setItem(LOCAL_BIO_STORAGE_KEY, value);
  } catch {
    // ignore
  }
};

const getLocalVenueIcons = (): Record<string, string> => {
  if (typeof window === "undefined") return {};
  try {
    const raw = window.localStorage.getItem(LOCAL_VENUE_ICONS_STORAGE_KEY);
    if (!raw) return {};
    const parsed = JSON.parse(raw);
    return parsed && typeof parsed === "object" ? (parsed as Record<string, string>) : {};
  } catch {
    return {};
  }
};

const setLocalVenueIcons = (icons: Record<string, string>) => {
  if (typeof window === "undefined") return;
  try {
    window.localStorage.setItem(LOCAL_VENUE_ICONS_STORAGE_KEY, JSON.stringify(icons));
  } catch {
    // ignore
  }
};

const getLocalAvatar = (): string => {
  if (typeof window === "undefined") return "";
  try {
    return window.localStorage.getItem(LOCAL_AVATAR_STORAGE_KEY) || "";
  } catch {
    return "";
  }
};

const setLocalAvatar = (value: string) => {
  if (typeof window === "undefined") return;
  try {
    if (!value) {
      window.localStorage.removeItem(LOCAL_AVATAR_STORAGE_KEY);
    } else {
      window.localStorage.setItem(LOCAL_AVATAR_STORAGE_KEY, value);
    }
  } catch {
    // ignore storage quota errors
  }
};

const UserSettingsContext = createContext<UserSettingsContextValue | undefined>(undefined);

const getLocalTheme = (): AppTheme => {
  if (typeof window === "undefined") {
    return "classic";
  }

  const savedTheme = window.localStorage.getItem(THEME_STORAGE_KEY);
  return isAppTheme(savedTheme) ? savedTheme : "classic";
};

const getLocalLanguage = (): AppLanguage => {
  if (typeof window === "undefined") {
    return "en";
  }

  const savedLanguage = window.localStorage.getItem(LANGUAGE_STORAGE_KEY);
  return savedLanguage === "zh" ? "zh" : "en";
};

const setLocalTheme = (theme: AppTheme) => {
  if (typeof window !== "undefined") {
    window.localStorage.setItem(THEME_STORAGE_KEY, theme);
  }
};

const setLocalLanguage = (language: AppLanguage) => {
  if (typeof window !== "undefined") {
    window.localStorage.setItem(LANGUAGE_STORAGE_KEY, language);
  }
};

const getErrorMessage = (error: unknown, fallback: string) => {
  if (error instanceof Error) {
    return error.message;
  }

  if (error && typeof error === "object" && "message" in error && typeof error.message === "string") {
    return error.message;
  }

  return fallback;
};

export function UserSettingsProvider({ children }: { children: ReactNode }) {
  const { i18n } = useTranslation();
  const { user, loading: authLoading, isSupabaseConfigured } = useAuth();
  const [profile, setProfile] = useState<UserProfile | null>(null);
  const [profileLoading, setProfileLoading] = useState(false);
  const [profileError, setProfileError] = useState("");
  const [theme, setTheme] = useState<AppTheme>(() => getLocalTheme());
  const [language, setLanguage] = useState<AppLanguage>(() => getLocalLanguage());
  const [localAvatar, setLocalAvatarState] = useState<string>(() => getLocalAvatar());
  const [bio, setBioState] = useState<string>(() => getLocalBio());
  const [venueIcons, setVenueIconsState] = useState<Record<string, string>>(() => getLocalVenueIcons());
  const avatarUrl = profile?.avatarUrl || localAvatar;

  // Hydrate bio & custom map pin icons from Supabase Auth user_metadata
  useEffect(() => {
    if (!user || !isSupabaseConfigured || !supabase) return;
    const meta = (user.user_metadata ?? {}) as Record<string, unknown>;
    const cloudBio = typeof meta.bio === "string" ? meta.bio.trim() : "";
    if (cloudBio) {
      setBioState(cloudBio);
      setLocalBio(cloudBio);
    }
    if (meta.venue_icons && typeof meta.venue_icons === "object" && !Array.isArray(meta.venue_icons)) {
      const cloudIcons: Record<string, string> = {};
      for (const [k, v] of Object.entries(meta.venue_icons as Record<string, unknown>)) {
        if (typeof v === "string" && v.trim()) {
          cloudIcons[k] = v.trim();
        }
      }
      setVenueIconsState((prev) => {
        const merged = { ...prev, ...cloudIcons };
        setLocalVenueIcons(merged);
        return merged;
      });
    }
  }, [isSupabaseConfigured, user]);

  const applyLanguage = useCallback(
    (nextLanguage: AppLanguage) => {
      setLanguage(nextLanguage);
      setLocalLanguage(nextLanguage);
      void i18n.changeLanguage(nextLanguage);
    },
    [i18n],
  );

  const applyTheme = useCallback((nextTheme: AppTheme) => {
    setTheme(nextTheme);
    setLocalTheme(nextTheme);
  }, []);

  const reloadProfile = useCallback(async () => {
    if (authLoading) {
      return;
    }

    if (!user || !isSupabaseConfigured) {
      setProfile(null);
      setProfileLoading(false);
      setProfileError("");
      applyTheme(getLocalTheme());
      applyLanguage(getLocalLanguage());
      return;
    }

    setProfileLoading(true);
    setProfileError("");

    try {
      const existingProfile = await getProfile(user.id);
      const nextProfile =
        existingProfile ??
        (await upsertProfile({
          id: user.id,
          email: user.email ?? undefined,
          language: getLocalLanguage(),
          theme: getLocalTheme(),
        }));

      setProfile(nextProfile);
      applyTheme(nextProfile.theme);
      applyLanguage(nextProfile.language);
    } catch (error) {
      setProfileError(getErrorMessage(error, "Failed to load profile."));
    } finally {
      setProfileLoading(false);
    }
  }, [applyLanguage, applyTheme, authLoading, isSupabaseConfigured, user]);

  useEffect(() => {
    void reloadProfile();
  }, [reloadProfile]);

  const updateThemeSetting = useCallback(
    async (nextTheme: AppTheme) => {
      applyTheme(nextTheme);

      if (user && isSupabaseConfigured) {
        try {
          const updatedProfile = await updateProfile(user.id, {
            email: user.email ?? profile?.email,
            language,
            theme: nextTheme,
          });
          setProfile(updatedProfile);
          setProfileError("");
        } catch (error) {
          setProfileError(getErrorMessage(error, "Failed to save profile."));
        }
      }
    },
    [applyTheme, isSupabaseConfigured, language, profile?.email, user],
  );

  const updateLanguageSetting = useCallback(
    async (nextLanguage: AppLanguage) => {
      applyLanguage(nextLanguage);

      if (user && isSupabaseConfigured) {
        try {
          const updatedProfile = await updateProfile(user.id, {
            email: user.email ?? profile?.email,
            language: nextLanguage,
            theme,
          });
          setProfile(updatedProfile);
          setProfileError("");
        } catch (error) {
          setProfileError(getErrorMessage(error, "Failed to save profile."));
        }
      }
    },
    [applyLanguage, isSupabaseConfigured, profile?.email, theme, user],
  );

  const updateAvatar = useCallback(
    async (dataUrl: string) => {
      setLocalAvatarState(dataUrl);
      setLocalAvatar(dataUrl);

      if (user && isSupabaseConfigured) {
        const updatedProfile = await updateProfile(user.id, {
          avatarUrl: dataUrl || undefined,
          email: user.email ?? profile?.email,
          language,
          theme,
        });
        setProfile(updatedProfile);
        setProfileError("");
      }
    },
    [isSupabaseConfigured, language, profile?.email, theme, user],
  );

  const updateBio = useCallback(
    async (nextBio: string) => {
      const clean = nextBio.trim();
      setBioState(clean);
      setLocalBio(clean);
      if (user && isSupabaseConfigured && supabase) {
        await supabase.auth.updateUser({ data: { bio: clean } });
      }
    },
    [isSupabaseConfigured, user],
  );

  const updateVenueIcon = useCallback(
    async (venueKey: string, icon: string) => {
      let nextIcons: Record<string, string> = {};
      setVenueIconsState((prev) => {
        nextIcons = { ...prev };
        if (!icon.trim()) {
          delete nextIcons[venueKey];
        } else {
          nextIcons[venueKey] = icon.trim();
        }
        setLocalVenueIcons(nextIcons);
        return nextIcons;
      });
      if (user && isSupabaseConfigured && supabase) {
        await supabase.auth.updateUser({ data: { venue_icons: nextIcons } });
      }
    },
    [isSupabaseConfigured, user],
  );

  const saveProfile = useCallback(
    async (updates: Pick<UserProfile, "displayName" | "username" | "homeRegion" | "avatarUrl">) => {
      if (!user || !isSupabaseConfigured) {
        return;
      }

      const updatedProfile = await updateProfile(user.id, {
        ...updates,
        email: user.email ?? profile?.email,
        language,
        theme,
      });
      setProfile(updatedProfile);
      setProfileError("");
    },
    [isSupabaseConfigured, language, profile?.email, theme, user],
  );

  const value = useMemo<UserSettingsContextValue>(
    () => ({
      profile,
      profileLoading,
      profileError,
      theme,
      language,
      avatarUrl,
      bio,
      venueIcons,
      updateThemeSetting,
      updateLanguageSetting,
      updateAvatar,
      updateBio,
      updateVenueIcon,
      saveProfile,
      reloadProfile,
    }),
    [
      avatarUrl,
      bio,
      language,
      profile,
      profileError,
      profileLoading,
      reloadProfile,
      saveProfile,
      theme,
      updateAvatar,
      updateBio,
      updateLanguageSetting,
      updateThemeSetting,
      updateVenueIcon,
      venueIcons,
    ],
  );

  return <UserSettingsContext.Provider value={value}>{children}</UserSettingsContext.Provider>;
}

export function useUserSettings() {
  const value = useContext(UserSettingsContext);

  if (!value) {
    throw new Error("useUserSettings must be used inside UserSettingsProvider.");
  }

  return value;
}
