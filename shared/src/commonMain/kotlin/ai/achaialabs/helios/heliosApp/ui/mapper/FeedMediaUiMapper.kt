package ai.achaialabs.helios.heliosApp.ui.mapper

import ai.achaialabs.helios.heliosApp.domain.model.FeedMedia
import ai.achaialabs.helios.heliosApp.ui.model.FeedMediaUi

fun FeedMedia.toUi(): FeedMediaUi {

    return when(this) {

        is FeedMedia.Image -> {

            FeedMediaUi.Image(
                imageUrl = imageUrl,
                aspectRatio = aspectRatio
            )
        }

        is FeedMedia.Video -> {

            FeedMediaUi.Video(
                videoUrl = videoUrl,
                thumbnailUrl = thumbnailUrl,
                durationText = durationMs?.let(::formatDuration),
                aspectRatio = aspectRatio
            )
        }
    }
}

/** 15000 -> "0:15", 754000 -> "12:34". */
internal fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
