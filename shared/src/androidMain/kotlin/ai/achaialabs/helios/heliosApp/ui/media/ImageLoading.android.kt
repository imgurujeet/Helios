package ai.achaialabs.helios.heliosApp.ui.media

import coil3.ComponentRegistry
import coil3.PlatformContext
import coil3.video.VideoFrameDecoder
import okio.Path
import okio.Path.Companion.toOkioPath

actual fun imageDiskCacheDirectory(context: PlatformContext): Path =
    context.cacheDir.resolve("image_cache").toOkioPath()

actual fun ComponentRegistry.Builder.addPlatformImageComponents() {
    // Lets AsyncImage show a frame of a video URL when a prompt has no thumbnail.
    add(VideoFrameDecoder.Factory())
}
