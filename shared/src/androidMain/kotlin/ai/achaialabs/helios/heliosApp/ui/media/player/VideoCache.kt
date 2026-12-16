package ai.achaialabs.helios.heliosApp.ui.media.player

import ai.achaialabs.helios.heliosApp.data.cache.CachePolicy
import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/**
 * App-wide video disk cache (ExoPlayer SimpleCache).
 *
 * Every player reads through it, so a video downloads once: replays, swiping back
 * and offline viewing of watched videos come from disk. LRU eviction keeps it
 * under [CachePolicy.VIDEO_DISK_CACHE_BYTES]. SimpleCache allows one instance per folder,
 * hence the singleton.
 */
@OptIn(UnstableApi::class)
internal object VideoCache {

    @Volatile
    private var cache: SimpleCache? = null

    private fun cache(context: Context): SimpleCache =
        cache ?: synchronized(this) {
            cache ?: SimpleCache(
                File(context.applicationContext.cacheDir, "video_cache"),
                LeastRecentlyUsedCacheEvictor(CachePolicy.VIDEO_DISK_CACHE_BYTES),
                StandaloneDatabaseProvider(context.applicationContext)
            ).also { cache = it }
        }

    fun dataSourceFactory(context: Context): CacheDataSource.Factory {
        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)

        return CacheDataSource.Factory()
            .setCache(cache(context))
            .setUpstreamDataSourceFactory(DefaultDataSource.Factory(context, http))
            // A broken cache file falls back to the network instead of failing playback.
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    /**
     * Downloads the first [bytes] of [url] into the cache (blocking; call off the main thread).
     * Returns a handle to cancel it.
     */
    fun preloadWriter(context: Context, url: String, bytes: Long): CacheWriter {
        val dataSpec = DataSpec.Builder()
            .setUri(Uri.parse(url))
            .setPosition(0)
            .setLength(bytes)
            .build()
        return CacheWriter(
            dataSourceFactory(context).createDataSource(),
            dataSpec,
            null,
            null
        )
    }
}
