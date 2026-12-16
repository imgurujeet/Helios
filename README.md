<div align="center">

# Helios: AI Prompt Library

**Discover, copy and launch AI image and video prompts, with step-by-step guides for the best tool to use.**

<a href="https://play.google.com/store/apps/details?id=ai.achaialabs.helios">
  <img alt="Get it on Google Play" height="80"
       src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png"/>
</a>

![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF?logo=kotlin&logoColor=white)
![Compose Multiplatform](https://img.shields.io/badge/Compose%20Multiplatform-1.13.0-4285F4?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-API%2028%2B-3DDC84?logo=android&logoColor=white)
![Supabase](https://img.shields.io/badge/Backend-Supabase-3FCF8E?logo=supabase&logoColor=white)
![Version](https://img.shields.io/badge/version-1.4.0-F59E0B)

[Play Store](https://play.google.com/store/apps/details?id=ai.achaialabs.helios) ·
[Website](https://heliosai.achaialabs.tech) ·
[Privacy](https://heliosai.achaialabs.tech/privacy) ·
[Terms](https://heliosai.achaialabs.tech/terms)

</div>

---

## What is Helios?

Helios is a curated library of AI prompts for image and video generators.
Each prompt shows its result (image or video), the exact prompt text, and the
tool that works best. One tap copies the prompt and opens that tool (ChatGPT,
Gemini, Runway and others) with the prompt ready to paste.

## Screenshots

<p align="center">
  <img src="docs/screenshots/home.jpg" width="250" alt="Home feed with hero carousel and Popular / Latest / Remix filter"/>
  &nbsp;
  <img src="docs/screenshots/constellations.jpg" width="250" alt="Constellations: categories as animated carousels"/>
  &nbsp;
  <img src="docs/screenshots/prompt_detail.jpg" width="250" alt="Prompt detail with ambient background and AI tool uplinks"/>
</p>

<p align="center">
  <b>Home</b>: hero carousel, sliding filter, staggered feed &nbsp;·&nbsp;
  <b>Constellations</b>: categories in carousels &nbsp;·&nbsp;
  <b>Prompt detail</b>: image-tinted ambient background, one-tap AI tool launch
</p>

## Features

| | |
|---|---|
| **Home feed** | Popular / Latest / Remix feeds in a staggered grid, hero carousel, pull-to-refresh, infinite scroll |
| **Videos (Reels)** | Video-prompt grid that opens an Instagram-style vertical reels player: swipe, tap to pause, double-tap to like, mute, preloading |
| **Step-by-step guides** | Per-video **Instructions** sheet: best tool and why, the prompt, numbered steps, alternative tools, pro tips |
| **Constellations (Explore)** | Categories as animated carousels with "View all" pages |
| **Prompt detail** | Swipeable pager, ambient background tinted from the image colour, copy, and one-tap launch of the recommended AI app |
| **Search** | Paginated search across prompts |
| **Loved** | Liked prompts, available offline (Profile → Your Library) |
| **Share cards** | Generates a branded image card of the prompt to share |
| **Monetisation** | RevenueCat Pro subscription, AdMob rewarded ads that unlock content and grant ad-free minutes, native ads in feeds |
| **Offline-first** | Room is the source of truth; cached feeds, images and videos work without network, within fixed size limits |
| **Live updates** | Supabase Realtime pushes new, edited and deleted prompts to open screens |
| **Polish** | Shimmer loading, spring-based like bursts with floating hearts, sliding filter pill, entrance and placement animations |

## Tech stack

| Area | Library |
|---|---|
| Language / UI | Kotlin 2.5, **Compose Multiplatform 1.13**, Material 3 Expressive |
| Navigation | Navigation 3 (`NavKey`, `NavDisplay`) |
| DI | Koin 4 |
| Local DB | Room 2.8 (KMP, bundled SQLite) with versioned migrations |
| Networking / backend | Supabase (`postgrest`, `realtime`, `auth`), Ktor 3 |
| Images | Coil 3 (shared loader, 150 MB disk cache, video-frame decoder) |
| Video | Media3 ExoPlayer with a 250 MB LRU `SimpleCache` and preloading |
| Paging | AndroidX Paging (KMP) |
| Payments / ads | RevenueCat KMP, Google Mobile Ads (rewarded and native) |
| Firebase | Messaging (Installation-ID push), Analytics, Crashlytics, Remote Config, In-App Messaging |
| Animations | Compose animation APIs, Compottie (Lottie) |
| Build | AGP 9.5, Gradle 9.9, KSP, BuildKonfig, version catalog |

## Architecture

Clean architecture with a unidirectional data flow, offline-first:

```
          Supabase (REST + Realtime)
                    │
          RemoteDataSource (DTOs)
                    │
 Repository ──────► Room (entities)  ◄── single source of truth
                    │  Flow
          UseCases (domain models)
                    │
          ViewModel (StateFlow<UiState>)
                    │
          Compose screens (UI models)
```

- **Screens never read the network directly.** Repositories write to Room and
  the UI observes Room through `Flow`s, so screens render instantly from cache
  and update when fresh data arrives.
- **Feeds** are ordered by a `home_feed` table (`feedType` + position), so
  Home, Videos and other lists share one `prompts` table without duplicates.
- **Cache limits** live in `data/cache/CachePolicy.kt`. `CacheMaintenance`
  runs on app start and trims feeds to 200 items, expires unpinned prompts
  after 3 days and caps them at 300. Liked and bookmarked prompts are never
  removed.

### Project structure

```
.
├── androidApp/               Android entry point (Application, Activity, manifest)
├── iosApp/                   iOS entry point (Xcode project)
├── shared/
│   ├── schemas/              Room schema history (used by migrations)
│   └── src/
│       ├── commonMain/kotlin/ai/achaialabs/helios/heliosApp/
│       │   ├── app/          App root, MainViewModel, in-app update
│       │   ├── ad/           Ad manager + ad UI
│       │   ├── data/         cache/, local/ (Room), remote/ (Supabase), repository/
│       │   ├── domain/       models, repository interfaces, use cases
│       │   ├── di/           Koin modules
│       │   ├── firebase/     analytics, messaging, remote config wrappers
│       │   └── ui/           home, videos, explore, promptDetail, search,
│       │                     profile, favourite, share, media, navigation, components
│       ├── androidMain/      Android actuals (ExoPlayer, Coil video, launchers, DB builder)
│       └── iosMain/          iOS actuals
├── docs/                     Feature notes and backend prompts
└── gradle/libs.versions.toml Version catalog
```

## Getting started

### Requirements

- Android Studio (2026.2 or newer, supporting AGP 9.5)
- JDK 17+ (the JetBrains Runtime bundled with Android Studio works)
- Android SDK 37.1 (compileSdk), min SDK 28

### 1. Clone

```bash
git clone https://github.com/imgurujeet/Helios.git
cd Helios
```

### 2. Add your keys to `local.properties`

This file is git-ignored. Create it in the project root if it doesn't exist:

```properties
sdk.dir=/path/to/Android/sdk

SUPABASE_URL=https://<project>.supabase.co
SUPABASE_KEY=<supabase-anon-key>
GOOGLE_CLIENT_ID=<google-oauth-web-client-id>
REVENUECAT_API_KEY=<revenuecat-public-sdk-key>
ADMOB_APP_ID=<admob-app-id>
REWARDED_AD_UNIT_ID=<rewarded-ad-unit-id>
NATIVE_AD_UNIT_ID=<native-ad-unit-id>
```

The keys are exposed to shared code through **BuildKonfig**. For development,
use Google's [test ad unit IDs](https://developers.google.com/admob/android/test-ads).

### 3. Add Firebase config

Download `google-services.json` from your Firebase project and place it at
`androidApp/google-services.json` (also git-ignored).

### 4. Build and run

```bash
./gradlew :androidApp:assembleDebug      # debug APK
./gradlew :androidApp:installDebug       # install on a connected device
./gradlew :androidApp:bundleRelease      # Play Store bundle (needs signing config)
```

Or pick the `androidApp` run configuration in Android Studio.

### Tests

```bash
./gradlew :shared:testAndroidHostTest
```

## Backend

The app expects a Supabase project with `prompts`, `categories`, `tool`,
`profiles` and a `prompts_with_user_state` view, plus realtime enabled on
`prompts`. For the video-guide schema (`prompts.video_guide` JSON),
media encoding rules and the admin-panel spec, see:

- [`docs/VIDEO_PROMPTS_BACKEND_PROMPT.md`](docs/VIDEO_PROMPTS_BACKEND_PROMPT.md): backend and admin panel changes
- [`docs/VIDEO_PROMPTS_CHANGES.md`](docs/VIDEO_PROMPTS_CHANGES.md): what changed in the app and how to test it

## Database migrations

Room schemas are exported to `shared/schemas/`. When you change an entity:

1. Bump the `version` in `PromptDatabase`.
2. Add a `Migration` in `data/local/database/Migrations.kt` and register it in `ALL_MIGRATIONS`.
3. Commit the newly generated schema JSON.

Don't rely on destructive migration: it would wipe the signed-in user and Pro state on update.

## Contributing

1. Fork the repo and create a branch: `git checkout -b feature/my-change`.
2. Follow the existing layering (UI → ViewModel → UseCase → Repository → Room / remote).
3. Make sure `./gradlew :androidApp:assembleDebug` passes.
4. Open a pull request with a short description and screenshots for UI changes.

## Author

**Gurujeet** · Achaia Labs

[![GitHub](https://img.shields.io/badge/GitHub-imgurujeet-181717?logo=github)](https://github.com/imgurujeet)
[![Google Play](https://img.shields.io/badge/Google%20Play-Helios-414141?logo=googleplay)](https://play.google.com/store/apps/details?id=ai.achaialabs.helios)
[![Website](https://img.shields.io/badge/Website-heliosai.achaialabs.tech-F59E0B)](https://heliosai.achaialabs.tech)

If you find this project useful, consider giving it a ⭐ on GitHub and rating Helios on the Play Store.
