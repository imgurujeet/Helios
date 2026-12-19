package ai.achaialabs.helios.personalai.engine

import ai.achaialabs.helios.personalai.model.ContextItem
import ai.achaialabs.helios.personalai.model.EngineKind
import ai.achaialabs.helios.personalai.model.PersonalizationRequest
import ai.achaialabs.helios.personalai.model.PersonalizedPrompt
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.ktor.client.statement.bodyAsText
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ---------------------------------------------------------------------------
// On-device model
// ---------------------------------------------------------------------------

enum class OnDeviceModelStatus { AVAILABLE, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE }

sealed interface ModelDownloadState {
    data object Started : ModelDownloadState
    /** [total] is -1 when the size isn't known. */
    data class Progress(val bytes: Long, val total: Long = -1L) : ModelDownloadState {
        val fraction: Float? get() = if (total > 0) (bytes.toFloat() / total).coerceIn(0f, 1f) else null
    }
    data object Completed : ModelDownloadState
    data class Failed(val message: String) : ModelDownloadState
}

/** What the offline model is, for display. */
data class OnDeviceModelInfo(
    val name: String,
    /** Approximate download size, or null when the system manages it. */
    val sizeMb: Int? = null,
    /** True when the app owns the file and can remove it to free space. */
    val removable: Boolean = false
)

/**
 * Platform on-device LLM. On Android: Gemini Nano (ML Kit) where the phone
 * supports it, otherwise a downloadable Gemma model (LiteRT-LM).
 */
interface OnDeviceModel {
    suspend fun status(): OnDeviceModelStatus
    fun download(): Flow<ModelDownloadState>
    suspend fun generate(prompt: String): String
    suspend fun info(): OnDeviceModelInfo? = null
    suspend fun delete() {}

    /** Space the model uses on this phone (installed file + any partial download). */
    suspend fun storageBytes(): Long = 0L

    /** True when a model file the user picked can be imported (see [importFrom]). */
    val canImport: Boolean get() = false

    /** Copies a model file the user picked (Android: a content URI) into app storage. */
    fun importFrom(source: String): Flow<ModelDownloadState> = emptyFlow()
}

/** App-level settings the host app passes in (kept out of this module's code). */
/** Official model file and its page on Hugging Face (gated: needs sign-in + accepting Gemma terms). */
const val GEMMA_FILE_NAME = "gemma3-1b-it-int4.litertlm"
// The model page (not the file link): it is public and shows the log-in / accept-terms gate.
const val GEMMA_DOWNLOAD_PAGE = "https://huggingface.co/litert-community/Gemma3-1B-IT"

data class PersonalAiConfig(
    /** Where the offline Gemma model file is downloaded from. Blank disables it. */
    val gemmaModelUrl: String = ""
)

/** Used where no on-device runtime exists (iOS for now, unsupported phones). */
object NoOnDeviceModel : OnDeviceModel {
    override suspend fun status() = OnDeviceModelStatus.UNAVAILABLE
    override fun download(): Flow<ModelDownloadState> = emptyFlow()
    override suspend fun generate(prompt: String): String = error("No on-device model")
}

/**
 * Offline engine backed by an on-device model. It asks the model to rewrite the
 * rules-based draft into a natural, tailored prompt. Nothing leaves the phone.
 */
class OnDeviceModelEngine(private val model: OnDeviceModel) : PersonalizationEngine {
    override val kind = EngineKind.ON_DEVICE_MODEL

    override suspend fun isAvailable(): Boolean =
        runCatching { model.status() == OnDeviceModelStatus.AVAILABLE }.getOrDefault(false)

    override suspend fun personalize(
        request: PersonalizationRequest,
        analysis: RequestAnalysis,
        context: List<ContextItem>
    ): PersonalizedPrompt {
        val draft = PromptComposer.compose(request, analysis, context)
        val fromLibrary = !request.basePrompt.isNullOrBlank()
        val instruction = buildString {
            if (fromLibrary) {
                appendLine("You lightly edit an AI image/video/text prompt so it fits one person.")
                appendLine("Rules: keep every visual detail, subject, style and any text in quotes exactly as given.")
                appendLine("Only weave in the extra notes at the end naturally. Do not add new facts.")
                appendLine("Output only the final prompt as plain text. No title, no preamble, no markdown.")
            } else {
                appendLine("You turn a person's request into one clear, ready-to-paste prompt for an AI assistant.")
                appendLine("Use the details about them that are relevant, skip the rest, never invent facts.")
                appendLine("Write it in first person, as the user, in a natural tone. Keep useful requirements as a short list.")
                appendLine("Output only the final prompt as plain text. No preamble, no markdown headings.")
            }
            if (request.variation > 0) appendLine("Give a noticeably different version from a typical one.")
            appendLine()
            appendLine("DRAFT:")
            append(draft)
        }
        val raw = model.generate(instruction)
        val output = cleanModelOutput(raw)
        // Small models sometimes truncate or ramble: keep the draft unless the rewrite looks sound.
        val usable = output.length >= draft.length * (if (fromLibrary) 0.7 else 0.4) &&
            output.length <= draft.length * 3 + 400
        return PersonalizedPrompt(
            prompt = if (usable) output else draft,
            explanation = Explanations.forContext(context),
            usedContext = context,
            engine = kind,
            intent = analysis.intent
        )
    }

