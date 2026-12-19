package ai.achaialabs.helios.heliosApp.ui.videos.create

import ai.achaialabs.helios.heliosApp.data.remote.editor.EditorException
import ai.achaialabs.helios.heliosApp.domain.model.EditStyle
import ai.achaialabs.helios.heliosApp.domain.model.EditStyleHint
import ai.achaialabs.helios.heliosApp.domain.model.EditUsage
import ai.achaialabs.helios.heliosApp.domain.model.PickedVideo
import ai.achaialabs.helios.heliosApp.domain.repository.EditorRepository
import ai.achaialabs.helios.heliosApp.editor.EditJobScheduler
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

data class CreateVideoUiState(
    val loading: Boolean = true,
    val style: EditStyle? = null,
    val usage: EditUsage? = null,
    /** Can't start (style gone, quota used, signed out...): explain and offer My edits. */
    val blocker: String? = null,
    val picked: PickedVideo? = null,
    /** Local check failed: shown without uploading. */
    val pickError: String? = null,
    val started: Boolean = false
)

class CreateVideoViewModel(
    private val repository: EditorRepository,
    private val scheduler: EditJobScheduler
) : ViewModel() {

    private val _state = MutableStateFlow(CreateVideoUiState())
    val state = _state.asStateFlow()

    private var promptId: String? = null
    private var hint: EditStyleHint? = null

    fun open(promptId: String, hint: EditStyleHint? = null) {
        this.promptId = promptId
        this.hint = hint
        _state.value = CreateVideoUiState(loading = true)
        viewModelScope.launch {
            try {
                val style = async { repository.style(promptId) }
                val usage = async { repository.usage() }
                val s = style.await()
                val u = usage.await()
                _state.update {
                    it.copy(
                        loading = false,
                        style = s,
                        usage = u,
                        blocker = when {
                            s == null -> "AI editing isn't available for this video anymore"
                            u.activeJobs >= u.maxActiveJobs -> "You already have a video being edited. You can start another when it's done."
                            u.remainingToday <= 0 -> "You've used today's ${u.maxJobsPerDay} edits." +
                                (u.dailyLimitResetsAt?.let { r -> " More from ${formatTime(r)}." } ?: " Try again tomorrow.")
                            else -> null
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: EditorException) {
                _state.update { it.copy(loading = false, blocker = e.userMessage) }
            } catch (_: Exception) {
                _state.update { it.copy(loading = false, blocker = "Couldn't reach the editor. Try again in a moment.") }
            }
        }
    }

    /** Checks size and length on the phone first, using the server's limits. */
    fun onPicked(video: PickedVideo?) {
        if (video == null) return
        val maxMb = _state.value.style?.maxUploadMb ?: _state.value.usage?.maxUploadMb ?: 500
        val maxSec = _state.value.style?.maxVideoSeconds ?: _state.value.usage?.maxVideoSeconds ?: 180
        val error = when {
            video.sizeBytes != null && video.sizeBytes > maxMb * 1024L * 1024L -> "Video is larger than $maxMb MB"
            video.durationSeconds != null && video.durationSeconds > maxSec + 0.5 -> "Video must be $maxSec s or shorter"
            !video.mimeType.startsWith("video/") -> "That file isn't a supported video"
            else -> null
        }
        _state.update { it.copy(picked = if (error == null) video else null, pickError = error) }
    }

    fun clearPick() = _state.update { it.copy(picked = null, pickError = null) }

    fun confirm() {
        val id = promptId ?: return
        val video = _state.value.picked ?: return
        scheduler.start(id, _state.value.style?.title ?: hint?.title, video, hint)
        _state.update { it.copy(started = true) }
    }
}

internal fun formatTime(instant: Instant): String {
    val t = instant.toLocalDateTime(TimeZone.currentSystemDefault())
    val h = t.hour.toString().padStart(2, '0')
    val m = t.minute.toString().padStart(2, '0')
    return "$h:$m"
}
