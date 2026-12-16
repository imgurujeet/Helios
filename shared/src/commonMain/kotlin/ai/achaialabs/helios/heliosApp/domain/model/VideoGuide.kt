package ai.achaialabs.helios.heliosApp.domain.model

/**
 * Step-by-step guide shown behind the "Instructions" button of a video prompt.
 *
 * Comes from the `video_guide` JSON column of the backend `prompts` table.
 * Every field is optional so partially filled guides from the admin panel still render.
 */
data class VideoGuide(
    val summary: String? = null,
    val difficulty: String? = null,
    val estimatedMinutes: Int? = null,
    val bestToolId: String? = null,
    val bestToolReason: String? = null,
    val tools: List<GuideTool> = emptyList(),
    val steps: List<GuideStep> = emptyList(),
    val tips: List<String> = emptyList()
)

data class GuideTool(
    /** Matches `tool.id` (the Android package used to open the app), when the tool exists there. */
    val toolId: String?,
    val name: String,
    val reason: String? = null,
    val url: String? = null
)

data class GuideStep(
    val title: String,
    val description: String,
    val toolId: String? = null
)
