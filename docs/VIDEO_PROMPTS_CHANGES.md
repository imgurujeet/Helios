# Video Prompts, Reels and Offline Cache: what changed

## In one paragraph

Helios now has a **Videos** tab in the bottom bar (where **Loved** used to be; Loved moved into **Profile → Your Library**). It shows a grid of video prompts. Tapping one opens a full-screen, Instagram-style **reels** player: swipe up/down, tap to pause, double-tap to like. The **Instructions** button at the bottom center opens a step-by-step guide: best tool, the prompt with a copy button, numbered steps, other tools and tips. The guide is locked exactly like the prompt detail screen: Pro opens everything; free videos unlock with one rewarded ad (which also starts the ad-free minutes); premium videos need Pro and open the paywall. The grid and the reels include native ads for free users. Under the hood, caching was reworked to be **offline-first but bounded**. Only what the user has seen is stored, stale data expires, and images (150 MB) and videos (250 MB) use size-capped disk caches. The database now **migrates** instead of being wiped on app updates.

## User-facing changes

| Where | Before | Now |
|---|---|---|
| Bottom bar | Home · Explore · Loved · Profile | Home · Explore · **Videos** · Profile |
| Loved | Bottom tab | Profile → **Your Library → Loved prompts** (with a back button) |
| Videos tab | — | 2-column grid, thumbnails + duration + PRO badge, pull-to-refresh, infinite scroll, native ads, offline banner and empty state |
| Reels | — | Vertical pager, sound on, loops, tap = pause/play, double-tap = like (heart burst), like button, progress bar, title / author / "made with" tool, **Instructions** button |
| Instructions | — | Bottom sheet: difficulty, time, step count, summary, **Best tool** card ("Copy prompt & open X"), prompt with copy, numbered steps (with "Open tool →"), other tools, tips. Locked by the same gate as prompt details |
| Ads | Native ads in Home/Explore | Also every 6-10 videos in the grid, and a full "Sponsored" page every 5 reels (free users) |
| Video playback everywhere | Re-downloaded every time, kept playing in background | Plays from disk cache when seen before; pauses when the app goes to background |
| Videos without thumbnails | Blank card (empty-string thumbnail) | A frame from the video is shown |
| Durations | Raw milliseconds ("15000") | "0:15" |

## Architecture

```
Supabase (prompts_with_user_state, media_type = 'video')
   │  first page / next page / realtime events
   ▼
PromptRepositoryImpl ── refreshFeed(VIDEO) / syncHomePrompts(VIDEO) / syncVideoFeedRealtime()
   │  writes
   ▼
Room (prompts + home_feed[feedType = VIDEO])   ◄── single source of truth
   │  Flow
   ▼
VideosViewModel (grid)       VideoReelsViewModel (reels + guide unlock)
   ▼                               ▼
VideosScreen               VideoReelsScreen + VideoGuideSheet
```

- Videos reuse the existing `prompts` table and the `home_feed` ordering table with a new `HomeFeedType.VIDEO`. Likes, bookmarks, search, categories and realtime keep working with no new backend table.
- The guide is a single `video_guide` jsonb column. It is stored raw in Room and parsed on read, so new optional guide fields never need a database migration.
- Grid and reels observe **the same cached feed**, so reels continue exactly where the grid is and pagination in one shows in the other.

## Caching (offline-first, bounded)

All limits live in `data/cache/CachePolicy.kt`.

| Layer | Rule |
|---|---|
| Room: feeds | Max 200 positions per feed (Home latest/popular, Videos) |
| Room: other prompts (search, categories, details) | Removed after **3 days** without a network refresh; never more than **300** kept |
| Pinned (never removed) | Anything in a cached feed, liked or bookmarked |
| Freshness | Opening Videos shows the cache instantly and refreshes the first page only if it's older than **5 minutes**; pull-to-refresh always refreshes; realtime pushes backend changes while the tab is open |
| Images (Coil) | One app-wide loader, **150 MB** disk cache + 20 % memory cap (it was unbounded defaults plus a new loader per video thumbnail) |
| Videos (ExoPlayer) | **250 MB** LRU disk cache shared by all players; the first **1 MB** of the next reel is pre-downloaded |
| When | `CacheMaintenance` runs once per app start in the background (from `MainViewModel`) |

Room went from version 14 to **15** with a real migration (`MIGRATION_14_15`, two `ALTER TABLE` statements). Before, any schema change ran `fallbackToDestructiveMigration()`, which wiped the **users** table (including the Pro flag) and all cached and liked data. Now updates keep it.

## Bugs fixed along the way

1. **Realtime prompt deletes** called `deleteCategoryLocally(promptId)`. They deleted a category with that id (usually nothing) and left the deleted prompt in the cache. They now delete the prompt and its feed rows.
2. **Video thumbnails**: a missing thumbnail was mapped to `""`, which rendered blank and blocked the frame-grab fallback.
3. **Thumbnail fallback** built a new `ImageLoader` per card, outside the shared cache.
4. **Duration** text showed milliseconds.
5. **Video player** kept playing when the app went to the background, and never cached video bytes.

## Files

