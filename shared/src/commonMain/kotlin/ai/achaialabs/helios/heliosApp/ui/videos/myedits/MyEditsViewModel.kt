package ai.achaialabs.helios.heliosApp.ui.videos.myedits

import ai.achaialabs.helios.heliosApp.data.remote.editor.EditorException
import ai.achaialabs.helios.heliosApp.domain.model.EditJob
import ai.achaialabs.helios.heliosApp.domain.model.EditJobStatus
import ai.achaialabs.helios.heliosApp.domain.model.EditUsage
import ai.achaialabs.helios.heliosApp.domain.repository.EditorRepository
import ai.achaialabs.helios.heliosApp.editor.EditMediaActions
import ai.achaialabs.helios.heliosApp.editor.EditorLiveJobs
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

data class MyEditsUiState(
    val loading: Boolean = true,
    val jobs: List<EditJob> = emptyList(),
    val usage: EditUsage? = null,
    val error: String? = null,
    val message: String? = null,
    val busyIds: Set<String> = emptySet(),
    val playing: EditJob? = null
)

class MyEditsViewModel(
    private val repository: EditorRepository,
    private val media: EditMediaActions
) : ViewModel() {

    private val server = MutableStateFlow(MyEditsUiState())

    /** Server list, overlaid with what the background upload knows right now. */
    val state: StateFlow<MyEditsUiState> = combine(server, EditorLiveJobs.jobs, repository.localJobs) { s, live, local ->
        val byId = LinkedHashMap<String, EditJob>()
        (if (s.loading && s.jobs.isEmpty()) local else s.jobs).forEach { byId[it.id] = it }
        live.values.forEach { j ->
            val known = byId[j.id]
            // The worker's copy is fresher while it runs; the server's wins once it has a video.
            if (known == null || known.video == null) byId[j.id] = j
        }
        s.copy(jobs = byId.values.sortedByDescending { it.createdAt ?: Instant.DISTANT_PAST })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MyEditsUiState())

    val token: String? get() = runCatching { repository.currentToken() }.getOrNull()

    private var poller: Job? = null

    fun start() {
        refresh()
        if (poller?.isActive == true) return
        poller = viewModelScope.launch {
            while (isActive) {
                val running = state.value.jobs.filter { it.status.isRunning && it.status != EditJobStatus.Uploading }
                val wait = running.mapNotNull { it.pollAfterSeconds }.minOrNull()
                delay(((wait ?: 10).coerceIn(3, 60)) * 1000L)
                if (running.isNotEmpty()) refresh(quiet = true)
            }
        }
    }

    fun stop() {
        poller?.cancel()
        poller = null
    }

    fun refresh(quiet: Boolean = false) {
        viewModelScope.launch {
            if (!quiet) server.update { it.copy(loading = it.jobs.isEmpty(), error = null) }
            try {
                val (jobs, usage) = repository.refreshJobs()
                server.update { it.copy(loading = false, jobs = jobs, usage = usage ?: it.usage, error = null) }
                // Drop live entries the server now reports as finished.
                jobs.filter { it.status.isFinished }.forEach { EditorLiveJobs.put(it.id, null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: EditorException) {
                server.update { it.copy(loading = false, error = if (quiet && it.jobs.isNotEmpty()) it.error else e.userMessage) }
            } catch (_: Exception) {
                server.update { it.copy(loading = false, error = "Couldn't load your edits") }
            }
        }
    }

    fun cancel(job: EditJob) = act(job) { repository.cancel(job.id); "Cancelling…" }

    fun retry(job: EditJob) = act(job) {
        repository.retry(job.id)
        start()
        "Trying again"
    }

    fun delete(job: EditJob) = act(job) {
        repository.delete(job.id)
        EditorLiveJobs.put(job.id, null)
        server.update { s -> s.copy(jobs = s.jobs.filter { it.id != job.id }) }
        "Deleted"
    }

    fun save(job: EditJob) = act(job, refreshAfter = false) {
        media.saveToGallery(fresh(job))
    }

    fun share(job: EditJob) = act(job, refreshAfter = false) {
        media.share(fresh(job))
        null
    }

    fun play(job: EditJob?) = server.update { it.copy(playing = job) }

    fun messageShown() = server.update { it.copy(message = null) }

    /** The signed download link lasts about an hour: fetch a new one when it's old. */
    private suspend fun fresh(job: EditJob): EditJob {
        val exp = job.video?.downloadUrlExpiresAt
        val stale = exp == null || exp < Clock.System.now() + 2.minutes
        return if (stale) repository.job(job.id) else job
    }

    private fun act(job: EditJob, refreshAfter: Boolean = true, block: suspend () -> String?) {
        viewModelScope.launch {
            server.update { it.copy(busyIds = it.busyIds + job.id) }
            try {
                val msg = block()
                server.update { it.copy(message = msg) }
                if (refreshAfter) refresh(quiet = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: EditorException) {
                val text = if (e.status == 409) "This video can't be retried again" else e.userMessage
                server.update { it.copy(message = text) }
            } catch (_: Exception) {
                server.update { it.copy(message = "Something went wrong. Try again.") }
            } finally {
                server.update { it.copy(busyIds = it.busyIds - job.id) }
            }
        }
    }
}
