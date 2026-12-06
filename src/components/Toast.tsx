import { CheckCircle2, AlertCircle, X } from "lucide-react";
import { useEffect } from "react";
import { useTranslation } from "react-i18next";

interface ToastProps {
  message: string;
  tone?: "info" | "error";
  onDismiss: () => void;
}

export function Toast({ message, tone = "info", onDismiss }: ToastProps) {
  const { t } = useTranslation();

  useEffect(() => {
    if (!message) {
      return undefined;
    }

    const timer = window.setTimeout(() => {
      onDismiss();
    }, tone === "error" ? 6500 : 4200);

    return () => window.clearTimeout(timer);
  }, [message, onDismiss, tone]);

  if (!message) {
    return null;
  }

  return (
    <div
      className={`toast-banner toast-banner--${tone}`}
      role={tone === "error" ? "alert" : "status"}
      aria-live={tone === "error" ? "assertive" : "polite"}
    >
      <span className="toast-banner__icon" aria-hidden="true">
        {tone === "error" ? <AlertCircle size={18} /> : <CheckCircle2 size={18} />}
      </span>
      <p className="toast-banner__text">{message}</p>
      <button
        className="toast-banner__close"
        type="button"
        aria-label={t("common.close")}
        onClick={onDismiss}
      >
        <X size={15} aria-hidden="true" />
      </button>
    </div>
  );
}
