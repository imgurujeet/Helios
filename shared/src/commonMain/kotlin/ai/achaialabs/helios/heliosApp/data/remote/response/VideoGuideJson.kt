package ai.achaialabs.helios.heliosApp.data.remote.response

import ai.achaialabs.helios.heliosApp.domain.model.GuideMode
import ai.achaialabs.helios.heliosApp.domain.model.GuideStep
import ai.achaialabs.helios.heliosApp.domain.model.GuideTool
import ai.achaialabs.helios.heliosApp.domain.model.VideoGuide
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull

/**
 * Shape of the `prompts.video_guide` jsonb column (see docs/VIDEO_PROMPTS_BACKEND_PROMPT.md).
 * Stored raw in Room and parsed when read, so new optional fields never need a DB migration.
 */
@Serializable
internal data class VideoGuideJson(
    val mode: String? = null,
    val summary: String? = null,
    val difficulty: String? = null,
    @SerialName("estimated_minutes") val estimatedMinutes: Int? = null,
    @SerialName("best_tool_id") val bestToolId: String? = null,
    @SerialName("best_tool_reason") val bestToolReason: String? = null,
    val tools: List<GuideToolJson> = emptyList(),
    val steps: List<GuideStepJson> = emptyList(),
    val tips: List<String> = emptyList()
)

@Serializable
internal data class GuideToolJson(
    @SerialName("tool_id") val toolId: String? = null,
    val name: String = "",
    val reason: String? = null,
    val url: String? = null
)

@Serializable
internal data class GuideStepJson(
    val title: String = "",
    val description: String = "",
    @SerialName("tool_id") val toolId: String? = null,
    val prompt: String? = null
)

private val guideJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

/** The jsonb value as a string for Room, or null when the backend sent nothing. */
internal fun JsonElement?.toVideoGuideRaw(): String? =
    this?.takeUnless { it is JsonNull }?.toString()

/** Parses the cached raw JSON. Bad or empty data returns null instead of crashing the feed. */
internal fun parseVideoGuide(raw: String?): VideoGuide? {
    if (raw.isNullOrBlank()) return null
    val json = runCatching { guideJson.decodeFromString<VideoGuideJson>(raw) }.getOrNull() ?: return null

    val guide = VideoGuide(
        mode = if (json.mode.equals("prompt", ignoreCase = true)) GuideMode.PROMPT else GuideMode.STEPS,
        summary = json.summary?.takeIf { it.isNotBlank() },
        difficulty = json.difficulty?.takeIf { it.isNotBlank() },
        estimatedMinutes = json.estimatedMinutes?.takeIf { it > 0 },
        bestToolId = json.bestToolId?.takeIf { it.isNotBlank() },
        bestToolReason = json.bestToolReason?.takeIf { it.isNotBlank() },
        tools = json.tools
            .filter { it.name.isNotBlank() || !it.toolId.isNullOrBlank() }
            .map { GuideTool(it.toolId?.takeIf { id -> id.isNotBlank() }, it.name, it.reason, it.url) },
        steps = json.steps
            .filter { it.title.isNotBlank() || it.description.isNotBlank() || !it.prompt.isNullOrBlank() }
            .map {
                GuideStep(
                    title = it.title,
                    description = it.description,
                    toolId = it.toolId?.takeIf { id -> id.isNotBlank() },
                    prompt = it.prompt?.trim()?.takeIf { p -> p.isNotEmpty() }
                )
            },
        tips = json.tips.filter { it.isNotBlank() }
    )

    val isEmpty = guide.mode == GuideMode.STEPS && guide.summary == null && guide.steps.isEmpty() &&
        guide.tools.isEmpty() && guide.tips.isEmpty() && guide.bestToolId == null
    return guide.takeUnless { isEmpty }
}
