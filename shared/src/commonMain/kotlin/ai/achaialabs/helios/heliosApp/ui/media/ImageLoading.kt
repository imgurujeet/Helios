package ai.achaialabs.helios.heliosApp.ui.media

import ai.achaialabs.helios.heliosApp.data.cache.CachePolicy
import coil3.ComponentRegistry
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import okio.Path

/** Where Coil keeps downloaded images. A cache dir, so the OS may also clear it when low on space. */
expect fun imageDiskCacheDirectory(context: PlatformContext): Path

/** Platform-only decoders, e.g. video-frame thumbnails on Android. */
expect fun ComponentRegistry.Builder.addPlatformImageComponents()

/** The one app-wide image loader: bounded memory + disk caches (see [CachePolicy]). */
fun buildAppImageLoader(context: PlatformContext): ImageLoader =
    ImageLoader.Builder(context)
        .components {
            add(KtorNetworkFetcherFactory())
            addPlatformImageComponents()
        }
        .memoryCache {
            MemoryCache.Builder()
                .maxSizePercent(context, CachePolicy.IMAGE_MEMORY_CACHE_PERCENT)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(imageDiskCacheDirectory(context))
                .maxSizeBytes(CachePolicy.IMAGE_DISK_CACHE_BYTES)
                .build()
        }
        .crossfade(true)
        .build()
