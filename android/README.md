# StageLog JP Android (Kotlin + Jetpack Compose)

Native Android client for StageLog JP, living alongside the Web app in the same monorepo and sharing the same Supabase backend (`profiles`, `events`, `ticket_applications`, `custom_venues`, `event-images`).

## Prerequisites

- **Android Studio Ladybug (2024.2)+** (includes JDK 17/21 and Android SDK 35).
- Built-in venues asset synced from Web:
  ```bash
  # Run from repository root
  npm run sync:android-assets
  ```

## Supabase Configuration

`android/app/build.gradle.kts` automatically reads `VITE_SUPABASE_URL` and `VITE_SUPABASE_ANON_KEY` from the repository root `.env.local` (or `SUPABASE_URL` / `SUPABASE_ANON_KEY` from `android/local.properties`).

To enable Magic Link sign-in on Android, add this Redirect URL in Supabase Dashboard → Authentication → URL Configuration:

```text
stagelog://auth-callback
```

## Opening the Project

1. Launch Android Studio → **Open** → select the `android/` directory inside this repository.
2. Wait for Gradle Sync (Android Studio will use its bundled JDK 17/21).
3. Run `:app` on an Android emulator or physical device (Android 8.0 / API 26+).
