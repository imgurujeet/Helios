package ai.achaialabs.helios.personalai.model

import kotlinx.serialization.Serializable

/** What a piece of personal context is about. Drives retrieval and the My Context grouping. */
enum class ContextCategory(val title: String, val singular: String, val short: String) {
    PROFESSION("Work & profession", "profession", "Work"),
    BUSINESS("Business", "business details", "Business"),
    AUDIENCE("Audience & customers", "audience", "Audience"),
    WRITING_STYLE("Tone & writing style", "preferred tone", "Tone"),
    INTERESTS("Interests", "interests", "Interests"),
    PROJECTS("Projects", "projects", "Projects"),
    GOALS("Goals", "goals", "Goals"),
    PREFERENCES("Preferences", "preferences", "Style"),
    PERSONAL("About me", "personal details", "You");
}

/** Where a context item came from. Every source except MANUAL needs explicit user permission. */
enum class ContextSource(val title: String) {
    MANUAL("Added by you"),
    GMAIL("Gmail"),
    CALENDAR("Google Calendar"),
    DRIVE("Google Drive"),
    DOCUMENT("Documents"),
    PHOTO("Photos");

    val isGoogle: Boolean get() = this == GMAIL || this == CALENDAR || this == DRIVE
}

/**
 * One fact Helios knows about the user, e.g. BUSINESS / "Business name" / "Nova Threads".
 *
 * - [pendingReview]: extracted from a source and not yet approved. Never used until approved.
 * - [enabled]: the user's "use this when personalising" switch.
 * - [deleted]: tombstone so the deletion also reaches the cloud backup.
 */
data class ContextItem(
    val id: String,
    val category: ContextCategory,
    val label: String,
    val value: String,
    val source: ContextSource,
    val enabled: Boolean = true,
    val pendingReview: Boolean = false,
    val updatedAt: Long,
    val deleted: Boolean = false,
    val syncedAt: Long? = null
) {
    val isUsable: Boolean get() = enabled && !pendingReview && !deleted
}

/** Offline keeps everything on the device. Online uses Helios' Gemini backend. */
enum class AiEngineMode { OFFLINE, ONLINE }

/** Which engine actually produced a result (shown to the user). */
enum class EngineKind(val title: String, val short: String) {
    ON_DEVICE_MODEL("On-device AI", "On-device"),
    LOCAL_RULES("Helios offline", "Offline"),
    GEMINI_ONLINE("Helios online · Gemini", "Gemini")
}

data class PersonalAiSettings(
    val engineMode: AiEngineMode = AiEngineMode.OFFLINE,
    val autoUpdate: Boolean = false,
    val cloudBackup: Boolean = false,
    val onlineConsentGiven: Boolean = false,
    val disabledCategories: Set<ContextCategory> = emptySet(),
    val connectedSources: Set<ContextSource> = emptySet(),
    val lastSourceRefresh: Long = 0L,
    val lastCloudPull: Long = 0L
)

/** What kind of thing the user wants to make. Decides format guidance and which context matters. */
enum class TaskIntent(val title: String) {
    SOCIAL_POST("Social post"),
    EMAIL("Email"),
    IMAGE("Image"),
    VIDEO("Video"),
    MARKETING("Marketing copy"),
    WRITING("Article / writing"),
    CAREER("Career"),
    PRESENTATION("Presentation"),
    CODE("Code"),
    PLANNING("Planning"),
    GENERAL("General")
}

/** A request to personalise. [basePrompt] is set when starting from a library prompt. */
data class PersonalizationRequest(
    val task: String,
    val basePrompt: String? = null,
    val baseTitle: String? = null,
    val targetTool: AiTool? = null,
    /** Bumped on "Regenerate" so engines can vary their output. */
    val variation: Int = 0
)

data class PersonalizedPrompt(
    val prompt: String,
    val explanation: String,
    val usedContext: List<ContextItem>,
    val engine: EngineKind,
    val intent: TaskIntent,
    /** Set when the preferred engine failed and another one stepped in. */
    val notice: String? = null
)

/** AI apps a personalised prompt can be opened in. */
@Serializable
enum class AiTool(val title: String, val packageId: String, val webUrl: String) {
    GEMINI("Gemini", "com.google.android.apps.bard", "https://gemini.google.com/app"),
    CHATGPT("ChatGPT", "com.openai.chatgpt", "https://chatgpt.com"),
    COPILOT("Copilot", "com.microsoft.copilot", "https://copilot.microsoft.com"),
    CLAUDE("Claude", "com.anthropic.claude", "https://claude.ai/new"),
    GROK("Grok", "ai.x.grok", "https://grok.com"),
    PERPLEXITY("Perplexity", "ai.perplexity.app.android", "https://www.perplexity.ai")
}

/** Raw text pulled from a source, before extraction. Never stored as-is. */
data class SourceDocument(
    val source: ContextSource,
    val title: String,
    val text: String
)
