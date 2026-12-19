package ai.achaialabs.helios.personalai.engine

import ai.achaialabs.helios.personalai.model.ContextCategory
import ai.achaialabs.helios.personalai.model.ContextItem
import ai.achaialabs.helios.personalai.model.EngineKind
import ai.achaialabs.helios.personalai.model.PersonalizationRequest
import ai.achaialabs.helios.personalai.model.PersonalizedPrompt
import ai.achaialabs.helios.personalai.model.TaskIntent

/**
 * A way of turning a request + approved context into a ready-to-use prompt.
 * New providers (another on-device runtime, another cloud model) only need
 * to implement this and be registered in [PersonalAiEngineRouter].
 */
interface PersonalizationEngine {
    val kind: EngineKind

    /** True when this engine can run right now (model installed, network reachable, ...). */
    suspend fun isAvailable(): Boolean

    suspend fun personalize(
        request: PersonalizationRequest,
        analysis: RequestAnalysis,
        context: List<ContextItem>
    ): PersonalizedPrompt
}

/** Builds the user-facing "I've personalised your request using ..." line. */
object Explanations {
    fun forContext(used: List<ContextItem>): String {
        if (used.isEmpty()) {
            return "I've optimised your request. Add details in My Context and I'll personalise it for you next time."
        }
        val parts = used.map { it.category }.distinct().map { it.singular }
        val joined = when (parts.size) {
            1 -> parts[0]
            2 -> "${parts[0]} and ${parts[1]}"
            else -> parts.dropLast(1).joinToString(", ") + " and " + parts.last()
        }
        return "I've personalised your request using your $joined."
    }
}

/**
 * Fully offline engine: no model, no network. Turns the request and the user's
 * context into a well-structured prompt with role, context, task, format and
 * constraints. Always available, so it is also the safety net for other engines.
 */
class LocalRulesEngine : PersonalizationEngine {
    override val kind = EngineKind.LOCAL_RULES

    override suspend fun isAvailable() = true

    override suspend fun personalize(
        request: PersonalizationRequest,
        analysis: RequestAnalysis,
        context: List<ContextItem>
    ): PersonalizedPrompt = PersonalizedPrompt(
        prompt = PromptComposer.compose(request, analysis, context),
        explanation = Explanations.forContext(context),
        usedContext = context,
        engine = kind,
        intent = analysis.intent
    )
}

/** Deterministic prompt builder shared by the rules engine and as a draft for model engines. */
object PromptComposer {

    fun compose(
        request: PersonalizationRequest,
        analysis: RequestAnalysis,
        context: List<ContextItem>
    ): String =
        if (!request.basePrompt.isNullOrBlank()) adaptLibraryPrompt(request, analysis, context)
        else composeFromRequest(request, analysis, context)

    /**
     * Library prompts are already complete image/video/text prompts. Keep them
     * intact (text slots are filled before this), and only add the personal
     * details that actually change the result, instead of wrapping them in a brief.
     */
    private fun adaptLibraryPrompt(
        request: PersonalizationRequest,
        analysis: RequestAnalysis,
        context: List<ContextItem>
    ): String = buildString {
        append(request.basePrompt!!.trim())

        val extra = request.task.trim()
            .takeUnless { it.isBlank() || it.startsWith("Make \"") || it.equals(DEFAULT_ADAPT_TASK, ignoreCase = true) }
        val byCategory = context.groupBy { it.category }
        val visual = analysis.intent == TaskIntent.IMAGE || analysis.intent == TaskIntent.VIDEO

        val additions = mutableListOf<String>()
        extra?.let { additions += it.removeSuffix(".") }
        if (visual) {
            byCategory[ContextCategory.BUSINESS]?.firstOrNull { !SlotKind.BRAND.matchesLabel(it.label) }?.let {
                additions += "Make it fit my business: ${it.value}"
            }
            byCategory[ContextCategory.PREFERENCES]?.let { prefs ->
                additions += "Style preferences: ${prefs.joinToString("; ") { it.value }}"
            }
        } else {
            byCategory[ContextCategory.WRITING_STYLE]?.let { t -> additions += "Tone: ${t.joinToString("; ") { it.value }}" }
            byCategory[ContextCategory.AUDIENCE]?.let { a -> additions += "Audience: ${a.joinToString("; ") { it.value }}" }
        }
        if (request.variation > 0) {
            additions += VARIATIONS[(request.variation - 1) % VARIATIONS.size]
        }
        if (additions.isNotEmpty()) {
            appendLine()
            appendLine()
            append(additions.joinToString(". ", postfix = "."))
        }
    }.trim()

