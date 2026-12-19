package ai.achaialabs.helios.heliosApp.domain.model

/**
 * A set of related prompts shown on one prompt: the slides of a carousel, or small variants
 * of one design (a different colour, angle, format...). It is not a separate prompt or a
 * category: the set lives on the prompt, and the prompt's own text and media are item 1.
 *
 * Comes from the `prompt_set` JSON column of the backend `prompts` table.
 */
data class PromptSet(
    val type: PromptSetType,
    /** Optional heading, e.g. "7-slide Instagram carousel". */
    val title: String? = null,
    /** Label of item 1 (the prompt itself), e.g. "Cover". */
    val mainLabel: String? = null,
    /** Items 2..n, in order. */
    val items: List<PromptSetItem>
)

enum class PromptSetType {
    /** Slides meant to be made and posted together, in order. */
    CAROUSEL,

    /** Alternatives of one design; the user picks one. */
    VARIANTS
}

data class PromptSetItem(
    val id: String,
    val label: String?,
    val promptText: String,
    val description: String? = null,
    /** Null: the item reuses the prompt's own media. */
    val media: FeedMedia? = null
)

/** One entry of the picker. Index 0 is always the prompt itself. */
data class PromptVariant(
    val index: Int,
    val id: String,
    val label: String,
    val promptText: String,
    val description: String?,
    val media: FeedMedia
)

/** The prompt itself first, then its set items; a single entry when there is no set. */
fun Prompt.variants(): List<PromptVariant> {
    val set = promptSet
    val noun = if (set?.type == PromptSetType.CAROUSEL) "Slide" else "Variant"
    val main = PromptVariant(
        index = 0,
        id = id,
        label = set?.mainLabel?.takeIf { it.isNotBlank() }
            ?: if (set?.type == PromptSetType.CAROUSEL) "Slide 1" else "Original",
        promptText = content.promptText,
        description = content.description,
        media = media
    )
    if (set == null || set.items.isEmpty()) return listOf(main)
    return listOf(main) + set.items.mapIndexed { i, item ->
        PromptVariant(
            index = i + 1,
            id = item.id,
            label = item.label?.takeIf { it.isNotBlank() } ?: "$noun ${i + 2}",
            promptText = item.promptText,
            description = item.description ?: content.description,
            media = item.media ?: media
        )
    }
}

/** This prompt as it looks with [variant] picked: same prompt, different text and media. */
fun Prompt.withVariant(variant: PromptVariant): Prompt =
    if (variant.index == 0) this
    else copy(
        content = content.copy(promptText = variant.promptText, description = variant.description),
        media = variant.media
    )

val Prompt.isCarousel: Boolean get() = promptSet?.type == PromptSetType.CAROUSEL && promptSet.items.isNotEmpty()
