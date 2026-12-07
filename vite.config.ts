import tailwindcss from "@tailwindcss/vite";
import react from "@vitejs/plugin-react";
import { defineConfig, type Plugin } from "vite";

function parseEventUrlDevPlugin(): Plugin {
  return {
    name: "stagelog-parse-event-url-dev",
    configureServer(server) {
      server.middlewares.use("/api/parse-event-url", (req, res) => {
        const nodeReq = req as unknown as { url?: string };
        const nodeRes = res as unknown as {
          statusCode: number;
          setHeader: (name: string, value: string) => void;
          end: (chunk: string) => void;
        };
        void (async () => {
          const reqUrl = new URL(nodeReq.url || "/", "http://localhost");
          const target = reqUrl.searchParams.get("url");
          nodeRes.setHeader("Content-Type", "application/json; charset=utf-8");

          if (!target) {
            nodeRes.statusCode = 400;
            nodeRes.end(JSON.stringify({ error: "Missing url parameter" }));
            return;
          }

          try {
            const parsed = new URL(target);
            if (parsed.protocol !== "http:" && parsed.protocol !== "https:") {
              nodeRes.statusCode = 400;
              nodeRes.end(JSON.stringify({ error: "Only http/https URLs are supported" }));
              return;
            }
            const upstream = await fetch(parsed.toString(), {
              redirect: "follow",
              headers: {
                "User-Agent":
                  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36",
                Accept: "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                "Accept-Language": "ja,zh-CN;q=0.9,en;q=0.8",
              },
            });
            if (!upstream.ok) {
              nodeRes.statusCode = 502;
              nodeRes.end(JSON.stringify({ error: `Upstream returned HTTP ${upstream.status}` }));
              return;
            }
            const html = (await upstream.text()).slice(0, 350000);
            nodeRes.statusCode = 200;
            nodeRes.end(JSON.stringify({ url: upstream.url || parsed.toString(), html }));
          } catch (err) {
            nodeRes.statusCode = 502;
            nodeRes.end(JSON.stringify({ error: err instanceof Error ? err.message : "Fetch failed" }));
          }
        })();
      });
    },
  };
}

export default defineConfig({
  plugins: [react(), tailwindcss(), parseEventUrlDevPlugin()],
  build: {
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (!id.includes("node_modules")) {
            return undefined;
          }
          if (id.includes("recharts") || id.includes("d3-") || id.includes("victory-vendor")) {
            return "vendor-charts";
          }
          if (id.includes("leaflet")) {
            return "vendor-map";
          }
          if (id.includes("@supabase")) {
            return "vendor-supabase";
          }
          if (id.includes("i18next")) {
            return "vendor-i18n";
          }
          if (id.includes("lucide-react")) {
            return "vendor-icons";
          }
          return undefined;
        },
      },
    },
  },
});
