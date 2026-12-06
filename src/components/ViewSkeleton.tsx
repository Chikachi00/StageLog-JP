interface ViewSkeletonProps {
  variant?: "cards" | "panel" | "map" | "form";
  label?: string;
}

export function ViewSkeleton({ variant = "cards", label = "Loading..." }: ViewSkeletonProps) {
  if (variant === "map") {
    return (
      <section className="skeleton-section" role="status" aria-busy="true" aria-label={label}>
        <div className="skeleton-bar skeleton-bar--title" />
        <div className="skeleton-block skeleton-block--map" />
      </section>
    );
  }

  if (variant === "form" || variant === "panel") {
    return (
      <section className="skeleton-section" role="status" aria-busy="true" aria-label={label}>
        <div className="skeleton-bar skeleton-bar--title" />
        <div className="skeleton-panel">
          <div className="skeleton-bar skeleton-bar--wide" />
          <div className="skeleton-bar skeleton-bar--medium" />
          <div className="skeleton-bar skeleton-bar--wide" />
          <div className="skeleton-bar skeleton-bar--short" />
        </div>
      </section>
    );
  }

  return (
    <section className="skeleton-grid" role="status" aria-busy="true" aria-label={label}>
      {Array.from({ length: 6 }).map((_, index) => (
        <article className="skeleton-card" key={index} aria-hidden="true">
          <div className="skeleton-card__meta">
            <div className="skeleton-bar skeleton-bar--pill" />
            <div className="skeleton-bar skeleton-bar--short" />
          </div>
          <div className="skeleton-bar skeleton-bar--title" />
          <div className="skeleton-bar skeleton-bar--medium" />
          <div className="skeleton-card__details">
            <div className="skeleton-bar skeleton-bar--wide" />
            <div className="skeleton-bar skeleton-bar--wide" />
          </div>
        </article>
      ))}
    </section>
  );
}
