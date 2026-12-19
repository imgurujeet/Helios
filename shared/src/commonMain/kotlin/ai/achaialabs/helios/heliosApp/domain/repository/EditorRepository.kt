package ai.achaialabs.helios.heliosApp.domain.repository

import ai.achaialabs.helios.heliosApp.domain.model.EditJob
import ai.achaialabs.helios.heliosApp.domain.model.EditStyle
import ai.achaialabs.helios.heliosApp.domain.model.EditUsage
import ai.achaialabs.helios.heliosApp.domain.model.EditStyleHint
import ai.achaialabs.helios.heliosApp.domain.model.PickedVideo
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.flow.Flow

/** AI video editing ("Create with this style"). All calls go to the editor REST API. */
interface EditorRepository {
    /** False when EDITOR_API_URL is blank: hide the feature everywhere. */
    val isEnabled: Boolean

    /** The access token for streaming a private edit (never log it). */
    fun currentToken(): String?

    /** Prompt ids (of [ids]) that have an editing style. Cached 10 min; failures count as "not available". */
    suspend fun availablePromptIds(ids: List<String>): Set<String>

    /** The style for one prompt, or null when it isn't available. */
    suspend fun style(promptId: String): EditStyle?

    suspend fun usage(): EditUsage

    /** Uploads [video] and creates the job. Throws EditorException. */
    suspend fun upload(
        promptId: String,
        title: String?,
        video: PickedVideo,
        style: EditStyleHint? = null,
        open: () -> ByteReadChannel,
        onProgress: suspend (Float?) -> Unit
    ): EditJob

    suspend fun job(jobId: String): EditJob

    /** Server list merged with local records, newest first. */
    suspend fun refreshJobs(): Pair<List<EditJob>, EditUsage?>

    suspend fun cancel(jobId: String): EditJob
    suspend fun retry(jobId: String): EditJob
    suspend fun delete(jobId: String)

    /** Jobs this phone knows about (local records), updated by the worker. */
    val localJobs: Flow<List<EditJob>>

    suspend fun remember(job: EditJob)
}
