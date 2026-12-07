import L from "leaflet";
import "leaflet/dist/leaflet.css";
import { useEffect, useMemo, useState } from "react";
import { MapContainer, Marker, Polyline, Popup, TileLayer, useMap } from "react-leaflet";
import { useTranslation } from "react-i18next";
import { useUserSettings } from "../context/UserSettingsContext";
import type { FootprintPoint } from "../utils/footprintMapUtils";
import { formatFootprintPopupTime } from "../utils/footprintMapUtils";
import { formatDate } from "../utils/dateUtils";
import { weatherCodeToKey } from "../utils/weatherUtils";

interface FootprintMapProps {
  points: FootprintPoint[];
}

interface JapanPrefTile {
  code: string;
  nameJa: string;
  nameZh: string;
  nameEn: string;
  col: number;
  row: number;
  lat: number;
  lon: number;
  keywords: string[];
}

const JAPAN_PREFECTURES: JapanPrefTile[] = [
  { code: "JP-01", nameJa: "北海道", nameZh: "北海道", nameEn: "Hokkaido", col: 11, row: 0, lat: 43.06, lon: 141.35, keywords: ["sapporo", "札幌", "真駒内"] },
  { code: "JP-02", nameJa: "青森", nameZh: "青森", nameEn: "Aomori", col: 12, row: 2, lat: 40.82, lon: 140.74, keywords: ["aomori"] },
  { code: "JP-05", nameJa: "秋田", nameZh: "秋田", nameEn: "Akita", col: 11, row: 3, lat: 39.72, lon: 140.10, keywords: ["akita"] },
  { code: "JP-03", nameJa: "岩手", nameZh: "岩手", nameEn: "Iwate", col: 12, row: 3, lat: 39.70, lon: 141.15, keywords: ["iwate", "morioka"] },
  { code: "JP-06", nameJa: "山形", nameZh: "山形", nameEn: "Yamagata", col: 11, row: 4, lat: 38.24, lon: 140.36, keywords: ["yamagata"] },
  { code: "JP-04", nameJa: "宮城", nameZh: "宫城", nameEn: "Miyagi", col: 12, row: 4, lat: 38.27, lon: 140.87, keywords: ["miyagi", "sendai", "仙台"] },
  { code: "JP-07", nameJa: "福島", nameZh: "福岛", nameEn: "Fukushima", col: 12, row: 5, lat: 37.75, lon: 140.47, keywords: ["fukushima"] },
  { code: "JP-10", nameJa: "群馬", nameZh: "群马", nameEn: "Gunma", col: 10, row: 6, lat: 36.39, lon: 139.06, keywords: ["gunma", "takasaki"] },
  { code: "JP-09", nameJa: "栃木", nameZh: "栃木", nameEn: "Tochigi", col: 11, row: 6, lat: 36.57, lon: 139.88, keywords: ["tochigi", "utsunomiya"] },
  { code: "JP-08", nameJa: "茨城", nameZh: "茨城", nameEn: "Ibaraki", col: 12, row: 6, lat: 36.34, lon: 140.45, keywords: ["ibaraki", "mito"] },
  { code: "JP-11", nameJa: "埼玉", nameZh: "埼玉", nameEn: "Saitama", col: 10, row: 7, lat: 35.86, lon: 139.65, keywords: ["saitama", "tokorozawa", "所沢", "所泽", "belluna", "さいたま"] },
  { code: "JP-13", nameJa: "東京", nameZh: "东京", nameEn: "Tokyo", col: 11, row: 7, lat: 35.68, lon: 139.76, keywords: ["tokyo", "shinjuku", "shibuya", "odaiba", "ariake", "新宿", "渋谷", "涩谷", "台场", "立川", "羽田"] },
  { code: "JP-12", nameJa: "千葉", nameZh: "千叶", nameEn: "Chiba", col: 12, row: 7, lat: 35.61, lon: 140.12, keywords: ["chiba", "makuhari", "幕張", "幕张", "舞浜"] },
  { code: "JP-14", nameJa: "神奈川", nameZh: "神奈川", nameEn: "Kanagawa", col: 11, row: 8, lat: 35.45, lon: 139.64, keywords: ["kanagawa", "yokohama", "kawasaki", "横浜", "横滨", "川崎"] },
  { code: "JP-15", nameJa: "新潟", nameZh: "新泻", nameEn: "Niigata", col: 10, row: 5, lat: 37.90, lon: 139.02, keywords: ["niigata"] },
  { code: "JP-16", nameJa: "富山", nameZh: "富山", nameEn: "Toyama", col: 9, row: 5, lat: 36.70, lon: 137.21, keywords: ["toyama"] },
  { code: "JP-17", nameJa: "石川", nameZh: "石川", nameEn: "Ishikawa", col: 8, row: 5, lat: 36.59, lon: 136.63, keywords: ["ishikawa", "kanazawa", "金沢"] },
  { code: "JP-18", nameJa: "福井", nameZh: "福井", nameEn: "Fukui", col: 8, row: 6, lat: 36.07, lon: 136.22, keywords: ["fukui"] },
  { code: "JP-20", nameJa: "長野", nameZh: "长野", nameEn: "Nagano", col: 9, row: 6, lat: 36.65, lon: 138.18, keywords: ["nagano", "matsumoto"] },
  { code: "JP-19", nameJa: "山梨", nameZh: "山梨", nameEn: "Yamanashi", col: 10, row: 8, lat: 35.66, lon: 138.57, keywords: ["yamanashi", "kofu", "富士急"] },
  { code: "JP-21", nameJa: "岐阜", nameZh: "岐阜", nameEn: "Gifu", col: 8, row: 7, lat: 35.39, lon: 136.72, keywords: ["gifu"] },
  { code: "JP-22", nameJa: "静岡", nameZh: "静冈", nameEn: "Shizuoka", col: 9, row: 8, lat: 34.98, lon: 138.38, keywords: ["shizuoka", "numazu", "hamamatsu", "沼津"] },
  { code: "JP-23", nameJa: "愛知", nameZh: "爱知", nameEn: "Aichi", col: 8, row: 8, lat: 35.18, lon: 136.91, keywords: ["aichi", "nagoya", "名古屋", "常滑"] },
  { code: "JP-25", nameJa: "滋賀", nameZh: "滋贺", nameEn: "Shiga", col: 7, row: 7, lat: 35.00, lon: 135.87, keywords: ["shiga"] },
  { code: "JP-26", nameJa: "京都", nameZh: "京都", nameEn: "Kyoto", col: 6, row: 7, lat: 35.01, lon: 135.77, keywords: ["kyoto", "京都"] },
  { code: "JP-28", nameJa: "兵庫", nameZh: "兵库", nameEn: "Hyogo", col: 5, row: 7, lat: 34.69, lon: 135.18, keywords: ["hyogo", "kobe", "神戸", "神户"] },
  { code: "JP-27", nameJa: "大阪", nameZh: "大阪", nameEn: "Osaka", col: 6, row: 8, lat: 34.69, lon: 135.50, keywords: ["osaka", "namba", "umeda", "難波", "梅田", "京セラ"] },
  { code: "JP-29", nameJa: "奈良", nameZh: "奈良", nameEn: "Nara", col: 7, row: 8, lat: 34.69, lon: 135.83, keywords: ["nara"] },
  { code: "JP-24", nameJa: "三重", nameZh: "三重", nameEn: "Mie", col: 8, row: 9, lat: 34.73, lon: 136.51, keywords: ["mie"] },
  { code: "JP-30", nameJa: "和歌山", nameZh: "和歌山", nameEn: "Wakayama", col: 6, row: 9, lat: 34.23, lon: 135.17, keywords: ["wakayama"] },
  { code: "JP-31", nameJa: "鳥取", nameZh: "鸟取", nameEn: "Tottori", col: 4, row: 7, lat: 35.50, lon: 134.24, keywords: ["tottori"] },
  { code: "JP-32", nameJa: "島根", nameZh: "岛根", nameEn: "Shimane", col: 3, row: 7, lat: 35.47, lon: 133.05, keywords: ["shimane"] },
  { code: "JP-33", nameJa: "岡山", nameZh: "冈山", nameEn: "Okayama", col: 4, row: 8, lat: 34.66, lon: 133.93, keywords: ["okayama"] },
  { code: "JP-34", nameJa: "広島", nameZh: "广岛", nameEn: "Hiroshima", col: 3, row: 8, lat: 34.40, lon: 132.46, keywords: ["hiroshima", "広島", "广岛"] },
  { code: "JP-35", nameJa: "山口", nameZh: "山口", nameEn: "Yamaguchi", col: 2, row: 8, lat: 34.19, lon: 131.47, keywords: ["yamaguchi"] },
  { code: "JP-37", nameJa: "香川", nameZh: "香川", nameEn: "Kagawa", col: 4, row: 9, lat: 34.34, lon: 134.04, keywords: ["kagawa", "takamatsu"] },
  { code: "JP-36", nameJa: "徳島", nameZh: "德岛", nameEn: "Tokushima", col: 5, row: 9, lat: 34.07, lon: 134.56, keywords: ["tokushima"] },
  { code: "JP-38", nameJa: "愛媛", nameZh: "爱媛", nameEn: "Ehime", col: 3, row: 9, lat: 33.84, lon: 132.77, keywords: ["ehime", "matsuyama"] },
  { code: "JP-39", nameJa: "高知", nameZh: "高知", nameEn: "Kochi", col: 4, row: 10, lat: 33.56, lon: 133.53, keywords: ["kochi"] },
  { code: "JP-40", nameJa: "福岡", nameZh: "福冈", nameEn: "Fukuoka", col: 1, row: 7, lat: 33.61, lon: 130.42, keywords: ["fukuoka", "hakata", "博多", "paypay"] },
  { code: "JP-41", nameJa: "佐賀", nameZh: "佐贺", nameEn: "Saga", col: 0, row: 7, lat: 33.25, lon: 130.30, keywords: ["saga"] },
  { code: "JP-42", nameJa: "長崎", nameZh: "长崎", nameEn: "Nagasaki", col: 0, row: 8, lat: 32.75, lon: 129.87, keywords: ["nagasaki"] },
  { code: "JP-44", nameJa: "大分", nameZh: "大分", nameEn: "Oita", col: 1, row: 8, lat: 33.24, lon: 131.61, keywords: ["oita"] },
  { code: "JP-43", nameJa: "熊本", nameZh: "熊本", nameEn: "Kumamoto", col: 1, row: 9, lat: 32.79, lon: 130.74, keywords: ["kumamoto"] },
  { code: "JP-45", nameJa: "宮崎", nameZh: "宫崎", nameEn: "Miyazaki", col: 1, row: 10, lat: 31.91, lon: 131.42, keywords: ["miyazaki"] },
  { code: "JP-46", nameJa: "鹿児島", nameZh: "鹿儿岛", nameEn: "Kagoshima", col: 0, row: 10, lat: 31.56, lon: 130.56, keywords: ["kagoshima"] },
  { code: "JP-47", nameJa: "沖縄", nameZh: "冲绳", nameEn: "Okinawa", col: 0, row: 11, lat: 26.21, lon: 127.68, keywords: ["okinawa", "naha", "那覇"] },
];

