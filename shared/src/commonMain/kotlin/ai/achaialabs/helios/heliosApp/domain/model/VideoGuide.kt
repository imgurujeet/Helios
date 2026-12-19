package ai.achaialabs.helios.heliosApp.domain.model

/**
 * Step-by-step guide shown behind the "Instructions" button of a video prompt.
 *
 * Comes from the `video_guide` JSON column of the backend `prompts` table.
 * Every field is optional so partially filled guides from the admin panel still render.
 */
data class VideoGuide(
    /** [GuideMode.PROMPT] shows just the prompt (no steps); [GuideMode.STEPS] the step list. */
    val mode: GuideMode = GuideMode.STEPS,
    val summary: String? = null,
    val difficulty: String? = null,
    val estimatedMinutes: Int? = null,
    val bestToolId: String? = null,
    val bestToolReason: String? = null,
    val tools: List<GuideTool> = emptyList(),
    val steps: List<GuideStep> = emptyList(),
    val tips: List<String> = emptyList()
) {
    /** True when the prompts live inside the steps, so there is no single video-wide prompt. */
    val hasStepPrompts: Boolean get() = steps.any { !it.prompt.isNullOrBlank() }
}

enum class GuideMode { STEPS, PROMPT }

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
    val toolId: String? = null,
    /** The prompt to paste in this step, if any. Locked like the main prompt. */
    val prompt: String? = null
)
