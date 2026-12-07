import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import type { ReactNode } from "react";
import { useTranslation } from "react-i18next";
import { LANGUAGE_STORAGE_KEY } from "../i18n";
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
  updateThemeSetting: (theme: AppTheme) => Promise<void>;
  updateLanguageSetting: (language: AppLanguage) => Promise<void>;
  updateAvatar: (dataUrl: string) => Promise<void>;
  saveProfile: (updates: Pick<UserProfile, "displayName" | "username" | "homeRegion" | "avatarUrl">) => Promise<void>;
  reloadProfile: () => Promise<void>;
}

const LOCAL_AVATAR_STORAGE_KEY = "stagelog_local_avatar_v1";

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
  const avatarUrl = profile?.avatarUrl || localAvatar;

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
      updateThemeSetting,
      updateLanguageSetting,
      updateAvatar,
      saveProfile,
      reloadProfile,
    }),
    [
      avatarUrl,
      language,
      profile,
      profileError,
      profileLoading,
      reloadProfile,
      saveProfile,
      theme,
      updateAvatar,
      updateLanguageSetting,
      updateThemeSetting,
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