const resolvePrefectureCode = (point: FootprintPoint): string | null => {
  const combined = `${point.city ?? ""} ${point.venueName ?? ""}`.toLowerCase();
  for (const pref of JAPAN_PREFECTURES) {
    if (
      combined.includes(pref.nameJa.toLowerCase()) ||
      combined.includes(pref.nameZh.toLowerCase()) ||
      combined.includes(pref.nameEn.toLowerCase()) ||
      pref.keywords.some((kw) => combined.includes(kw))
    ) {
      return pref.code;
    }
  }
  if (point.latitude >= 24 && point.latitude <= 46 && point.longitude >= 122.5 && point.longitude <= 146.5) {
    let best: JapanPrefTile | null = null;
    let bestDist = Infinity;
    for (const pref of JAPAN_PREFECTURES) {
      const dist = Math.hypot(pref.lat - point.latitude, pref.lon - point.longitude);
      if (dist < bestDist) {
        bestDist = dist;
        best = pref;
      }
    }
    return best?.code ?? null;
  }
  return null;
};

const DEFAULT_CENTER: [number, number] = [35.68, 139.76];
const DEFAULT_ZOOM = 6;

function FitFootprintBounds({ points }: { points: FootprintPoint[] }) {
  const map = useMap();

  useEffect(() => {
    window.setTimeout(() => map.invalidateSize(), 0);

    if (points.length === 0) {
      map.setView(DEFAULT_CENTER, DEFAULT_ZOOM);
      return;
    }

    const bounds = L.latLngBounds(points.map((point) => [point.latitude, point.longitude]));
    map.fitBounds(bounds, {
      maxZoom: points.length === 1 ? 12 : 9,
      padding: [48, 48],
    });
  }, [map, points]);

  return null;
}