    /**
     * Turns a request into a natural, ready-to-paste prompt written as the user:
     * the task, a few relevant facts about them, and what a great answer needs.
     */
    private fun composeFromRequest(
        request: PersonalizationRequest,
        analysis: RequestAnalysis,
        context: List<ContextItem>
    ): String {
        val ctx = context.groupBy { it.category }
        val parts = mutableListOf<String>()
        parts += taskSentence(request.task.ifBlank { request.baseTitle ?: "" }, analysis.intent)
        aboutMe(ctx, analysis.intent)?.let { parts += it }
        parts += requirements(analysis, request.task)
        if (request.variation > 0) {
            parts += if (analysis.intent == TaskIntent.IMAGE) VARIATIONS[(request.variation - 1) % VARIATIONS.size] + "."
            else "Take a fresh angle that's different from the obvious version."
        }
        return parts.filter { it.isNotBlank() }.joinToString("\n\n")
    }

    const val DEFAULT_ADAPT_TASK = "Make this prompt mine"

    private val VARIATIONS = listOf(
        "Try a fresh variation with a different mood and composition",
        "Give it a bolder, more striking look",
        "Make it softer and more minimal",
        "Try a different setting and colour palette"
    )

    private val imageLead = Regex(
        "^(?:please\\s+)?(?:can you\\s+)?(?:create|make|generate|design|write|give me|i want|i need)\\s+(?:me\\s+)?" +
            "(?:an?\\s+)?(?:image\\s+prompt|prompt)\\s+(?:for|of)\\s+|^(?:an?\\s+)?(?:image|picture|photo)\\s+of\\s+",
        RegexOption.IGNORE_CASE
    )
    private val verbs = setOf(
        "write", "create", "make", "draft", "plan", "help", "explain", "generate", "design", "give", "suggest",
        "prepare", "build", "summarize", "summarise", "reply", "compose", "list", "find", "turn", "rewrite", "improve"
    )

    private fun taskSentence(task: String, intent: TaskIntent): String {
        var t = task.trim().trimEnd('.', '!')
        if (t.isEmpty()) return ""
        if (intent == TaskIntent.IMAGE) {
            t = imageLead.replace(t, "")
                .replace(Regex("\\bmy name\\b", RegexOption.IGNORE_CASE), "the name")
                .replace(Regex("\\bmy brand\\b", RegexOption.IGNORE_CASE), "the brand")
        } else if (t.substringBefore(' ').lowercase() !in verbs) {
            // "birthday wish for my bestie" -> "Write a birthday wish for my bestie."
            val first = t.substringBefore(' ').lowercase()
            val lower = t.replaceFirstChar { it.lowercase() }
            val article = if (first in determiners || first.endsWith("s")) "" else if (first.first() in "aeiou") "an " else "a "
            t = (if (isWrittenPiece(t) || intent in writtenIntents) "Write " else "Create ") + article + lower
        }
        return t.replaceFirstChar { it.uppercase() } + "."
    }

