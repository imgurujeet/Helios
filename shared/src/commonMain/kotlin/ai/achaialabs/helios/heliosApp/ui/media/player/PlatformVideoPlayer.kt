package ai.achaialabs.helios.heliosApp.ui.media.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** How the video fills its box. */
enum class VideoFillMode {
    /** Fill the box, cropping edges (cards, vertical reels). */
    Crop,

    /** Show the whole frame with bars (landscape videos in reels). */
    Fit
}

/**
 * Plays [url] through the app-wide video disk cache.
 *
 * @param autoPlay play while true, pause while false (tap-to-pause in reels).
 * @param isPreview muted 3-second loop used by feed cards.
 * @param muted sound off; defaults to [isPreview].
 * @param onProgress playback position 0..1, reported while playing (reels progress bar).
 * @param onBuffering true while the player waits for data.
 */
@Composable
expect fun PlatformVideoPlayer(
    url: String,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = false,
    isPreview: Boolean = false,
    onReady: () -> Unit = {},
    fillMode: VideoFillMode = VideoFillMode.Crop,
    muted: Boolean = isPreview,
    onProgress: ((Float) -> Unit)? = null,
    onBuffering: ((Boolean) -> Unit)? = null
)

/** Downloads the beginning of upcoming videos so they start instantly. */
interface VideoPreloader {
    fun preload(url: String)
}

@Composable
expect fun rememberVideoPreloader(): VideoPreloader