const escapeHtml = (value: string) =>
  value.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");

const JAPAN_TILE_BOUNDS: [[number, number], [number, number]] = [
  [23.8, 122.5],
  [46.2, 146.5],
];

const PRESET_MAP_ICONS = ["", "🎤", "🎭", "🎸", "⭐", "🩷", "👑", "✨", "🎵", "🚩"] as const;

const createCapsuleMarkerIcon = (point: FootprintPoint, verticalOffsetPx = 0, customIcon?: string) => {
  const rawName = point.venueName || point.title || "Venue";
  const shortLabel = rawName.length > 14 ? `${rawName.slice(0, 13)}…` : rawName;
  const iconHtml = customIcon
    ? `<span class="footprint-pill-emoji">${escapeHtml(customIcon)}</span>`
    : `<span class="footprint-pill-dot"></span>`;
  return L.divIcon({
    className: "footprint-pill-icon-wrapper",
    html: `<div class="footprint-pill-marker ${point.isUpcoming ? "footprint-pill-marker--upcoming" : ""}" style="transform:translate(-50%, calc(-50% + ${verticalOffsetPx}px))">${iconHtml}<span class="footprint-pill-label">${escapeHtml(shortLabel)}</span></div>`,
    iconSize: [0, 0],
    iconAnchor: [0, 0],
    popupAnchor: [0, -16 + verticalOffsetPx],
  });
};

