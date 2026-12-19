package ai.achaialabs.helios.personalai.ui

import ai.achaialabs.helios.personalai.library.LibraryPrompt
import ai.achaialabs.helios.personalai.model.ContextCategory
import ai.achaialabs.helios.personalai.model.ContextItem
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/**
 * A starter idea on the Personal AI home screen.
 *
 * @param request     what goes in the chat box when there's no matching library prompt.
 * @param queries     library searches, tried in order, for a real prompt to start from
 *                    (null for text ideas like a birthday wish, which have no picture).
 * @param mustMatch   at least one of these words must appear in the library prompt's
 *                    title, category or text, so a "couple" idea never shows a solo portrait.
 */
data class Idea(
    val key: String,
    val emoji: String,
    val title: String,
    val request: String,
    val tint: Long,
    val queries: List<String> = emptyList(),
    val mustMatch: List<String> = emptyList(),
    /** Shown first when the user's context has one of these. */
    val boostFor: Set<ContextCategory> = emptySet()
)

/** An idea plus the library prompt found for it, if any. */
data class IdeaCardModel(val idea: Idea, val prompt: LibraryPrompt?)

internal object Ideas {

    private val evergreen = listOf(
        Idea("couple", "\uD83D\uDC9E", "A couple photo for your crush",
            "Create an image prompt for a dreamy, romantic couple photo of me and my crush at golden hour, soft and cinematic.",
            0xFFFF7A9A, queries = listOf("couple", "romantic"), mustMatch = listOf("couple", "romantic", "love", "partner")),
        Idea("portrait", "\uD83C\uDFAC", "A cinematic portrait of you",
            "Create an image prompt for a cinematic portrait of me with moody light and film colours.",
            0xFF8C7CFF, queries = listOf("cinematic portrait", "portrait"), mustMatch = listOf("cinematic", "portrait")),
        Idea("retro", "\uD83D\uDCFC", "Your retro 90s look",
            "Create an image prompt for a retro 90s style photo of me with vintage film grain.",
            0xFFFFA24C, queries = listOf("retro", "vintage"), mustMatch = listOf("retro", "vintage", "90s", "film")),
        Idea("anime", "\u2728", "You as an anime hero",
            "Create an image prompt that turns me into an anime character with a vibrant background.",
            0xFF4FC3F7, queries = listOf("anime", "cartoon"), mustMatch = listOf("anime", "cartoon", "illustration", "3d")),
        Idea("birthday", "\uD83C\uDF82", "Birthday wish for your bestie",
            "Write a heartfelt and funny birthday message for my best friend that will make them laugh and feel loved.",
            0xFFFFB547),
        Idea("caption", "\uD83D\uDE80", "Insta caption that pops",
            "Write a catchy Instagram caption for my latest photo with a hook and a few hashtags.",
            0xFFFF5C8A, boostFor = setOf(ContextCategory.BUSINESS, ContextCategory.AUDIENCE)),
        Idea("linkedin", "\uD83D\uDCBC", "LinkedIn post about your win",
            "Write a LinkedIn post about my latest project and what I learned.",
            0xFF4CAF50, boostFor = setOf(ContextCategory.PROFESSION, ContextCategory.PROJECTS)),
        Idea("sale", "\uD83D\uDECD\uFE0F", "A post for your business",
            "Create an Instagram post announcing a special offer for my business.",
            0xFF26A69A, boostFor = setOf(ContextCategory.BUSINESS))
    )

    /** Ideas for the time of year; month is 1..12. */
    private fun seasonal(month: Int): List<Idea> = when (month) {
        12, 1 -> listOf(
            Idea("christmas", "\uD83C\uDF84", "A cosy Christmas photo of you",
                "Create an image prompt for a cosy Christmas photo of me with warm fairy lights and snow outside.",
                0xFFE53935, queries = listOf("christmas", "winter"), mustMatch = listOf("christmas", "xmas", "santa", "snow")),
            Idea("newyear", "\uD83C\uDF86", "New Year wishes that stand out",
                "Write a warm, original New Year wish I can send to friends and family.",
                0xFFFFD54F)
        )
        2 -> listOf(
            Idea("valentine", "\uD83C\uDF39", "A Valentine's photo together",
                "Create an image prompt for a romantic Valentine's Day photo of me and my partner.",
                0xFFFF4D6D, queries = listOf("valentine", "couple"), mustMatch = listOf("valentine", "couple", "romantic", "love"))
        )
        10, 11 -> listOf(
            Idea("diwali", "\uD83E\uDE94", "A festive Diwali portrait",
                "Create an image prompt for a festive Diwali portrait of me with glowing diyas and fireworks.",
                0xFFFF7A59, queries = listOf("diwali", "festival"), mustMatch = listOf("diwali", "festival", "festive", "diya"))
        )
        else -> emptyList()
    }

    /** Seasonal first, then ideas that fit the user's context, then the rest. */
    fun forNow(context: List<ContextItem>): List<Idea> {
        val month = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).month.ordinal + 1
        val have = context.map { it.category }.toSet()
        val (boosted, rest) = evergreen.partition { it.boostFor.any { c -> c in have } }
        return seasonal(month) + boosted + rest
    }

    /** Best library prompt for [idea]: relevant, with a picture, free ones first. */
    fun pick(idea: Idea, candidates: List<LibraryPrompt>): LibraryPrompt? =
        candidates
            // Title or category must say it: a word buried in a long prompt isn't enough.
            .filter { it.imageUrl != null && relevantTitle(it, idea.mustMatch) }
            .sortedBy { it.isPremium }
            .firstOrNull()

    private fun relevantTitle(p: LibraryPrompt, words: List<String>): Boolean {
        if (words.isEmpty()) return true
        val text = "${p.title} ${p.category.orEmpty()}".lowercase()
        return words.any { it in text }
    }

    fun relevant(p: LibraryPrompt, words: List<String>): Boolean {
        if (words.isEmpty()) return true
        val text = "${p.title} ${p.category.orEmpty()} ${p.prompt}".lowercase()
        return words.any { it in text }
    }
}
