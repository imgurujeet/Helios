package ai.achaialabs.helios.heliosApp.ui.media.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

// iOS playback is not implemented yet (it was an empty stub before); signatures kept in sync.
@Composable
actual fun PlatformVideoPlayer(
    url: String,
    modifier: Modifier,
    autoPlay: Boolean,
    isPreview: Boolean,
    onReady: () -> Unit,
    fillMode: VideoFillMode,
    muted: Boolean,
    onProgress: ((Float) -> Unit)?,
    onBuffering: ((Boolean) -> Unit)?
) {
}

@Composable
actual fun rememberVideoPreloader(): VideoPreloader = remember {
    object : VideoPreloader {
        override fun preload(url: String) = Unit
    }
}
