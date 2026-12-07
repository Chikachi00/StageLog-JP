import { Camera, Pencil, Save, Trash2, UserRound } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import type { ChangeEvent, FormEvent } from "react";
import { useTranslation } from "react-i18next";
import { useAuth } from "../context/AuthContext";
import { useUserSettings } from "../context/UserSettingsContext";

function cropImageToSquareDataUrl(file: File, size = 256): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onerror = () => reject(new Error("无法读取图片文件"));
    reader.onload = () => {
      const img = new Image();
      img.onerror = () => reject(new Error("图片格式不支持"));
      img.onload = () => {
        const canvas = document.createElement("canvas");
        canvas.width = size;
        canvas.height = size;
        const ctx = canvas.getContext("2d");
        if (!ctx) {
          reject(new Error("Canvas 不可用"));
          return;
        }
        const minSide = Math.min(img.width, img.height);
        const sx = (img.width - minSide) / 2;
        const sy = (img.height - minSide) / 2;
        ctx.drawImage(img, sx, sy, minSide, minSide, 0, 0, size, size);
        resolve(canvas.toDataURL("image/jpeg", 0.85));
      };
      img.src = String(reader.result);
    };
    reader.readAsDataURL(file);
  });
}

export function ProfilePanel() {
  const { t } = useTranslation();
  const { user } = useAuth();
  const { avatarUrl, bio, profile, profileError, profileLoading, saveProfile, updateAvatar, updateBio } =
    useUserSettings();
  const [displayName, setDisplayName] = useState("");
  const [bioDraft, setBioDraft] = useState("");
  const [username, setUsername] = useState("");
  const [homeRegion, setHomeRegion] = useState("");
  const [message, setMessage] = useState("");
  const [saving, setSaving] = useState(false);
  const [isEditingFields, setIsEditingFields] = useState(false);
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    setDisplayName(profile?.displayName ?? "");
    setUsername(profile?.username ?? "");
    setHomeRegion(profile?.homeRegion ?? "");
  }, [profile]);

  useEffect(() => {
    setBioDraft(bio);
  }, [bio]);

  const handleAvatarFileChange = async (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) return;

    setMessage("");
    setSaving(true);
    try {
      const dataUrl = await cropImageToSquareDataUrl(file, 256);
      await updateAvatar(dataUrl);
      setMessage(user ? "头像已更新并同步云端" : "头像已更新（本地保存）");
    } catch (error) {
      setMessage(error instanceof Error ? error.message : "头像更新失败，请重试");
    } finally {
      setSaving(false);
    }
  };

  const handleRemoveAvatar = async () => {
    setMessage("");
    setSaving(true);
    try {
      await updateAvatar("");
      setMessage("已恢复默认头像");
    } catch (error) {
      setMessage(error instanceof Error ? error.message : "移除头像失败");
    } finally {
      setSaving(false);
    }
  };

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setMessage("");
    setSaving(true);

    try {
      await saveProfile({
        displayName: displayName.trim() || undefined,
        username: username.trim() || undefined,
        homeRegion: homeRegion.trim() || undefined,
      });
      await updateBio(bioDraft);
      setMessage(t("profile.saved"));
      setIsEditingFields(false);
    } catch (error) {
      setMessage(error instanceof Error ? error.message : t("profile.saveFailed"));
    } finally {
      setSaving(false);
    }
  };

  const initialLetter = (displayName || profile?.displayName || user?.email || "S").slice(0, 1).toUpperCase();

  return (
    <section className="profile-panel">
      <div className="profile-panel__header profile-panel__header--avatar">
        <button
          className="profile-avatar-picker"
          type="button"
          disabled={saving}
          onClick={() => fileInputRef.current?.click()}
          title="点击更换头像"
        >
          {avatarUrl ? (
            <img src={avatarUrl} alt="User avatar" className="profile-avatar-picker__img" />
          ) : (
            <span className="profile-avatar-picker__fallback">{initialLetter}</span>
          )}
          <span className="profile-avatar-picker__badge" aria-hidden="true">
            <Camera size={12} />
          </span>
        </button>
        <input
          ref={fileInputRef}
          type="file"
          accept="image/*"
          className="sr-only"
          onChange={(event) => void handleAvatarFileChange(event)}
        />
        <div className="profile-panel__identity">
          <div style={{ display: "flex", alignItems: "center", gap: "6px" }}>
            <strong>{displayName || profile?.displayName || t("profile.title")}</strong>
            {user ? (
              <button
                className="profile-avatar-remove"
                style={{ marginTop: 0 }}
                type="button"
                onClick={() => setIsEditingFields((prev) => !prev)}
                title="编辑资料"
              >
                <Pencil size={12} aria-hidden="true" />
              </button>
            ) : null}
          </div>
          <span>{user?.email || t("profile.signInHint")}</span>
          {bio ? <span style={{ fontSize: "0.78rem", opacity: 0.85 }}>{bio}</span> : null}
          {avatarUrl ? (
            <button
              className="profile-avatar-remove"
              type="button"
              disabled={saving}
              onClick={() => void handleRemoveAvatar()}
            >
              <Trash2 size={12} aria-hidden="true" />
              移除头像
            </button>
          ) : null}
        </div>
      </div>

      {user && isEditingFields ? (
        <form onSubmit={handleSubmit}>
          <label>
            {t("profile.displayName")}
            <input
              value={displayName}
              onChange={(event) => setDisplayName(event.target.value)}
              disabled={profileLoading || saving}
            />
          </label>
          <label>
            个人简介
            <input
              value={bioDraft}
              onChange={(event) => setBioDraft(event.target.value)}
              placeholder="这位旅人选择保持神秘"
              disabled={profileLoading || saving}
            />
          </label>
          <label>
            {t("profile.username")}
            <input
              value={username}
              onChange={(event) => setUsername(event.target.value)}
              disabled={profileLoading || saving}
            />
          </label>
          <label>
            {t("profile.homeRegion")}
            <input
              value={homeRegion}
              onChange={(event) => setHomeRegion(event.target.value)}
              disabled={profileLoading || saving}
            />
          </label>
          <button className="ghost-button" type="submit" disabled={profileLoading || saving}>
            <Save size={15} aria-hidden="true" />
            {t("profile.save")}
          </button>
        </form>
      ) : !user ? (
        <div className="profile-panel__offline-hint">
          <UserRound size={15} aria-hidden="true" />
          <span>{t("profile.signInHint")}</span>
        </div>
      ) : null}

      {profileError ? <p className="auth-panel__error">{profileError}</p> : null}
      {message ? <p className="auth-panel__message">{message}</p> : null}
    </section>
  );
}
