import { build } from "esbuild";
import { mkdir, writeFile } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(__dirname, "..");
const venuesEntry = path.join(repoRoot, "src", "data", "venues.ts");
const outputDir = path.join(repoRoot, "android", "app", "src", "main", "assets");
const outputFile = path.join(outputDir, "venues.json");

const result = await build({
  entryPoints: [venuesEntry],
  bundle: true,
  write: false,
  format: "esm",
  platform: "node",
});

const code = result.outputFiles[0].text;
const moduleUrl = `data:text/javascript;base64,${Buffer.from(code, "utf8").toString("base64")}`;
const venuesModule = await import(moduleUrl);

const payload = {
  version: 1,
  exportedAt: new Date().toISOString(),
  regionOrder: venuesModule.venueRegionOrder ?? [],
  categoryOrder: venuesModule.venueCategoryOrder ?? [],
  venues: (venuesModule.venues ?? []).map((venue) => ({
    id: venue.id,
    name: venue.name,
    nameJa: venue.nameJa ?? null,
    nameZh: venue.nameZh ?? null,
    aliases: venue.aliases ?? [],
    city: venue.city,
    prefecture: venue.prefecture ?? null,
    country: venue.country,
    region: venue.region ?? null,
    category: venue.category ?? "other",
    latitude: venue.latitude,
    longitude: venue.longitude,
    capacity: venue.capacity ?? null,
    supportedSeatMap: Boolean(venue.supportedSeatMap),
  })),
};

await mkdir(outputDir, { recursive: true });
await writeFile(outputFile, `${JSON.stringify(payload, null, 2)}\n`, "utf8");

console.log(`Exported ${payload.venues.length} built-in venues to ${path.relative(repoRoot, outputFile)}`);
