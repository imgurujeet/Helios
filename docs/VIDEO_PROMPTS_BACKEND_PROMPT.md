# Prompt: update the Helios backend + admin panel for Video Prompts

Copy everything below the line into the AI/developer working on the Supabase backend and the admin panel.

---

You are updating the **Supabase backend** and the **admin panel** of *Helios*, an Android app (Kotlin Multiplatform) that shows AI prompts. The app has a new **Videos** tab: a grid of video prompts that opens a full-screen, Instagram-reels-style player. Each reel has an **Instructions** button that opens a step-by-step guide: which tool is best, what to do in each step, other tools that work, and tips. The guide is locked like the rest of the app: free videos unlock with one rewarded ad (or temporary ad-free time); premium videos need Pro.

The app is already built and shipped against the contract below. **Do not rename existing columns, tables or views**: older app versions read them.

## 1. Existing schema (do not break)

- Table **`prompts`**. The app reads these columns: `id`, `title`, `prompt_text`, `description`, `tags` (text[]), `created_at`, `author_id` → `profiles`, `category_id` → `categories`, `media_type` (`'image'` | `'video'`), `media_url`, `media_thumbnail_url`, `media_duration_ms` (bigint), `media_aspect_ratio` (real, **width / height**), `likes_count`, `comments_count`, `shares_count`, `is_premium` (bool), and the foreign key to table **`tool`** that the app embeds as `tool(*)`.
- Table **`tool`**: `id` (**the Android package name**, e.g. `com.openai.chatgpt`, used to open the app), `name`, `icon_url`.
- View **`prompts_with_user_state`**: `prompts` + per-user `is_liked` and `is_bookmarked`. The app queries this view, not the table.
- RPCs `toggle_prompt_like(p_prompt_id)` and `toggle_prompt_bookmark(p_prompt_id)`.
- Supabase Realtime is enabled on `prompts` (the app listens for insert/update/delete).

A **video prompt** is a normal row in `prompts` with `media_type = 'video'`. The Videos tab queries:
`prompts_with_user_state?media_type=eq.video&order=created_at.desc,id.desc` with `range` pagination (20 per page).

## 2. Database changes

### 2.1 Add the guide column

```sql
alter table public.prompts
  add column if not exists video_guide jsonb;

comment on column public.prompts.video_guide is
  'Step-by-step guide for video prompts (Instructions sheet in the app). Null = app shows a generic guide.';
```

### 2.2 Recreate the view so it exposes `video_guide`

Postgres expands `select p.*` **when the view is created**, so a new column does not appear in an existing view. Get the current definition with `select pg_get_viewdef('public.prompts_with_user_state', true);` and recreate it **with the same columns plus `video_guide`**. Keep the existing `is_liked` / `is_bookmarked` logic, grants and `security_invoker` setting exactly as they are. Pattern:

```sql
create or replace view public.prompts_with_user_state
with (security_invoker = true) as
select
  p.*,                                   -- now includes video_guide
  exists (select 1 from public.prompt_likes l
          where l.prompt_id = p.id and l.user_id = auth.uid()) as is_liked,
  exists (select 1 from public.prompt_bookmarks b
          where b.prompt_id = p.id and b.user_id = auth.uid()) as is_bookmarked
from public.prompts p;
```

(Adapt the table names `prompt_likes` / `prompt_bookmarks` to the real ones from the current definition. `create or replace view` fails if existing columns change order or type. In that case `drop view` and `create view` inside one transaction, then re-apply the grants.)

### 2.3 Validate the guide shape (recommended)

```sql
alter table public.prompts
  add constraint video_guide_shape check (
    video_guide is null or (
      jsonb_typeof(video_guide) = 'object'
      and (video_guide->'steps' is null or jsonb_typeof(video_guide->'steps') = 'array')
      and (video_guide->'tools' is null or jsonb_typeof(video_guide->'tools') = 'array')
      and (video_guide->'tips'  is null or jsonb_typeof(video_guide->'tips')  = 'array')
    )
  );
```

### 2.4 Indexes for the Videos feed

```sql
create index if not exists prompts_video_feed_idx
  on public.prompts (created_at desc, id desc)
  where media_type = 'video';
```

### 2.5 Realtime

Make sure `prompts` is in the `supabase_realtime` publication. For deletes the app only needs the old `id` (the default replica identity is enough).

```sql
-- only if it is not already there:
alter publication supabase_realtime add table public.prompts;
```

## 3. The `video_guide` JSON contract

Every field is optional. The app ignores unknown keys, so you can add more later.

