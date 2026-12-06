# StageLog JP

> 完整中英双语 README 请见 [README.md](README.md)。本文件为中文单独版。

**StageLog JP** 是一个面向日本演出、舞台活动、二次元/偶像演唱会与多轮票务抽选场景的跨端个人参战档案库，包含 **Web 应用（React + Vite）** 与 **纯原生 Android 客户端（Kotlin + Jetpack Compose）**，双端共享同一套 Supabase 后端并均支持离线本地模式。

- **Web 线上体验**：https://stage-log-jp.vercel.app
- **GitHub 仓库**：https://github.com/Chikachi00/StageLog-JP
- **Android 工程说明**：[android/README.md](android/README.md)
- **Supabase 配置指南**：[SUPABASE_SETUP.md](SUPABASE_SETUP.md)

---

## Android 原生界面预览

| 参战档案 · Classic 暖米纸 | 票根墙 · Night 黑胶暗色 | 票务抽选 V2 · 自动提醒 |
| :---: | :---: | :---: |
| <img src="docs/screenshots/android-home-classic.png" width="240" alt="参战首页" /> | <img src="docs/screenshots/android-wall-night.png" width="240" alt="夜场票根墙" /> | <img src="docs/screenshots/android-tickets-v2.png" width="240" alt="票务抽选 V2" /> |

| 混合全网搜馆 · OSM + 内置库 | 数据洞察 · 年度参战热力图 | 原生分享海报 · 1080×1920 PNG |
| :---: | :---: | :---: |
| <img src="docs/screenshots/android-hybrid-venue-search.png" width="240" alt="混合全网搜馆" /> | <img src="docs/screenshots/android-insights-heatmap.png" width="240" alt="数据洞察热力图" /> | <img src="docs/screenshots/android-share-poster-night.png" width="240" alt="分享海报工作台" /> |

---

## 核心功能

- **参战记录与实体票根**：详细票根卡片 ↔ 票根墙无缝切换、开场/开演时间、座位详情、Open-Meteo 历史天气与现场感想；4 套主题（Classic 暖米纸 / Sakura 樱绯红 / Ocean 碧海青 / Night 黑胶暗色）。
- **票务抽选管理 V2**：按 `ticketGroupKey` 公演分组管理多轮抽选、手动汇率折算（默认 CNY）、中选一键转参战；Android 端支持 **WorkManager 开奖日/付款截止日系统通知提醒**。
- **混合全网搜馆与足迹图**：38 所日本内置核心会场（`npm run sync:android-assets` 一键同步至 Android）+ 免费免 Key 的 OpenStreetMap Photon 实时全球场馆检索，选中即自动填入城市、国家与经纬度。
- **数据洞察与桌面小组件**：年度统计 KPI、参战日历热力图、艺人/会场 TOP 排行、极端天气记忆；Android 端提供 **Jetpack Glance 桌面 Live 倒计时小组件**。
- **分享海报工作台**：Web 端支持 SVG/PNG 导出；Android 端原生离屏渲染 `1080×1920` 高清 PNG，支持 MediaStore 一键存相册与原生系统分享。

---

## 本地运行

### Web 端
```bash
npm install
npm run dev
npm run build                 # 生产构建（含代码分割）
npm run sync:android-assets   # 导出内置场馆 JSON 到 Android 工程
```

### Android 原生端
1. 用 **Android Studio** 打开仓库下的 `android/` 目录（自动读取根目录 `.env.local` 中的 Supabase 配置）。
2. 在 Supabase Dashboard → **Authentication → URL Configuration → Redirect URLs** 添加 `stagelog://auth-callback`。
3. 选择设备或模拟器点击 **Run (`▶`)** 即可运行（支持 Android 8.0 / API 26+）。
