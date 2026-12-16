package ai.achaialabs.helios.heliosApp.data.cache

import ai.achaialabs.helios.heliosApp.data.local.dao.CacheDao
import ai.achaialabs.helios.heliosApp.firebase.crashlytics.CrashlyticsService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlin.time.Clock

/**
 * Trims the Room cache. Run once per app start, in the background.
 *
 * Order matters: feeds are trimmed first, so prompts that dropped out of a feed
 * become unpinned and can be removed by the age and size rules.
 */
class CacheMaintenance(
    private val cacheDao: CacheDao,
    private val crashlytics: CrashlyticsService
) {

    suspend fun run() = withContext(Dispatchers.IO) {
        runCatching {
            val staleBefore = Clock.System.now().toEpochMilliseconds() -
                CachePolicy.STALE_AFTER.inWholeMilliseconds

            val feedRows = cacheDao.trimFeeds(CachePolicy.MAX_FEED_POSITIONS)
            val stale = cacheDao.deleteStaleUnpinned(staleBefore)
            val overCap = cacheDao.trimUnpinned(CachePolicy.MAX_UNPINNED_PROMPTS)

            println(
                "CACHE MAINTENANCE: feedRows=$feedRows stale=$stale overCap=$overCap " +
                    "remaining=${cacheDao.countPrompts()}"
            )
        }.onFailure { e ->
            crashlytics.log("Cache maintenance failed")
            crashlytics.recordException(e)
        }
    }
}
