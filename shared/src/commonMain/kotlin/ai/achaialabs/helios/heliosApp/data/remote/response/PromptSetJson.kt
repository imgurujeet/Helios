package ai.achaialabs.helios.heliosApp.data.remote.response

import ai.achaialabs.helios.heliosApp.domain.model.FeedMedia
import ai.achaialabs.helios.heliosApp.domain.model.PromptSet
import ai.achaialabs.helios.heliosApp.domain.model.PromptSetItem
import ai.achaialabs.helios.heliosApp.domain.model.PromptSetType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull

/**
 * Shape of the `prompts.prompt_set` jsonb column (see docs/PROMPT_SETS_ADMIN_PROMPT.md).
 * Stored raw in Room and parsed when read, so new optional fields never need a DB migration.
 */
@Serializable
internal data class PromptSetJson(
    val type: String? = null,
    val title: String? = null,
    @SerialName("main_label") val mainLabel: String? = null,
    val items: List<PromptSetItemJson> = emptyList()
)

@Serializable
internal data class PromptSetItemJson(
    val id: String? = null,
    val label: String? = null,
    @SerialName("prompt_text") val promptText: String = "",
    val description: String? = null,
    @SerialName("media_type") val mediaType: String? = null,
    @SerialName("media_url") val mediaUrl: String? = null,
    @SerialName("media_thumbnail_url") val mediaThumbnailUrl: String? = null,
    @SerialName("media_aspect_ratio") val mediaAspectRatio: Float? = null,
    @SerialName("media_duration_ms") val mediaDurationMs: Long? = null
)

private val setJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

/** Max items the app shows, so a bad row can't build a huge picker. */
private const val MAX_ITEMS = 20

/** The jsonb value as a string for Room, or null when the backend sent nothing. */
internal fun JsonElement?.toPromptSetRaw(): String? =
    this?.takeUnless { it is JsonNull }?.toString()

/** Parses the cached raw JSON. Bad or empty data returns null instead of crashing the feed. */
internal fun parsePromptSet(raw: String?, promptId: String): PromptSet? {
    if (raw.isNullOrBlank()) return null
    val json = runCatching { setJson.decodeFromString<PromptSetJson>(raw) }.getOrNull() ?: return null

    val items = json.items
        .filter { it.promptText.isNotBlank() }
        .take(MAX_ITEMS)
        .mapIndexed { i, item ->
            val id = item.id?.takeIf { it.isNotBlank() } ?: "$promptId-$i"
            PromptSetItem(
                id = id,
                label = item.label?.trim()?.takeIf { it.isNotEmpty() },
                promptText = item.promptText.trim(),
                description = item.description?.trim()?.takeIf { it.isNotEmpty() },
                media = item.toMedia(id)
            )
        }
    if (items.isEmpty()) return null

    return PromptSet(
        type = if (json.type.equals("carousel", ignoreCase = true)) PromptSetType.CAROUSEL else PromptSetType.VARIANTS,
        title = json.title?.trim()?.takeIf { it.isNotEmpty() },
        mainLabel = json.mainLabel?.trim()?.takeIf { it.isNotEmpty() },
        items = items
    )
}

private fun PromptSetItemJson.toMedia(id: String): FeedMedia? {
    val url = mediaUrl?.takeIf { it.isNotBlank() } ?: return null
    return if (mediaType.equals("video", ignoreCase = true)) {
        FeedMedia.Video(
            id = id,
            videoUrl = url,
            thumbnailUrl = mediaThumbnailUrl?.takeIf { it.isNotBlank() },
            durationMs = mediaDurationMs,
            aspectRatio = mediaAspectRatio
        )
    } else {
        FeedMedia.Image(id = id, imageUrl = url, aspectRatio = mediaAspectRatio)
    }
}
