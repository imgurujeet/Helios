package ai.achaialabs.helios.personalai.engine

import ai.achaialabs.helios.personalai.model.ContextCategory
import ai.achaialabs.helios.personalai.model.ContextCategory.*
import ai.achaialabs.helios.personalai.model.ContextItem
import ai.achaialabs.helios.personalai.model.TaskIntent

/** What Helios understood from the user's request. */
data class RequestAnalysis(
    val intent: TaskIntent,
    val platform: String?,
    val keywords: Set<String>,
    /** Context categories that matter for this intent, most important first. */
    val relevantCategories: List<ContextCategory>
)

/** Lightweight, fully offline understanding of a request. */
object RequestAnalyzer {

    private val intentKeywords: List<Pair<TaskIntent, List<String>>> = listOf(
        TaskIntent.SOCIAL_POST to listOf(
            "instagram", "post", "caption", "reel", "tweet", "linkedin", "facebook",
            "tiktok", "thread", "story", "hashtag", "social"
        ),
        TaskIntent.EMAIL to listOf("email", "mail", "newsletter", "reply", "follow up", "follow-up", "outreach"),
        TaskIntent.IMAGE to listOf(
            "image", "photo", "picture", "logo", "poster", "illustration", "portrait",
            "wallpaper", "thumbnail", "banner", "design", "art"
        ),
        TaskIntent.VIDEO to listOf("video", "script", "youtube", "shorts", "animation", "clip"),
        TaskIntent.MARKETING to listOf(
            "ad", "ads", "advert", "campaign", "sale", "offer", "launch", "promo",
            "promotion", "landing page", "slogan", "tagline", "product description"
        ),
        TaskIntent.CAREER to listOf("resume", "cv", "cover letter", "interview", "job", "portfolio", "bio"),
        TaskIntent.PRESENTATION to listOf("presentation", "slides", "deck", "pitch", "keynote"),
        TaskIntent.CODE to listOf("code", "app", "function", "bug", "api", "script in", "kotlin", "python", "sql"),
        TaskIntent.PLANNING to listOf("plan", "schedule", "itinerary", "routine", "roadmap", "strategy", "checklist"),
        TaskIntent.WRITING to listOf("blog", "article", "essay", "story", "write", "speech", "summary", "description")
    )

    private val platforms = listOf(
        "Instagram", "LinkedIn", "Facebook", "TikTok", "YouTube", "X", "Twitter",
        "WhatsApp", "Pinterest", "Threads", "Reddit"
    )

    private val categoriesByIntent: Map<TaskIntent, List<ContextCategory>> = mapOf(
        TaskIntent.SOCIAL_POST to listOf(BUSINESS, AUDIENCE, WRITING_STYLE, PROJECTS, INTERESTS, PREFERENCES),
        TaskIntent.MARKETING to listOf(BUSINESS, AUDIENCE, WRITING_STYLE, GOALS, PREFERENCES),
        TaskIntent.EMAIL to listOf(PROFESSION, BUSINESS, WRITING_STYLE, PROJECTS, PERSONAL),
        TaskIntent.IMAGE to listOf(BUSINESS, PREFERENCES, INTERESTS, AUDIENCE),
        TaskIntent.VIDEO to listOf(BUSINESS, AUDIENCE, WRITING_STYLE, INTERESTS, PREFERENCES),
        TaskIntent.WRITING to listOf(WRITING_STYLE, INTERESTS, PROFESSION, AUDIENCE, PREFERENCES),
        TaskIntent.CAREER to listOf(PROFESSION, PROJECTS, GOALS, PERSONAL, WRITING_STYLE),
        TaskIntent.PRESENTATION to listOf(BUSINESS, PROJECTS, PROFESSION, AUDIENCE, GOALS),
        TaskIntent.CODE to listOf(PROFESSION, PROJECTS, PREFERENCES),
        TaskIntent.PLANNING to listOf(GOALS, PROJECTS, PREFERENCES, PERSONAL, PROFESSION),
        TaskIntent.GENERAL to listOf(PROFESSION, BUSINESS, PREFERENCES, WRITING_STYLE, INTERESTS, GOALS)
    )

    fun analyze(task: String, basePrompt: String? = null): RequestAnalysis {
        val text = (task + " " + (basePrompt ?: "")).lowercase()
        val words = tokenize(text)

        val intent = intentKeywords
            .map { (intent, keys) -> intent to keys.sumOf { key -> scoreKeyword(text, words, key) } }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first ?: TaskIntent.GENERAL

        val platform = platforms.firstOrNull { name ->
            val needle = name.lowercase()
            if (needle.length <= 2) words.contains(needle) else text.contains(needle)
        }?.let { if (it == "Twitter") "X" else it }

        return RequestAnalysis(
            intent = intent,
            platform = platform,
            keywords = words.filter { it.length >= 4 && it !in StopWords.all }.toSet(),
            relevantCategories = categoriesByIntent.getValue(intent)
        )
    }

    private fun scoreKeyword(text: String, words: Set<String>, key: String): Int =
        if (key.contains(' ')) {
            if (text.contains(key)) 3 else 0
        } else if (words.contains(key)) 2 else 0

    fun tokenize(text: String): Set<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9+#]+"))
            .filter { it.isNotBlank() }
            .toSet()
}

/** Picks the approved context that is relevant to a request. */
object ContextRetriever {

    fun retrieve(
        analysis: RequestAnalysis,
        items: List<ContextItem>,
        disabledCategories: Set<ContextCategory>,
        limit: Int = 8
    ): List<ContextItem> {
        val usable = items.filter { it.isUsable && it.category !in disabledCategories }
        if (usable.isEmpty()) return emptyList()

        return usable
            .map { item -> item to score(item, analysis) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    private fun score(item: ContextItem, analysis: RequestAnalysis): Int {
        val rank = analysis.relevantCategories.indexOf(item.category)
        var score = if (rank >= 0) 10 - rank else 0
        val itemWords = RequestAnalyzer.tokenize(item.label + " " + item.value)
        score += 4 * itemWords.count { it in analysis.keywords }
        // Tone and core identity are almost always useful, even for GENERAL tasks.
        if (item.category == WRITING_STYLE || item.category == PROFESSION) score += 1
        return score
    }
}

internal object StopWords {
    val all = setOf(
        "this", "that", "with", "from", "your", "have", "will", "about", "want", "would",
        "like", "make", "create", "write", "please", "need", "some", "into", "they", "them",
        "their", "there", "what", "when", "where", "which", "while", "for", "and", "the",
        "help", "could", "should", "also", "just", "more", "very", "than", "then", "were",
        "been", "being", "only", "over", "such", "each", "other", "these", "those", "here",
        "today", "using", "used", "best", "good", "great", "really", "thanks", "hello"
    )
}
