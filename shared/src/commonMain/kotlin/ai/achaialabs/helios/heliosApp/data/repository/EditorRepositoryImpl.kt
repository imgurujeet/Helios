package ai.achaialabs.helios.heliosApp.data.repository

import ai.achaialabs.helios.heliosApp.data.remote.editor.AppJobDto
import ai.achaialabs.helios.heliosApp.data.remote.editor.EditorApi
import ai.achaialabs.helios.heliosApp.data.remote.editor.EditorException
import ai.achaialabs.helios.heliosApp.data.remote.editor.EditorJson
import ai.achaialabs.helios.heliosApp.data.remote.editor.UsageDto
import ai.achaialabs.helios.heliosApp.domain.model.EditJob
import ai.achaialabs.helios.heliosApp.domain.model.EditJobStatus
import ai.achaialabs.helios.heliosApp.domain.model.EditStyle
import ai.achaialabs.helios.heliosApp.domain.model.EditUsage
import ai.achaialabs.helios.heliosApp.domain.model.EditVideo
import ai.achaialabs.helios.heliosApp.domain.model.EditStyleHint
import ai.achaialabs.helios.heliosApp.domain.model.PickedVideo
import ai.achaialabs.helios.heliosApp.domain.repository.EditorRepository
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class EditorRepositoryImpl(
    private val api: EditorApi,
    private val dataStore: DataStore<Preferences>
) : EditorRepository {

    override val isEnabled: Boolean get() = api.isEnabled

    override fun currentToken(): String? = api.currentToken()

    // --- availability cache (10 min per prompt) ---------------------------------

    private data class Cached(val available: Boolean, val at: Instant)
    private val availability = mutableMapOf<String, Cached>()
    private val cacheLock = Mutex()
    private val cacheTtl = 10.minutes

    override suspend fun availablePromptIds(ids: List<String>): Set<String> {
        if (!isEnabled || ids.isEmpty() || api.currentToken() == null) return emptySet()
        val now = Clock.System.now()
        val fresh = cacheLock.withLock {
            ids.filter { id -> availability[id]?.let { now - it.at < cacheTtl } == true }.toSet()
        }
        val missing = ids.filter { it !in fresh }.distinct()
        if (missing.isNotEmpty()) {
            missing.chunked(100).forEach { chunk ->
                val found = try {
                    api.availablePrompts(chunk)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Any failure means "not available": hide the button, never show an error.
                    emptySet()
                }
                cacheLock.withLock { chunk.forEach { id -> availability[id] = Cached(id in found, now) } }
            }
        }
        return cacheLock.withLock { ids.filter { availability[it]?.available == true }.toSet() }
    }

    override suspend fun style(promptId: String): EditStyle? = try {
        val dto = api.promptAvailability(promptId)
        cacheLock.withLock { availability[promptId] = Cached(dto.available, Clock.System.now()) }
        if (!dto.available) null
        else EditStyle(
            promptId = promptId,
            title = dto.title ?: "This style",
            maxUploadMb = dto.maxUploadMb ?: 500,
            maxVideoSeconds = dto.maxVideoSeconds ?: 180
        )
    } catch (e: EditorException) {
        if (e.code == "not_found") {
            cacheLock.withLock { availability[promptId] = Cached(false, Clock.System.now()) }
            null
        } else throw e
    }

    override suspend fun usage(): EditUsage = api.usage().toDomain()

    // --- jobs -------------------------------------------------------------------------

    override suspend fun upload(
        promptId: String,
        title: String?,
        video: PickedVideo,
        style: EditStyleHint?,
        open: () -> ByteReadChannel,
        onProgress: suspend (Float?) -> Unit
    ): EditJob {
        val dto = api.createJob(
            style = style,
            promptId = promptId,
            filename = video.displayName,
            title = title,
            mimeType = video.mimeType,
            sizeBytes = video.sizeBytes,
            open = open,
            onProgress = { sent, total ->
                val t = total ?: video.sizeBytes
                onProgress(if (t != null && t > 0) (sent.toFloat() / t).coerceIn(0f, 1f) else null)
            }
        )
        return dto.toDomain().also { remember(it) }
    }

    override suspend fun job(jobId: String): EditJob = api.job(jobId).toDomain().also { remember(it) }

    override suspend fun refreshJobs(): Pair<List<EditJob>, EditUsage?> {
        val remote = api.jobs(limit = 20, includeExpired = true)
        val server = remote.items.map { it.toDomain() }
        val serverIds = server.map { it.id }.toSet()
        // Keep local records the server no longer lists (e.g. expired), drop them a day after expiry.
        val now = Clock.System.now()
        val locals = readRecords()
            .filter { it.id !in serverIds }
            .map { it.toDomain() }
            .map { if (it.expiresAt != null && it.expiresAt < now) it.copy(status = EditJobStatus.Expired) else it }
            .filter { it.expiresAt == null || now - it.expiresAt < 1.days }
        server.forEach { remember(it) }
        val merged = (server + locals).sortedByDescending { it.createdAt ?: Instant.DISTANT_PAST }
        return merged to remote.usage?.toDomain()
    }

    override suspend fun cancel(jobId: String): EditJob = api.cancel(jobId).toDomain().also { remember(it) }

    override suspend fun retry(jobId: String): EditJob = api.retry(jobId).toDomain().also { remember(it) }

    override suspend fun delete(jobId: String) {
        api.delete(jobId)
        writeRecords(readRecords().filter { it.id != jobId })
    }

    // --- local records -------------------------------------------------------------

    override val localJobs: Flow<List<EditJob>> = dataStore.data.map { prefs ->
        decode(prefs[KEY]).map { it.toDomain() }.sortedByDescending { it.createdAt ?: Instant.DISTANT_PAST }
    }

    private val recordsLock = Mutex()

    override suspend fun remember(job: EditJob) {
        recordsLock.withLock {
            val list = readRecords().filter { it.id != job.id } + LocalEditRecord.from(job)
            writeRecords(list.takeLast(50))
        }
    }

    private suspend fun readRecords(): List<LocalEditRecord> = decode(dataStore.data.first()[KEY])

    private suspend fun writeRecords(list: List<LocalEditRecord>) {
        dataStore.edit { it[KEY] = EditorJson.encodeToString(ListSerializer(LocalEditRecord.serializer()), list) }
    }

    private fun decode(raw: String?): List<LocalEditRecord> =
        raw?.let { runCatching { EditorJson.decodeFromString(ListSerializer(LocalEditRecord.serializer()), it) }.getOrNull() }
            ?: emptyList()

    private companion object {
        val KEY = stringPreferencesKey("editor_jobs_v1")
    }
}

