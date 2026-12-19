package ai.achaialabs.helios.heliosApp.editor

import ai.achaialabs.helios.heliosApp.domain.model.EditJob
import ai.achaialabs.helios.heliosApp.domain.model.EditStyleHint
import ai.achaialabs.helios.heliosApp.domain.model.PickedVideo
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Release switch for AI video editing ("Edit my video like this" + My edits).
 * Off: Profile shows the entry locked as "coming soon", reels hide the edit buttons and the
 * guide shows a teaser. Flip to true in the update that ships the feature.
 */
object EditorFeature {
    const val RELEASED: Boolean = false
}

/**
 * Jobs the background upload is working on, shared with the UI for this app process.
 * Keyed by a local id until the server returns a job id.
 */
object EditorLiveJobs {
    private val _jobs = MutableStateFlow<Map<String, EditJob>>(emptyMap())
    val jobs: StateFlow<Map<String, EditJob>> = _jobs.asStateFlow()

    fun put(key: String, job: EditJob?) {
        _jobs.update { if (job == null) it - key else it + (key to job) }
    }
}

/** Opens "My edits" from outside the UI (e.g. a tapped notification). */
object EditorNavigation {
    private val _openMyEdits = MutableStateFlow(false)
    val openMyEdits: StateFlow<Boolean> = _openMyEdits.asStateFlow()
    fun requestMyEdits() { _openMyEdits.value = true }
    fun consumed() { _openMyEdits.value = false }
}

/** Starts the upload + polling in the background (WorkManager on Android). */
interface EditJobScheduler {
    val isSupported: Boolean
    fun start(promptId: String, title: String?, video: PickedVideo, style: EditStyleHint? = null)
}

/** Saving and sharing a finished edit. Returns a user-facing message. */
interface EditMediaActions {
    suspend fun saveToGallery(job: EditJob): String
    suspend fun share(job: EditJob)
}

object UnsupportedEditJobScheduler : EditJobScheduler {
    override val isSupported = false
    override fun start(promptId: String, title: String?, video: PickedVideo, style: EditStyleHint?) = Unit
}

/** Opens the system video picker; [onPicked] gets null when the user backs out. */
@Composable
expect fun rememberVideoPicker(onPicked: (PickedVideo?) -> Unit): () -> Unit

/** Plays a private edit: streams [url] with the user's Bearer [token], no shared cache. */
@Composable
expect fun EditVideoPlayer(url: String, token: String?, modifier: Modifier = Modifier)

/** Platform pieces of the editor: the scheduler and save/share. */
expect val editorPlatformModule: org.koin.core.module.Module