    /**
     * Rewrites a finished prompt for clarity and flow. Returns null when the
     * model's output doesn't look sound (truncated, rambling or unchanged).
     */
    suspend fun polish(prompt: String, fromLibrary: Boolean): String? {
        val instruction = buildString {
            appendLine("Improve this AI prompt so it reads clearly and flows naturally.")
            if (fromLibrary) {
                appendLine("Keep every visual detail, subject, style, colour, aspect ratio and any text in quotes exactly.")
            } else {
                appendLine("Keep every requirement and fact. Do not add new facts.")
            }
            appendLine("Output only the improved prompt as plain text. No title, no preamble, no markdown.")
            appendLine()
            appendLine("PROMPT:")
            append(prompt)
        }
        val output = cleanModelOutput(model.generate(instruction))
        val sound = output.length >= prompt.length * 0.7 && output.length <= prompt.length * 2 + 300
        return output.takeIf { sound && it.trim() != prompt.trim() }
    }
}

// ---------------------------------------------------------------------------
// Online: Gemini through the Helios backend (Supabase Edge Function).
// The Gemini API key lives only on the server.
// ---------------------------------------------------------------------------

@Serializable
internal data class PersonalizeRequestDto(
    val task: String,
    @SerialName("base_prompt") val basePrompt: String? = null,
    @SerialName("base_title") val baseTitle: String? = null,
    @SerialName("target_tool") val targetTool: String? = null,
    val intent: String,
    val platform: String? = null,
    val variation: Int = 0,
    val context: List<ContextDto>
)

@Serializable
internal data class ContextDto(
    val id: String,
    val category: String,
    val label: String,
    val value: String
)

@Serializable
internal data class PersonalizeResponseDto(
    val prompt: String,
    val explanation: String? = null,
    @SerialName("used_context_ids") val usedContextIds: List<String>? = null
)

class GeminiOnlineEngine(
    private val supabase: SupabaseClient,
    private val http: HttpClient
) : PersonalizationEngine {
    override val kind = EngineKind.GEMINI_ONLINE

    override suspend fun isAvailable(): Boolean =
        supabase.auth.currentAccessTokenOrNull() != null

    override suspend fun personalize(
        request: PersonalizationRequest,
        analysis: RequestAnalysis,
        context: List<ContextItem>
    ): PersonalizedPrompt {
        val token = supabase.auth.currentAccessTokenOrNull()
            ?: error("Sign in to use Helios online")

        // supabaseUrl is the bare host; supabaseHttpUrl has the https:// scheme.
        val response = http.post("${supabase.supabaseHttpUrl}/functions/v1/$FUNCTION_NAME") {
            header(HttpHeaders.Authorization, "Bearer $token")
            header("apikey", supabase.supabaseKey)
            contentType(ContentType.Application.Json)
            setBody(
                PersonalizeRequestDto(
                    task = request.task,
                    basePrompt = request.basePrompt,
                    baseTitle = request.baseTitle,
                    targetTool = request.targetTool?.title,
                    intent = analysis.intent.name,
                    platform = analysis.platform,
                    variation = request.variation,
                    // Only the approved, relevant items picked by ContextRetriever.
                    context = context.map {
                        ContextDto(it.id, it.category.name, it.label, it.value)
                    }
                )
            )
        }
        if (!response.status.isSuccess()) {
            // The server only returns a short error code here, never request content.
            val detail = runCatching { response.bodyAsText().take(200) }.getOrDefault("")
            throw OnlineEngineException(response.status.value, extractErrorCode(detail))
        }

        val body = response.body<PersonalizeResponseDto>()
        val used = body.usedContextIds?.let { ids -> context.filter { it.id in ids } } ?: context
        return PersonalizedPrompt(
            prompt = body.prompt.trim(),
            explanation = body.explanation ?: Explanations.forContext(used),
            usedContext = used,
            engine = kind,
            intent = analysis.intent
        )
    }

    companion object {
        const val FUNCTION_NAME = "personal-ai-personalize"
    }
}

/** A failed online call: HTTP status plus the server's short error code, if it sent one. */
class OnlineEngineException(val status: Int, val code: String?) :
    Exception("Helios online is unavailable ($status${code?.let { ", $it" } ?: ""})") {
    /** Short tag shown to the user, e.g. "429 quota_exceeded". */
    val tag: String get() = listOfNotNull(status.toString(), code).joinToString(" ")
}

/** Pulls a short code out of an error body like {"error":"quota_exceeded"}; never echoes free text. */
internal fun extractErrorCode(body: String): String? {
    val match = Regex(""""(?:error|code|error_class)"\s*:\s*"([A-Za-z0-9_.\-]{1,48})"""").find(body)
    return match?.groupValues?.get(1)
}


/** Strips the chatter small models add around the actual prompt. */
internal fun cleanModelOutput(raw: String): String {
    var text = raw.trim()
        .removePrefix("```").removeSuffix("```").trim()
    val lines = text.lines().toMutableList()
    // Drop an opening line like "Here's your personalised prompt:".
    if (lines.size > 1 && lines.first().trim().let { first ->
            first.endsWith(":") && (first.startsWith("Here", true) || first.startsWith("Sure", true) || first.contains("prompt", true))
        }
    ) lines.removeAt(0)
    text = lines.joinToString("\n")
        .replace(Regex("""^\*\*(.+?)\*\*$""", RegexOption.MULTILINE), "$1")
        .replace("**", "")
        .replace(Regex("""^#{1,6}\s*""", RegexOption.MULTILINE), "")
        .trim()
        .removeSurrounding("\"")
        .trim()
    return text
}