/** What the phone remembers about a job (no URLs: those come fresh from the server). */
@Serializable
internal data class LocalEditRecord(
    val id: String,
    val promptId: String? = null,
    val title: String,
    val createdAt: String? = null,
    val expiresAt: String? = null,
    val lastStatus: EditJobStatus,
    val error: String? = null
) {
    fun toDomain() = EditJob(
        id = id,
        promptId = promptId,
        title = title,
        status = lastStatus,
        error = error,
        createdAt = createdAt?.let(::parseInstant),
        expiresAt = expiresAt?.let(::parseInstant)
    )

    companion object {
        fun from(job: EditJob) = LocalEditRecord(
            id = job.id,
            promptId = job.promptId,
            title = job.title,
            createdAt = job.createdAt?.toString(),
            expiresAt = job.expiresAt?.toString(),
            lastStatus = job.status,
            error = job.error
        )
    }
}

private fun parseInstant(value: String): Instant? = runCatching { Instant.parse(value) }.getOrNull()

internal fun AppJobDto.toDomain() = EditJob(
    id = id,
    promptId = promptId,
    title = title?.takeIf { it.isNotBlank() } ?: "AI edit",
    status = EditJobStatus.fromApi(status),
    progressLabel = progress?.label,
    step = progress?.step ?: 0,
    totalSteps = progress?.totalSteps ?: 0,
    stage = progress?.stage,
    queuePosition = queuePosition,
    error = error,
    canRetry = canRetry,
    video = video?.let {
        EditVideo(
            url = it.url,
            downloadUrl = it.downloadUrl,
            downloadUrlExpiresAt = it.downloadUrlExpiresAt?.let(::parseInstant),
            durationSeconds = it.duration,
            width = it.width,
            height = it.height,
            fileSize = it.fileSize
        )
    },
    createdAt = createdAt?.let(::parseInstant),
    expiresAt = expiresAt?.let(::parseInstant),
    pollAfterSeconds = pollAfterSeconds
)

private fun UsageDto.toDomain() = EditUsage(
    activeJobs = activeJobs,
    maxActiveJobs = maxActiveJobs,
    remainingToday = remainingToday,
    maxJobsPerDay = maxJobsPerDay,
    dailyLimitResetsAt = dailyLimitResetsAt?.let(::parseInstant),
    maxUploadMb = maxUploadMb,
    maxVideoSeconds = maxVideoSeconds,
    retentionDays = retentionDays
)
