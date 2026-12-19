package ai.achaialabs.helios.personalai.platform

import ai.achaialabs.helios.personalai.model.ContextSource
import ai.achaialabs.helios.personalai.model.SourceDocument
import ai.achaialabs.helios.personalai.sources.GoogleSourceReader
import ai.achaialabs.helios.personalai.sources.SourceFetchResult
import android.content.Context
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/** Read-only scopes. Helios never writes to or deletes anything in the user's Google account. */
internal object GoogleScopes {
    fun forSource(source: ContextSource): List<Scope> = when (source) {
        ContextSource.GMAIL -> listOf(Scope("https://www.googleapis.com/auth/gmail.readonly"))
        ContextSource.CALENDAR -> listOf(Scope("https://www.googleapis.com/auth/calendar.events.readonly"))
        ContextSource.DRIVE -> listOf(Scope("https://www.googleapis.com/auth/drive.metadata.readonly"))
        else -> emptyList()
    }

    fun request(source: ContextSource): AuthorizationRequest =
        AuthorizationRequest.builder().setRequestedScopes(forSource(source)).build()
}

/**
 * Reads a small, recent slice of a Google source directly from Google's APIs on
 * the device. Nothing is sent to Helios servers; only short extracted facts are
 * kept (as suggestions) after the user reviews them.
 */
class GoogleApiFetcher(private val http: HttpClient) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetch(source: ContextSource, accessToken: String): List<SourceDocument> = when (source) {
        ContextSource.GMAIL -> gmail(accessToken)
        ContextSource.CALENDAR -> calendar(accessToken)
        ContextSource.DRIVE -> drive(accessToken)
        else -> emptyList()
    }

    /** The user's own recent sent mail: subjects + snippets (for tone, role, business). */
    private suspend fun gmail(token: String): List<SourceDocument> = coroutineScope {
        val list = getJson("https://gmail.googleapis.com/gmail/v1/users/me/messages", token) {
            parameter("q", "in:sent newer_than:180d")
            parameter("maxResults", 30)
        }
        val ids = list["messages"]?.jsonArray?.mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.content }.orEmpty()
        ids.map { id ->
            async {
                runCatching {
                    val msg = getJson("https://gmail.googleapis.com/gmail/v1/users/me/messages/$id", token) {
                        parameter("format", "metadata")
                        parameter("metadataHeaders", "Subject")
                    }
                    val subject = (msg["payload"] as? JsonObject)?.get("headers")?.jsonArray
                        ?.firstOrNull { it.jsonObject["name"]?.jsonPrimitive?.content == "Subject" }
                        ?.jsonObject?.get("value")?.jsonPrimitive?.content.orEmpty()
                    val snippet = msg["snippet"]?.jsonPrimitive?.content.orEmpty()
                    SourceDocument(ContextSource.GMAIL, subject, snippet)
                }.getOrNull()
            }
        }.awaitAll().filterNotNull()
    }

    /** Event titles from the last 60 and next 30 days (for projects and routines). */
    private suspend fun calendar(token: String): List<SourceDocument> {
        val now = Clock.System.now()
        val body = getJson("https://www.googleapis.com/calendar/v3/calendars/primary/events", token) {
            parameter("timeMin", (now - 60.days).toString())
            parameter("timeMax", (now + 30.days).toString())
            parameter("singleEvents", true)
            parameter("maxResults", 250)
            parameter("fields", "items(summary,description)")
        }
        return (body["items"] as? JsonArray).orEmpty().map { item ->
            val o = item.jsonObject
            SourceDocument(
                ContextSource.CALENDAR,
                o["summary"]?.jsonPrimitive?.content.orEmpty(),
                o["description"]?.jsonPrimitive?.content.orEmpty().take(500)
            )
        }
    }

    /** Recently modified file names only (metadata scope, no file contents). */
    private suspend fun drive(token: String): List<SourceDocument> {
        val body = getJson("https://www.googleapis.com/drive/v3/files", token) {
            parameter("pageSize", 100)
            parameter("orderBy", "modifiedTime desc")
            parameter("q", "trashed = false")
            parameter("fields", "files(name,description)")
        }
        return (body["files"] as? JsonArray).orEmpty().map { f ->
            val o = f.jsonObject
            SourceDocument(
                ContextSource.DRIVE,
                o["name"]?.jsonPrimitive?.content.orEmpty().substringBeforeLast('.'),
                o["description"]?.jsonPrimitive?.content.orEmpty()
            )
        }
    }

    private suspend fun getJson(
        url: String,
        token: String,
        params: io.ktor.client.request.HttpRequestBuilder.() -> Unit
    ): JsonObject {
        val response = http.get(url) {
            bearerAuth(token)
            params()
        }
        if (!response.status.isSuccess()) {
            // Google's error says why (API turned off, test user missing, scope not granted).
            // It never contains mail content, so it's safe to log and show.
            val reason = runCatching {
                json.parseToJsonElement(response.bodyAsText()).jsonObject["error"]?.jsonObject
                    ?.get("message")?.toString()?.trim('"')
            }.getOrNull().orEmpty().take(300)
            android.util.Log.w("HeliosGoogle", "GET ${url.substringBefore('?')} -> ${response.status.value}: $reason")
            error(
                when {
                    "has not been used" in reason || "is disabled" in reason ->
                        "Google ${response.status.value}: this API is turned off in the app's Google Cloud project. $reason"
                    reason.isNotBlank() -> "Google ${response.status.value}: $reason"
                    else -> "Google returned ${response.status.value}"
                }
            )
        }
        return json.parseToJsonElement(response.bodyAsText()).jsonObject
    }
}

/** Silent reader for auto-updates: works only if access was granted before. */
class AndroidGoogleSourceReader(
    private val context: Context,
    private val fetcher: GoogleApiFetcher
) : GoogleSourceReader {
    override suspend fun readSilently(source: ContextSource): SourceFetchResult = runCatching {
        val result: AuthorizationResult = Identity.getAuthorizationClient(context)
            .authorize(GoogleScopes.request(source))
            .await()
        val token = result.accessToken
        if (result.hasResolution() || token == null) SourceFetchResult.NeedsConsent
        else SourceFetchResult.Success(fetcher.fetch(source, token))
    }.getOrElse { SourceFetchResult.Failed(it.message ?: "Couldn't read ${source.title}") }
}