export function FootprintMap({ points }: FootprintMapProps) {
  const { t } = useTranslation();
  const { theme, venueIcons, updateVenueIcon } = useUserSettings();
  const isNight = theme === "night";
  const [mapMode, setMapMode] = useState<"real" | "japan47">("real");
  const [mapStyle, setMapStyle] = useState<"transit" | "minimal">("transit");
  const [showRoutes, setShowRoutes] = useState(true);
  const [selectedPref, setSelectedPref] = useState<string | null>(null);

  const handleSetVenueIcon = (venueKey: string, icon: string) => {
    void updateVenueIcon(venueKey, icon);
  };

  const markerIcons = useMemo(() => {
    const result: Record<string, L.DivIcon> = {};
    const placed: Array<{ lat: number; lon: number }> = [];
    for (const point of points) {
      const nearbyCount = placed.filter(
        (p) => Math.abs(p.lat - point.latitude) < 0.03 && Math.abs(p.lon - point.longitude) < 0.03,
      ).length;
      const verticalOffset = nearbyCount === 0 ? 0 : nearbyCount % 2 === 1 ? -22 : 22;
      const icon =
        (point.venueId ? venueIcons[point.venueId] : undefined) ||
        (point.venueName ? venueIcons[point.venueName] : undefined);
      result[point.eventId] = createCapsuleMarkerIcon(point, verticalOffset, icon);
      placed.push({ lat: point.latitude, lon: point.longitude });
    }
    return result;
  }, [points, venueIcons]);

  const routePositions = useMemo<[number, number][]>(() => {
    const sorted = [...points].sort((a, b) => a.date.localeCompare(b.date));
    const coords: [number, number][] = [];
    for (const p of sorted) {
      const prev = coords[coords.length - 1];
      if (!prev || Math.abs(prev[0] - p.latitude) > 0.001 || Math.abs(prev[1] - p.longitude) > 0.001) {
        coords.push([p.latitude, p.longitude]);
      }
    }
    return coords;
  }, [points]);

  const prefMap = useMemo(() => {
    const counts: Record<string, FootprintPoint[]> = {};
    for (const p of points) {
      const code = resolvePrefectureCode(p);
      if (code) {
        counts[code] = counts[code] ? [...counts[code], p] : [p];
      }
    }
    return counts;
  }, [points]);

  const litPrefCount = Object.keys(prefMap).length;
  const activePrefTile = selectedPref ? JAPAN_PREFECTURES.find((p) => p.code === selectedPref) : null;

  return (
    <div className="footprint-map-container">
      <div className="footprint-map-toolbar">
        <div className="footprint-mode-pill" role="tablist">
          <button
            className={`footprint-mode-btn${mapMode === "real" ? " is-active" : ""}`}
            onClick={() => setMapMode("real")}
            type="button"
          >
            实景足迹
          </button>
          <button
            className={`footprint-mode-btn${mapMode === "japan47" ? " is-active" : ""}`}
            onClick={() => setMapMode("japan47")}
            type="button"
          >
            日本制霸 ({litPrefCount}/47)
          </button>
        </div>

        {mapMode === "real" ? (
          <div style={{ display: "flex", gap: "6px", alignItems: "center" }}>
            <button
              className="footprint-route-toggle"
              onClick={() => setMapStyle((prev) => (prev === "transit" ? "minimal" : "transit"))}
              type="button"
            >
              {mapStyle === "transit" ? "底图：电车路线" : "底图：极简灰"}
            </button>
            <button
              className={`footprint-route-toggle${showRoutes ? " is-active" : ""}`}
              onClick={() => setShowRoutes((prev) => !prev)}
              type="button"
            >
              {showRoutes ? "巡礼航线：开" : "巡礼航线：关"}
            </button>
          </div>
        ) : null}
      </div>

      {mapMode === "real" ? (
        <MapContainer
          attributionControl
          center={DEFAULT_CENTER}
          className={`footprint-map ${mapStyle === "transit" ? "footprint-map--transit" : "footprint-map--canvas"}`}
          minZoom={2}
          maxZoom={mapStyle === "transit" ? 19 : 16}
          scrollWheelZoom
          zoom={DEFAULT_ZOOM}
        >
          {mapStyle === "transit" ? (
            <TileLayer
              attribution="&copy; Google Maps"
              key="google-ja-transit"
              maxZoom={19}
              minZoom={2}
              subdomains={["mt0", "mt1", "mt2", "mt3"]}
              url="https://{s}.google.com/vt/lyrs=m,transit&x={x}&y={y}&z={z}&hl=ja&scale=2"
              zIndex={1}
            />
          ) : (
            <>
              <TileLayer
                attribution="Tiles &copy; Esri"
                key={isNight ? "esri-dark-base" : "esri-light-base"}
                maxZoom={16}
                minZoom={2}
                url={
                  isNight
                    ? "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/{z}/{y}/{x}"
                    : "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Light_Gray_Base/MapServer/tile/{z}/{y}/{x}"
                }
                zIndex={1}
              />
              <TileLayer
                key={isNight ? "esri-dark-ref" : "esri-light-ref"}
                maxZoom={16}
                minZoom={2}
                opacity={isNight ? 0.85 : 0.92}
                url={
                  isNight
                    ? "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Reference/MapServer/tile/{z}/{y}/{x}"
                    : "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Light_Gray_Reference/MapServer/tile/{z}/{y}/{x}"
                }
                zIndex={2}
              />
            </>
          )}
          <FitFootprintBounds points={points} />
          {showRoutes && routePositions.length >= 2 ? (
            <Polyline
              pathOptions={{
                color: "#e04b6e",
                weight: 2.5,
                opacity: 0.55,
                dashArray: "7 6",
              }}
              positions={routePositions}
            />
          ) : null}
          {points.map((point) => {
            const time = formatFootprintPopupTime(point.doorsOpenTime, point.startTime, {
              doors: t("footprint.doors"),
              start: t("footprint.start"),
            });
            const weather = point.weatherCode !== undefined ? t(weatherCodeToKey(point.weatherCode)) : "";

            return (
              <Marker
                icon={markerIcons[point.eventId]}
                key={point.eventId}
                position={[point.latitude, point.longitude]}
              >
                <Popup className="footprint-popup">
                  <div>
                    <strong>{point.title}</strong>
                    <p>{[point.artist, point.venueName].filter(Boolean).join(" · ")}</p>
                    <dl>
                      <dt>{t("footprint.date")}</dt>
                      <dd>{formatDate(point.date)}</dd>
                      <dt>{t("footprint.location")}</dt>
                      <dd>{[point.city, point.country].filter(Boolean).join(", ")}</dd>
                      {time.doors ? (
                        <>
                          <dt>{t("footprint.doors")}</dt>
                          <dd>{time.doors.replace(`${t("footprint.doors")}: `, "")}</dd>
                        </>
                      ) : null}
                      {time.start ? (
                        <>
                          <dt>{t("footprint.start")}</dt>
                          <dd>{time.start.replace(`${t("footprint.start")}: `, "")}</dd>
                        </>
                      ) : null}
                      {weather || typeof point.temperature === "number" ? (
                        <>
                          <dt>{t("footprint.weather")}</dt>
                          <dd>
                            {[weather, typeof point.temperature === "number" ? `${point.temperature.toFixed(1)}°C` : ""]
                              .filter(Boolean)
                              .join(" / ")}
                          </dd>
                        </>
                      ) : null}
                    </dl>
                    <div className="footprint-icon-picker">
                      <span>地标图标</span>
                      <div className="footprint-icon-picker-row">
                        {PRESET_MAP_ICONS.map((emoji) => {
                          const venueKey = point.venueId || point.venueName || point.eventId;
                          const currentIcon =
                            (point.venueId ? venueIcons[point.venueId] : undefined) ||
                            (point.venueName ? venueIcons[point.venueName] : undefined) ||
                            "";
                          const active = currentIcon === emoji;
                          return (
                            <button
                              className={`footprint-icon-chip${active ? " is-active" : ""}`}
                              key={emoji || "default"}
                              onClick={() => handleSetVenueIcon(venueKey, emoji)}
                              type="button"
                            >
                              {emoji || "●"}
                            </button>
                          );
                        })}
                      </div>
                    </div>
                  </div>
                </Popup>
              </Marker>
            );
          })}
        </MapContainer>
      ) : (
        <div className="japan47-board">
          <div className="japan47-header">
            <div>
              <span className="japan47-eyebrow">JAPAN CONQUEST · 47 都道府县</span>
              <h3>日本参战制霸图</h3>
            </div>
            <div className="japan47-score">
              <strong>{litPrefCount}</strong>
              <span>/ 47</span>
            </div>
          </div>

          <div className="japan47-progress">
            <div className="japan47-progress-fill" style={{ width: `${(litPrefCount / 47) * 100}%` }} />
          </div>

          <div className="japan47-grid">
            {JAPAN_PREFECTURES.map((pref) => {
              const count = prefMap[pref.code]?.length ?? 0;
              const tier = count >= 4 ? 3 : count >= 2 ? 2 : count === 1 ? 1 : 0;
              const isHokkaido = pref.code === "JP-01";
              return (
                <button
                  className={`japan47-tile japan47-tile--t${tier}${selectedPref === pref.code ? " is-selected" : ""}`}
                  key={pref.code}
                  onClick={() => setSelectedPref((prev) => (prev === pref.code ? null : pref.code))}
                  style={{
                    gridColumn: isHokkaido ? `${pref.col + 1} / span 2` : `${pref.col + 1}`,
                    gridRow: isHokkaido ? `${pref.row + 1} / span 2` : `${pref.row + 1}`,
                  }}
                  title={`${pref.nameJa} (${pref.nameZh}) · ${count} 场`}
                  type="button"
                >
                  <span>{isHokkaido ? "北海道" : pref.nameJa.slice(0, 2)}</span>
                </button>
              );
            })}
          </div>

          {activePrefTile ? (
            <div className="japan47-detail">
              <div className="japan47-detail-head">
                <strong>
                  {activePrefTile.nameJa} ({activePrefTile.nameZh})
                </strong>
                <span>{(prefMap[activePrefTile.code]?.length ?? 0) > 0 ? `已参战 ${prefMap[activePrefTile.code].length} 场` : "尚未点亮"}</span>
              </div>
              {(prefMap[activePrefTile.code]?.length ?? 0) > 0 ? (
                <ul>
                  {prefMap[activePrefTile.code].map((item) => (
                    <li key={item.eventId}>
                      <span>{item.venueName}</span>
                      <small>{item.date}</small>
                    </li>
                  ))}
                </ul>
              ) : (
                <p>还没有在{activePrefTile.nameZh}的参战记录，期待下次远征点亮！</p>
              )}
            </div>
          ) : null}
        </div>
      )}
    </div>
  );
}
