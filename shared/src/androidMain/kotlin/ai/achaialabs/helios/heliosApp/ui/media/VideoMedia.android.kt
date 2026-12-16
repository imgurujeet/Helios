package ai.achaialabs.helios.heliosApp.ui.media

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import ai.achaialabs.helios.heliosApp.ui.components.ShimmerAsyncImage
import coil3.request.ImageRequest
import coil3.video.videoFrameMillis

/**
 * Frame grab for videos without a thumbnail. Uses the app-wide image loader (which has the
 * video-frame decoder), so frames land in the shared, size-capped image cache instead of a
 * new loader per card.
 */
@Composable
actual fun VideoThumbnail(
    videoUrl: String,
    modifier: Modifier
) {
    val context = LocalContext.current

    ShimmerAsyncImage(
        model = ImageRequest.Builder(context)
            .data(videoUrl)
            .videoFrameMillis(1000)
            .build(),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Crop
    )
}