    /** A few first-person facts, only the ones that help this kind of task. */
    private fun aboutMe(ctx: Map<ContextCategory, List<ContextItem>>, intent: TaskIntent): String? {
        fun v(c: ContextCategory) = ctx[c]?.joinToString(", ") { it.value }
        val visual = intent == TaskIntent.IMAGE || intent == TaskIntent.VIDEO
        val lines = buildList {
            v(ContextCategory.BUSINESS)?.let { add("I run $it.") }
            v(ContextCategory.PROFESSION)?.let { if (!visual) add("I work as $it.") }
            v(ContextCategory.AUDIENCE)?.let { if (!visual) add("My audience is $it.") }
            v(ContextCategory.WRITING_STYLE)?.let { if (!visual) add("Use a $it tone.") }
            v(ContextCategory.PROJECTS)?.let { if (!visual) add("I'm working on $it.") }
            v(ContextCategory.GOALS)?.let { if (!visual) add("My goal: $it.") }
            v(ContextCategory.PREFERENCES)?.let { add("I prefer $it.") }
        }
        return lines.takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    private val determiners = setOf("a", "an", "the", "my", "our", "some", "this", "that", "your", "his", "her", "their")
    private val writtenIntents = setOf(TaskIntent.WRITING, TaskIntent.EMAIL, TaskIntent.SOCIAL_POST, TaskIntent.MARKETING, TaskIntent.CAREER)
    private val writtenWords = listOf(
        "wish", "message", "caption", "quote", "poem", "note", "toast", "speech", "bio", "letter", "text",
        "greeting", "post", "story", "reply", "status", "shayari", "lines", "joke", "card"
    )
    private val occasionWords = listOf(
        "birthday", "bday", "anniversary", "wish", "congrat", "thank", "wedding", "christmas", "new year",
        "diwali", "eid", "holi", "valentine", "farewell", "get well", "greeting", "festival"
    )

    private fun isWrittenPiece(task: String): Boolean {
        val l = task.lowercase()
        return writtenWords.any { Regex("\\b$it").containsMatchIn(l) }
    }

    private fun requirements(analysis: RequestAnalysis, task: String = ""): String {
        val on = analysis.platform?.let { " for $it" } ?: ""
        val l = task.lowercase()
        // Wishes and personal messages: warm, personal, a few options to pick from.
        if (analysis.intent != TaskIntent.IMAGE && analysis.intent != TaskIntent.VIDEO &&
            occasionWords.any { it in l }
        ) {
            return "Make it warm, personal and natural, like it's really from me, not a greeting card. " +
                "Add a light touch of humour where it fits and an emoji or two. " +
                "Give me 3 options: one heartfelt, one funny, and one short enough to send as a text."
        }
        return when (analysis.intent) {
            TaskIntent.SOCIAL_POST -> "Start with a hook that stops the scroll, keep it short and easy to skim, and end with a " +
                "clear call to action. Add 5–10 relevant hashtags$on and suggest one image or video idea to go with it."
            TaskIntent.MARKETING -> "Lead with the main benefit and any offer or deadline, keep it tight and persuasive, " +
                "and finish with a clear call to action. Give me 3 versions to choose from."
            TaskIntent.EMAIL -> "Keep it clear, warm and professional: a subject line, the main point in the first lines " +
                "and a polite closing, in under 150 words."
            TaskIntent.IMAGE -> "Make it a high-quality, detailed image: professional lighting, sharp focus, rich colours " +
                "and a clean, balanced composition, ultra-detailed, 4K."
            TaskIntent.VIDEO -> "Give me a short script$on: a hook in the first 3 seconds, scene-by-scene visuals, " +
                "on-screen text and a call to action at the end, in under 45 seconds."
            TaskIntent.WRITING -> "Make it engaging and easy to read, with a clear structure and natural flow. Skip filler and clichés."
            TaskIntent.CAREER -> "Keep it specific and results-focused, with strong action verbs and measurable achievements. " +
                "Confident, but genuine."
            TaskIntent.PRESENTATION -> "Give me a slide-by-slide outline with a title and 3–4 key points per slide, " +
                "a strong opening and a memorable close."
            TaskIntent.CODE -> "Explain the approach briefly, give clean, well-commented code and point out edge cases."
            TaskIntent.PLANNING -> "Give me a clear step-by-step plan with timings, priorities and anything I might forget."
            TaskIntent.GENERAL -> if (isWrittenPiece(task))
                "Make it engaging and natural, in my own voice. Give me 3 options in different styles so I can pick one."
            else "Be specific and practical, with clear steps or examples. If something important is missing, ask me one short question first."
        }
    }
}
