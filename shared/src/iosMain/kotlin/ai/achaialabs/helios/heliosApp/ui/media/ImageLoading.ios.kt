package ai.achaialabs.helios.heliosApp.ui.media

import coil3.ComponentRegistry
import coil3.PlatformContext
import okio.FileSystem
import okio.Path

actual fun imageDiskCacheDirectory(context: PlatformContext): Path =
    FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "image_cache"

actual fun ComponentRegistry.Builder.addPlatformImageComponents() = Unit
