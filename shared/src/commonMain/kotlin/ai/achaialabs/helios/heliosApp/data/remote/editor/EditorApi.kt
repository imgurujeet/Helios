package ai.achaialabs.helios.heliosApp.data.remote.editor

import ai.achaialabs.helios.heliosApp.domain.model.EditStyleHint
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.onUpload
import io.ktor.client.plugins.timeout
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.http.content.OutgoingContent
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

/** A dedicated client for the editor: long socket timeout, lenient JSON. */
fun createEditorHttpClient(): HttpClient = HttpClient {
    expectSuccess = false
    install(ContentNegotiation) { json(EditorJson) }
    install(HttpTimeout) {
        connectTimeoutMillis = 15_000
        socketTimeoutMillis = 120_000
    }
}

val EditorJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    isLenient = true
}

/**
 * The AI Video Editor REST API (`/api/v1/app/...`). Every call carries the
 * user's Supabase access token; a 401 refreshes the session and retries once.
 * Never logs tokens, signed URLs or file names.
 */
class EditorApi(
    private val http: HttpClient,
    baseUrl: String,
    private val supabase: SupabaseClient
) {
    private val base = baseUrl.trim().trimEnd('/')

    /** False when EDITOR_API_URL is blank: the whole feature stays hidden. */
    val isEnabled: Boolean get() = base.isNotEmpty()

    private fun url(path: String) = "$base/api/v1/app$path"

    fun currentToken(): String? = supabase.auth.currentAccessTokenOrNull()

    private suspend fun call(block: suspend (token: String) -> HttpResponse): HttpResponse {
        val token = currentToken() ?: throw EditorException.signInRequired()
        val first = send(block, token)
        if (first.status != HttpStatusCode.Unauthorized) return first
        // Token may simply be stale: refresh once and retry.
        val refreshed = try {
            supabase.auth.refreshCurrentSession()
            currentToken()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: throw EditorException.signInRequired()
        return send(block, refreshed)
    }

    private suspend fun send(block: suspend (String) -> HttpResponse, token: String): HttpResponse =
        try {
            block(token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: EditorException) {
            throw e
        } catch (e: Exception) {
            throw EditorException.network(e)
        }

    private suspend inline fun <reified T> HttpResponse.ok(): T {
        if (!status.isSuccess()) throw toException()
        return body()
    }

    private suspend fun HttpResponse.toException(): EditorException {
        val retryAfter = headers[HttpHeaders.RetryAfter]?.trim()?.toLongOrNull()
        val text = runCatching { bodyAsText() }.getOrDefault("")
        val err = runCatching { EditorJson.decodeFromString(ErrorEnvelope.serializer(), text).error }.getOrNull()
        return EditorException(
            status = status.value,
            code = err?.code ?: when (status.value) {
                401 -> EditorException.SIGN_IN
                else -> "http_${status.value}"
            },
            message = err?.message ?: "Something went wrong (${status.value})",
            details = err?.details,
            retryAfterSeconds = retryAfter
        )
    }

    // --- 2.1 availability ----------------------------------------------------

    suspend fun promptAvailability(promptId: String): PromptAvailabilityDto =
        call { t -> http.get(url("/prompts/$promptId")) { bearerAuth(t) } }.ok()

    suspend fun availablePrompts(ids: List<String>): Set<String> {
        if (ids.isEmpty()) return emptySet()
        val dto: PromptAvailabilityBatchDto = call { t ->
            http.get(url("/prompts")) {
                bearerAuth(t)
                parameter("ids", ids.take(100).joinToString(","))
            }
        }.ok()
        return dto.availablePromptIds.toSet()
    }

    // --- 2.2 quota -------------------------------------------------------------

    suspend fun usage(): UsageDto = call { t -> http.get(url("/me/usage")) { bearerAuth(t) } }.ok()

    // --- 2.3 upload = create a job ---------------------------------------------

    /**
     * Streams the raw video as the request body (not multipart). [open] is called
     * for each attempt, so a 401 retry re-opens the file instead of buffering it.
     */
    suspend fun createJob(
        promptId: String,
        filename: String,
        title: String?,
        mimeType: String,
        sizeBytes: Long?,
        style: EditStyleHint? = null,
        open: () -> ByteReadChannel,
        onProgress: suspend (sent: Long, total: Long?) -> Unit
    ): AppJobDto = call { t ->
        http.post(url("/jobs")) {
            bearerAuth(t)
            parameter("prompt_id", promptId)
            parameter("filename", filename)
            title?.takeIf { it.isNotBlank() }?.let { parameter("title", it.take(120)) }
            style?.let { s ->
                parameter("style_title", s.title.take(200))
                s.notes?.takeIf { it.isNotBlank() }?.let { parameter("style_notes", it.take(EditStyleHint.MAX_NOTES)) }
                s.referenceUrl?.takeIf { it.isNotBlank() }?.let { parameter("reference_url", it) }
            }
            // Raw body streamed from the file (Ktor 3 only accepts ChannelProvider inside forms).
            setBody(VideoBody(
                type = ContentType.parse(if (mimeType == "video/quicktime") mimeType else "video/mp4"),
                length = sizeBytes?.takeIf { it > 0 },
                open = open
            ))
            onUpload { sent, total -> onProgress(sent, total) }
            timeout { requestTimeoutMillis = 30 * 60_000L }
        }
    }.ok()

    // --- 2.4 / 2.5 jobs ----------------------------------------------------------

    suspend fun job(jobId: String): AppJobDto = call { t -> http.get(url("/jobs/$jobId")) { bearerAuth(t) } }.ok()

    suspend fun jobs(limit: Int = 20, includeExpired: Boolean = false): JobListDto =
        call { t ->
            http.get(url("/jobs")) {
                bearerAuth(t)
                parameter("limit", limit)
                parameter("include_expired", includeExpired)
            }
        }.ok()

    suspend fun cancel(jobId: String): AppJobDto = call { t -> http.post(url("/jobs/$jobId/cancel")) { bearerAuth(t) } }.ok()

    suspend fun retry(jobId: String): AppJobDto = call { t -> http.post(url("/jobs/$jobId/retry")) { bearerAuth(t) } }.ok()

    suspend fun delete(jobId: String) {
        val res = call { t -> http.delete(url("/jobs/$jobId")) { bearerAuth(t) } }
        if (!res.status.isSuccess() && res.status != HttpStatusCode.NotFound) throw res.toException()
    }
}

/** The picked video as the request body, read straight from the file each time it's sent. */
private class VideoBody(
    type: ContentType,
    length: Long?,
    private val open: () -> ByteReadChannel
) : OutgoingContent.ReadChannelContent() {
    override val contentType: ContentType = type
    override val contentLength: Long? = length
    override fun readFrom(): ByteReadChannel = open()
}