```json
{
  "summary": "Turn a selfie into a cinematic slow-motion portrait in about 10 minutes.",
  "difficulty": "beginner",
  "estimated_minutes": 10,
  "best_tool_id": "com.runwayml.app",
  "best_tool_reason": "Best motion quality for portraits and keeps the face consistent.",
  "tools": [
    { "tool_id": "com.runwayml.app", "name": "Runway", "reason": "Gen-4 keeps faces stable", "url": "https://runwayml.com" },
    { "tool_id": null, "name": "Kling AI", "reason": "Great for longer clips", "url": "https://klingai.com" }
  ],
  "steps": [
    { "title": "Pick a sharp photo", "description": "Front-facing, good light, face fills a third of the frame.", "tool_id": null },
    { "title": "Open Runway → Image to Video", "description": "Upload the photo and paste the prompt.", "tool_id": "com.runwayml.app" },
    { "title": "Set 5s, 9:16", "description": "Vertical format matches the reel you just watched.", "tool_id": null },
    { "title": "Generate and upscale", "description": "Generate 2-3 variations, keep the best, upscale to 1080p.", "tool_id": null }
  ],
  "tips": [
    "Add 'shallow depth of field' if the background is busy.",
    "Re-run with a different seed if the face drifts."
  ]
}
```

Rules the app relies on:
- `difficulty`: `"beginner" | "intermediate" | "advanced"` (shown as a chip).
- `tool_id` / `best_tool_id`: a `tool.id` (Android package) when the tool exists in the `tool` table. The app then shows its icon and opens the app with the prompt pre-filled. Use `null` + `name` + `url` for web-only tools; the app opens `url`.
- `best_tool_id` should also appear in `tools` (that's where its `name`/`url` come from).
- When `video_guide` is null the app shows a generic 3-4 step guide built from `prompt_text`, `description` and the prompt's `tool`.
- The prompt text itself stays in `prompt_text` (shown in the guide with a copy button). Don't duplicate it in the JSON.

## 4. Media requirements (for smooth, cache-friendly playback)

The app caches video bytes on the device (250 MB LRU) and pre-downloads the **first 1 MB** of the next reel. So:
- **MP4, H.264 + AAC, `+faststart`** (moov atom at the start; without it the first MB is useless and playback waits). ffmpeg:
  `ffmpeg -i in.mp4 -c:v libx264 -preset slow -crf 23 -vf "scale=720:-2" -c:a aac -b:a 128k -movflags +faststart out.mp4`
- Vertical **9:16, 720×1280** preferred, ≤ 15 MB, ≤ 60 s.
- Always fill `media_thumbnail_url` (JPEG/WebP, 540×960). Without it the app has to decode a frame from the video.
- `media_aspect_ratio` = **width ÷ height** (720×1280 → `0.5625`). The app crops portrait (< 0.8) to full screen and letterboxes landscape.
- `media_duration_ms` in **milliseconds** (shown as "0:15").
- Serve from Supabase Storage / CDN with `Cache-Control: public, max-age=31536000, immutable` and **a new file name for every new version** (never overwrite a URL; cached copies would never update).

## 5. Admin panel: "Video Prompt" editor

Build (or extend the prompt editor with) a form that writes one `prompts` row with `media_type = 'video'`:

1. **Video upload** → Supabase Storage. On upload, read width/height/duration in the browser (`<video>` metadata) and fill `media_aspect_ratio` and `media_duration_ms` automatically. Warn if the file isn't 9:16, is > 15 MB, or isn't faststart (or transcode server-side with the ffmpeg command above in an Edge Function / worker).
2. **Thumbnail**: upload, or "grab current frame" from the preview player (canvas → WebP) → `media_thumbnail_url`.
3. Title, **Prompt text** (`prompt_text`), Description (`description`), Category, Tags, **Premium** toggle (`is_premium`), Recommended tool (existing `tool` FK).
4. **Guide builder** (writes `video_guide`):
   - Summary (textarea), Difficulty (select), Estimated minutes (number).
   - **Best tool**: select from the `tool` table + "reason" text.
   - **Tools** repeater: either select a `tool` row (fills `tool_id` + `name`) or a custom web tool (`name` + `url`), plus "reason".
   - **Steps** repeater (drag to reorder): title, description, optional tool select.
   - **Tips** repeater.
   - A live **JSON preview** and a **phone preview** (a 9:16 frame showing the reel with the Instructions sheet) before publishing.
5. Validation: title + prompt text + video required; at least 2 steps recommended; `best_tool_id` must exist in `tools`; URLs must be https.
6. Save = `insert`/`update` on `prompts`. The app picks it up live (Realtime) for users with the Videos tab open, and on next open (5-minute freshness) for everyone else. Deleting a row removes it from every device's cache on the next realtime event or refresh.

Also add a **"Missing guide"** filter to the admin list (`media_type = 'video' and video_guide is null`) so editors can backfill guides for existing videos.

## 6. Acceptance checklist

- [ ] `select video_guide from prompts_with_user_state limit 1;` works for the `authenticated` role.
- [ ] `select id from prompts_with_user_state where media_type = 'video' order by created_at desc limit 20;` returns the new videos.
- [ ] A row with the example JSON above shows, in the app: "Best tool: Runway", 4 numbered steps, 2 tips, other tool "Kling AI".
- [ ] A premium video shows "Unlock with Pro"; a free one shows "Reveal Prompt" (rewarded ad).
- [ ] Inserting a video in the admin panel appears in the open Videos tab within seconds.
- [ ] Videos start in < 1 s on 4G (faststart + 720p).