New:
- `domain/model/VideoGuide.kt`: guide model (summary, difficulty, best tool, tools, steps, tips)
- `data/remote/response/VideoGuideJson.kt`: JSON contract + safe parser
- `data/local/database/Migrations.kt`: 14 → 15
- `data/local/dao/CacheDao.kt`: trim / expiry queries
- `data/cache/CachePolicy.kt`, `data/cache/CacheMaintenance.kt`
- `domain/usecase/video/VideoFeedUseCases.kt`: observe / refresh / load more / realtime
- `ui/media/ImageLoading.kt` (+ Android / iOS actuals): bounded Coil loader
- `androidMain/.../ui/media/player/VideoCache.kt`: ExoPlayer SimpleCache + preloading
- `ui/videos/VideosScreen.kt`, `VideosViewModel.kt`, `components/VideoCard.kt`
- `ui/videos/reels/VideoReelsScreen.kt`, `VideoReelsViewModel.kt`, `VideoGuideSheet.kt`
- `docs/VIDEO_PROMPTS_BACKEND_PROMPT.md`: what to change in Supabase and the admin panel

Changed:
- `PromptApiResponse`, `PromptDto`, `PromptEntity`, `Prompt` + mappers: `video_guide`, `cachedAt`, thumbnail/duration fixes
- `PromptDatabase` (v15, `cacheDao`), `getDatabase` (migrations), Android DB builder
- `PromptRemoteDataSource(Impl)`: `VIDEO` feed query, realtime channel per screen
- `PromptRepository(Impl)`: `refreshFeed`, `syncVideoFeedRealtime`
- `ExploreRepositoryImpl`, `ExploreDao`: realtime delete fix
- `PlatformVideoPlayer` (common / Android / iOS): fit/crop, sound, progress, buffering, lifecycle pause, disk cache, preloader
- `App.kt` (image loader), `VideoMedia.android.kt` (thumbnail fallback)
- Navigation: `AppDestinations`, `NavConfig`, `BottomNavItems`, `AppNavigation`
- `ProfileScreen` (Your Library → Loved), `FavouriteScreen` (back button)
- `MainViewModel` + `AppModule` (cache maintenance, new ViewModels / use cases)

## How to test

1. Backend: apply `docs/VIDEO_PROMPTS_BACKEND_PROMPT.md` sections 2-3. Give a video prompt the example `video_guide`.
2. Videos tab → grid loads; pull to refresh; scroll to load more; native ad appears after ~6 videos (free user).
3. Tap a video → reels at that video; swipe; tap pauses; double-tap likes; swipe back starts instantly (cache).
4. Instructions → free video: "Reveal Prompt" → rewarded ad → guide opens. Premium: "Unlock with Pro" → paywall. Pro user: open directly.
5. "Copy prompt & open Runway" → app opens with the prompt (or web URL if not installed).
6. Airplane mode → reopen the app → Videos grid and already-watched videos still play. Offline banner shows.
7. Profile → Your Library → Loved prompts → back arrow returns to Profile.
8. Update from the previous build (DB v14) → still logged in, Pro status kept, liked prompts kept.

## Known limits / next steps

- **iOS**: the video player was an empty stub before this change and still is. The iOS target also has older mismatches (e.g. `ExternalAppLauncher`), so it doesn't compile yet. Android is complete.
- **Loved** lists liked prompts that are in the local cache. A fresh install doesn't download the user's old likes yet (unchanged behavior). A `get_liked_prompts` sync would fix it.
- The guide sheet uses `rememberModalBottomSheetState` and `LocalClipboardManager`, which are deprecated in the newest Compose but still work. The clipboard API matches the rest of the app.

## Update 2: Home polish, mute, ambient detail screen

| Where | Change |
|---|---|
| Home → video card | Tapping a video opens the **reels** player (images still open prompt detail). If that video isn't in the cached Videos feed yet, it plays first and the Videos feed follows it. |
| Reels | **Mute / unmute** button on the right rail; the choice applies to every reel in the session. |
| Home cards | **Like**: heart pops with a spring, throws a ring + sparks, counter rolls up/down. **Double-tap** a card to like it (big heart). **Share**: icon tilts and lifts off like a paper plane. Cards shrink slightly while pressed. |
| Home motion | Cards slide and fade in the first time they appear, and glide to their new place when the feed changes (`animateItem`). The Popular / Latest / Remix filter is now a pill that **slides** to the selected tab with a spring stretch. |
| Share | New "Creating your share card…" animation (pulsing icon, orbiting arc). Home now shows it too; before, Home shared silently. |
| Prompt detail | **Ambient background**: the screen is tinted with the main colour of the prompt's image, with a soft halo behind it. It cross-fades as you swipe between prompts. The top bar turns the same tint when content scrolls under it. |
| Image loading | A **shimmer** sweep shows on every image and video thumbnail until it loads: feed, detail, Videos grid and frame grabs. |

New files: `ui/components/Shimmer.kt`, `ui/media/AmbientColor.kt` (+ Android/iOS actuals), `ui/home/components/FeedAnimations.kt`.
The ambient colour is computed from a 48 px copy of the image taken from Coil's cache, so it costs no extra download. Results are memoised for 64 images. On iOS it falls back to the app's amber.

## Update 3: Explore videos, smoother carousel, hearts

- **Explore ("Constellations"), View All and Search:** tapping a video opens the reels player instead of the prompt detail screen. Explore video cards show a play badge.
- **Explore smoothness:** the carousel (`AdvancedResponsiveCarousel`, also used by the Home hero) no longer recomposes every card on every scroll frame. Card width, position and corner shape are computed during layout and drawing only. Card content keeps a fixed width and the card clips it, so images decode once at full size and don't go soft or squash while cards resize. The Explore list is now mapped to UI models off the main thread.
- **Shimmer:** Explore cards show the shimmer while loading.
- **Like reaction:** liking now sends up a fountain of small multi-coloured hearts. Double-tap (Home cards and reels) throws a ring of hearts around the big heart. It's all drawn on one canvas (`FloatingHeartsBurst`), so there's no extra recomposition.
