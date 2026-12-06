import type { LucideIcon } from "lucide-react";
import { useEffect, useLayoutEffect, useRef, useState } from "react";

export interface SubTabItem<T extends string> {
  id: T;
  label: string;
  icon?: LucideIcon;
}

interface SubViewTabsProps<T extends string> {
  items: Array<SubTabItem<T>>;
  activeId: T;
  ariaLabel: string;
  onChange: (id: T) => void;
}

export function SubViewTabs<T extends string>({
  items,
  activeId,
  ariaLabel,
  onChange,
}: SubViewTabsProps<T>) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const buttonRefs = useRef<Record<string, HTMLButtonElement | null>>({});
  const [indicator, setIndicator] = useState<{ left: number; width: number; ready: boolean }>({
    left: 0,
    width: 0,
    ready: false,
  });

  const measure = () => {
    const container = containerRef.current;
    const activeButton = buttonRefs.current[activeId];
    if (!container || !activeButton) {
      return;
    }

    const containerRect = container.getBoundingClientRect();
    const buttonRect = activeButton.getBoundingClientRect();
    setIndicator({
      left: buttonRect.left - containerRect.left,
      width: buttonRect.width,
      ready: true,
    });
  };

  useLayoutEffect(() => {
    measure();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [activeId, items.length]);

  useEffect(() => {
    const handleResize = () => measure();
    window.addEventListener("resize", handleResize);
    return () => window.removeEventListener("resize", handleResize);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [activeId]);

  return (
    <div className="subview-tabs" ref={containerRef} role="tablist" aria-label={ariaLabel}>
      {indicator.ready ? (
        <span
          className="subview-tabs__indicator"
          aria-hidden="true"
          style={{
            transform: `translate3d(${indicator.left}px, 0, 0)`,
            width: `${indicator.width}px`,
          }}
        />
      ) : null}
      {items.map((item) => {
        const Icon = item.icon;
        const isActive = item.id === activeId;
        return (
          <button
            key={item.id}
            ref={(el) => {
              buttonRefs.current[item.id] = el;
            }}
            type="button"
            role="tab"
            aria-selected={isActive}
            className={`subview-tabs__button ${isActive ? "is-active" : ""}`}
            onClick={() => onChange(item.id)}
          >
            {Icon ? <Icon size={15} aria-hidden="true" /> : null}
            <span>{item.label}</span>
          </button>
        );
      })}
    </div>
  );
}
