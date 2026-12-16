package ai.achaialabs.helios.heliosApp.data.cache

import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

/**
 * One place for every offline-cache limit, so storage use stays predictable.
 *
 * Data (Room): only what the user has seen is cached, never the whole backend.
 * Media: images and videos use size-capped LRU disk caches; the least recently used files go first.
 */
object CachePolicy {

    /** Feed positions kept per feed (Home latest/popular, Videos). ~10 pages. */
    const val MAX_FEED_POSITIONS = 200

    /** Unpinned prompts (search results, category pages, details) older than this are removed. */
    val STALE_AFTER = 3.days

    /** Upper bound of unpinned prompts kept even if fresh. */
    const val MAX_UNPINNED_PROMPTS = 300

    /** A feed is refreshed in the background when its data is older than this. */
    val FEED_REFRESH_INTERVAL = 5.minutes

    /** Disk cache for images (Coil). */
    const val IMAGE_DISK_CACHE_BYTES = 150L * 1024 * 1024

    /** Share of app memory Coil may use for decoded images. */
    const val IMAGE_MEMORY_CACHE_PERCENT = 0.20

    /** Disk cache for video bytes (ExoPlayer), so replays and swipes back work offline. */
    const val VIDEO_DISK_CACHE_BYTES = 250L * 1024 * 1024

    /** How much of the next reel is downloaded ahead of time for instant playback. */
    const val VIDEO_PRELOAD_BYTES = 1L * 1024 * 1024
}
