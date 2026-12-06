# StageLog JP

> **Keep every live memory as a ticket stub.**  
> Personal live event archive, multi-round ticket lottery tracker, hybrid venue search, footprint visualization, and analytics — available as both a **Web App** (React + Vite) and a **Native Android App** (Kotlin + Jetpack Compose) sharing the same Supabase backend.

[中文](#中文版) | [English](#english-version)

[Live Demo](https://stage-log-jp.vercel.app) · [Android Client](android/README.md) · [Supabase Setup](SUPABASE_SETUP.md) · [Development Log](DEVELOPMENT_LOG.md)

---

## Android Native Preview

| 参战档案 · Classic 暖米纸 | 票根墙 · Night 黑胶暗色 | 票务抽选 V2 · 自动提醒 |
| :---: | :---: | :---: |
| <img src="docs/screenshots/android-home-classic.png" width="240" alt="Events Home Classic" /> | <img src="docs/screenshots/android-wall-night.png" width="240" alt="Ticket Wall Night Vinyl Gold" /> | <img src="docs/screenshots/android-tickets-v2.png" width="240" alt="Ticket Lottery V2" /> |

| 混合全网搜馆 · OSM + 内置库 | 数据洞察 · 年度参战热力图 | 原生分享海报 · 1080×1920 PNG |
| :---: | :---: | :---: |
| <img src="docs/screenshots/android-hybrid-venue-search.png" width="240" alt="Hybrid Online Venue Search" /> | <img src="docs/screenshots/android-insights-heatmap.png" width="240" alt="Insights Heatmap" /> | <img src="docs/screenshots/android-share-poster-night.png" width="240" alt="Native Share Poster Night" /> |

---

## 中文版

### 项目简介

**StageLog JP** 是专为日本 Live、舞台活动、二次元/偶像演唱会及多轮票务抽选打造的跨端个人参战档案库（**Web + 纯原生 Android Monorepo**）：

- **双端数据实时互通**：Web 与 Android 共用同一套 Supabase 数据库、RLS 权限和 `event-images` 私有存储桶；未登录时均可完整运行在本地离线模式（Web 用 `localStorage`，Android 用 Room SQLite）。
- **克制的日系实体票根美学**：保留并精修 4 套主题——**Classic（暖米纸 + 朱印红）**、**Sakura（浅樱宣纸 + 樱绯红）**、**Ocean（晴空冷白 + 碧海青）**、**Night（暖炭黑 + 舞台琥珀金黑胶风）**，全站数据区域采用等宽数字（`tabular-nums`）。

### 核心功能

#### 1. 参战记录与实体票根
- 支持「详细票根卡片」与「2 列票根墙」切换（Web 端接入原生 View Transitions API 原位变形重排，Android 端采用 Jetpack Compose Canvas 自绘半券虚线齿孔与半圆撕口）。
- 记录艺人、演出标题、日期、开场/开演时间、会场、座位（Gate / Level / Block / Row / Seat）、票种、现场感想与图片。
- 根据场馆坐标与演出日期自动拉取 **Open-Meteo** 历史天气。

#### 2. 票务抽选管理 V2
- 同一场公演通过 `ticketGroupKey` 分组追踪多轮抽选（最速先行 / CD 抽选 / FC / 一次 / 二次 / 一般发售等）。
- 记录平台（e+ / ぴあ / L-tike / ticket board / Rakuten）、申请/中选/付款张数、原币金额与手动汇率折算（默认展示 CNY）。
- 支持中选轮次**一键转为参战记录**；Android 端额外内置 **WorkManager 系统级通知提醒**，自动为开奖日与付款截止日排期推送。

#### 3. 混合全网搜馆与足迹图
- 内置 **38 所日本核心巨蛋/竞技场/Livehouse**（中/日/英/别名检索 + 坐标 + 自制座位图），并通过 `npm run sync:android-assets` 一键同步至 Android `assets/venues.json`。
- Android 端接入 **三层混合搜馆**（0ms 本地核心库 + 免费免 Key 的 OpenStreetMap Photon 实时全球 POI 检索），搜任意场馆选中即自动回填城市、国家与经纬度。
- 足迹视图展示已点亮城市与解锁会场坐标分布（Web 端使用 Leaflet + OSM，Android 端采用原生 Canvas 东亚坐标图）。

#### 4. 数据洞察、桌面小组件与分享海报
- 年度统计概览、**参战日历热力图**、极端天气记忆、艺人/会场 TOP 排行与票务当选率分析。
- **Android 原生桌面小组件（Jetpack Glance）**：在手机桌面直接展示下一场待参战 Live 倒计时（`D-xx`）与年度参战数。
- **分享海报工作台**：支持「精选票根墙 / 年度参战报告」、4 套主题与隐私开关；Web 端支持 SVG/PNG 导出，Android 端通过原生 Canvas 离屏渲染 `1080×1920` 高清 PNG，一键保存到系统相册（MediaStore）或拉起系统分享。

### 仓库结构（Monorepo）

```text
StageLog-JP/
├── src/                         # Web 前端（React 19 + TypeScript + Vite 7 + Tailwind v4）
├── android/                     # 纯原生 Android 客户端（Kotlin 2.1 + Jetpack Compose + Hilt + Room + Supabase-kt）
├── supabase/sql/                # 双端共用的 Supabase 数据库迁移 SQL 与 RLS 策略
├── scripts/
│   ├── exportAndroidAssets.mjs  # 同步内置场馆库 -> android/app/src/main/assets/venues.json
│   └── generateVenueThumbnails.mjs
├── docs/screenshots/            # 预览截图
└── vercel.json                  # 仅修改 android/ 时跳过 Vercel 前端构建
```

### 本地运行

#### Web 端
```bash
npm install
npm run dev
```

常用脚本：
```bash
npm run typecheck             # TypeScript 类型检查
npm run build                 # 生产构建（含按路由与重依赖代码分割，主入口 ~358 kB）
npm run sync:android-assets   # 将 src/data/venues.ts 导出到 Android assets/venues.json
```

#### Android 原生端
详见 [android/README.md](android/README.md)：
1. 使用 **Android Studio** 打开仓库内的 `android/` 目录（`android/app/build.gradle.kts` 会自动读取根目录 `.env.local` 中的 Supabase 凭证）。
2. 如需启用移动端 Magic Link 登录，在 Supabase Dashboard → **Authentication → URL Configuration → Redirect URLs** 中添加 `stagelog://auth-callback`。
3. 选中设备或模拟器，点击 **Run (`▶`)** 即可编译运行（或命令行运行 `android/gradlew :app:assembleDebug`）。

### Supabase 配置

未配置环境变量时，Web 与 Android 均可在本地离线模式下完整运行。配置 `.env.local`（或 Vercel 环境变量）后即可启用云同步：

```bash
VITE_SUPABASE_URL=your-project-url
VITE_SUPABASE_ANON_KEY=your-anon-or-publishable-key
```

> 切勿在前端代码、公开环境变量或仓库提交中使用 `service_role` key。完整 SQL 执行顺序与 RLS 说明请参考 [SUPABASE_SETUP.md](SUPABASE_SETUP.md) 和 [supabase/sql/README.md](supabase/sql/README.md)。

---

## English Version

### Overview

**StageLog JP** is a cross-platform personal live concert archive, ticket lottery tracker, venue footprint map, and analytics suite tailored for Japanese live events — built as a **Web + Native Android Monorepo** sharing a single Supabase backend.

- **Web App (`src/`)**: React 19, TypeScript, Vite 7, Tailwind CSS v4, Recharts, Leaflet, View Transitions API, and code-split bundles (`~358 kB` main entry, down 71.5% from a `1.26 MB` monolith).
- **Native Android App (`android/`)**: 100% native Kotlin 2.1 + Jetpack Compose + Material 3, Offline-First Room SQLite + `supabase-kt` cloud sync, Hilt DI, WorkManager deadline notifications, Jetpack Glance home-screen countdown widget, Photon/OSM hybrid global venue search, and off-screen `1080×1920` Canvas PNG poster export.
- **Unified Design System**: 4 calibrated themes — **Classic** (warm paper + vermilion), **Sakura**, **Ocean**, and **Night** (warm obsidian + stage amber gold) — with `tabular-nums` alignment across dates, seats, and statistics.

### Quick Start

**Web:**
```bash
npm install
npm run dev
```

**Sync built-in venues to Android:**
```bash
npm run sync:android-assets
```

**Android:**
1. Open `android/` in **Android Studio** (automatically reads `VITE_SUPABASE_URL` / `VITE_SUPABASE_ANON_KEY` from root `.env.local` or `android/local.properties`).
2. Add `stagelog://auth-callback` to Supabase Auth Redirect URLs for mobile Magic Link login.
3. Run `:app` on an Android 8.0+ (API 26+) device or emulator.
