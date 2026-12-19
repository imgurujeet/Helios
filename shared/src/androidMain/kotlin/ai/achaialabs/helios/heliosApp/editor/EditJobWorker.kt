package ai.achaialabs.helios.heliosApp.editor

import ai.achaialabs.helios.BuildKonfig
import ai.achaialabs.helios.heliosApp.core.network.createSupabaseClient
import ai.achaialabs.helios.heliosApp.data.remote.editor.EditorApi
import ai.achaialabs.helios.heliosApp.data.remote.editor.EditorException
import ai.achaialabs.helios.heliosApp.data.remote.editor.createEditorHttpClient
import ai.achaialabs.helios.heliosApp.data.repository.toDomain
import ai.achaialabs.helios.heliosApp.domain.model.EditJob
import ai.achaialabs.helios.heliosApp.domain.model.EditJobStatus
import ai.achaialabs.helios.heliosApp.domain.model.EditStyleHint
import ai.achaialabs.helios.heliosApp.domain.repository.EditorRepository
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import io.github.jan.supabase.SupabaseClient
import io.ktor.utils.io.jvm.javaio.toByteReadChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.koin.mp.KoinPlatformTools
import kotlin.math.min
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

/**
 * Uploads the picked video, then follows the job until it finishes:
 * polls at the server's `poll_after_seconds` (capped at 60 s), backs off on
 * network errors and stops after 2 hours. Shows a foreground notification
 * throughout; tapping the final one opens My edits.
 *
 * Never logs tokens, URLs or the video's Uri.
 */
class EditJobWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private val notifier = NotificationManagerCompat.from(context)
    private val notificationId = id.hashCode()
    private var title = "Your video"

    override suspend fun getForegroundInfo(): ForegroundInfo = foreground("Preparing upload", null, indeterminate = true)

    override suspend fun doWork(): Result {
        val promptId = inputData.getString(KEY_PROMPT_ID) ?: return Result.failure()
        val uri = inputData.getString(KEY_URI)?.let(Uri::parse) ?: return Result.failure()
        val name = inputData.getString(KEY_NAME) ?: "video.mp4"
        val mime = inputData.getString(KEY_MIME) ?: "video/mp4"
        val size = inputData.getLong(KEY_SIZE, -1L).takeIf { it > 0 }
        val localId = inputData.getString(KEY_LOCAL_ID) ?: id.toString()
        title = inputData.getString(KEY_TITLE) ?: "Your video"
        val style = inputData.getString(KEY_STYLE_TITLE)?.let {
            EditStyleHint(it, inputData.getString(KEY_STYLE_NOTES), inputData.getString(KEY_STYLE_REF))
        }

        val api = editorApi() ?: return Result.failure()
        runCatching { setForeground(foreground("Uploading your video", 0, indeterminate = false)) }

        // 1. Upload (creates the job).
        var lastShown = -1
        val created: EditJob = try {
            val dto = api.createJob(
                promptId = promptId,
                filename = name,
                title = title,
                mimeType = mime,
                sizeBytes = size,
                style = style,
                open = {
                    applicationContext.contentResolver.openInputStream(uri)?.toByteReadChannel()
                        ?: throw EditorException.local("Couldn't open the video")
                },
                onProgress = { sent, total ->
                    val t = total ?: size
                    val pct = if (t != null && t > 0) ((sent * 100) / t).toInt().coerceIn(0, 100) else null
                    EditorLiveJobs.put(localId, uploadingJob(localId, promptId, pct))
                    if (pct != null && pct != lastShown && pct % 2 == 0) {
                        lastShown = pct
                        runCatching { setForeground(foreground("Uploading your video", pct, indeterminate = false)) }
                    }
                }
            )
            dto.toDomain()
        } catch (e: CancellationException) {
            EditorLiveJobs.put(localId, null)
            throw e
        } catch (e: EditorException) {
            // Code and cause type only: never the token, URL or the video's Uri.
            android.util.Log.w(
                "HeliosEditor",
                "upload failed: status=${e.status} code=${e.code} cause=${e.cause?.javaClass?.name}: ${e.cause?.message?.take(160)}"
            )
            EditorLiveJobs.put(localId, uploadingJob(localId, promptId, null).copy(status = EditJobStatus.Failed, error = e.userMessage))
            notifyDone("Upload failed", e.userMessage)
            // 4xx are final (never auto-retry); network errors retry with backoff.
            return if (e.code == EditorException.NETWORK && runAttemptCount < 3) Result.retry() else Result.failure()
        }
        EditorLiveJobs.put(localId, null)
        EditorLiveJobs.put(created.id, created)
        saveRecord(created)

        // 2. Follow the job.
        val deadline = Clock.System.now() + 2.hours
        var job = created
        var backoff = 5_000L
        while (job.pollAfterSeconds != null && job.status.isRunning && Clock.System.now() < deadline) {
            showProgress(job)
            delay(min(job.pollAfterSeconds!!.coerceAtLeast(2) * 1000L, 60_000L))
            job = try {
                api.job(job.id).toDomain().also { backoff = 5_000L }
            } catch (e: CancellationException) {
                throw e
            } catch (e: EditorException) {
                if (e.code == EditorException.NETWORK || e.status >= 500) {
                    delay(backoff)
                    backoff = min(backoff * 2, 60_000L)
                    continue
                }
                break
            }
            EditorLiveJobs.put(job.id, job)
            saveRecord(job)
        }
        EditorLiveJobs.put(job.id, job)
        saveRecord(job)

        when (job.status) {
            EditJobStatus.Completed -> notifyDone("Your video is ready", "Tap to watch and save \"${job.title}\"")
            EditJobStatus.Failed -> notifyDone("Video edit failed", job.error ?: "Something went wrong. You can try again.")
            EditJobStatus.Cancelled -> Unit
            else -> notifyDone("Still editing your video", "Open My edits to check on it")
        }
        return Result.success()
    }

    private fun uploadingJob(localId: String, promptId: String, pct: Int?) = EditJob(
        id = localId,
        promptId = promptId,
        title = title,
        status = EditJobStatus.Uploading,
        progressLabel = "Uploading",
        uploadProgress = pct?.let { it / 100f },
        createdAt = Clock.System.now()
    )

    private suspend fun showProgress(job: EditJob) {
        val text = when {
            job.status == EditJobStatus.Queued && job.queuePosition != null ->
                if (job.queuePosition == 0) "You're next" else "${job.queuePosition} videos ahead of you"
            else -> job.progressLabel ?: "Editing your video"
        }
        val pct = if (job.totalSteps > 0) (job.step * 100 / job.totalSteps) else null
        runCatching { setForeground(foreground(text, pct, indeterminate = pct == null)) }
    }

    // --- dependencies ---------------------------------------------------------------

    /** Reuses the app's Koin graph when the app is running; otherwise builds a small one. */
    private fun editorApi(): EditorApi? {
        if (BuildKonfig.EDITOR_API_URL.isBlank()) return null
        val koin = KoinPlatformTools.defaultContext().getOrNull()
        koin?.getOrNull<EditorApi>()?.let { return it }
        val supabase = koin?.getOrNull<SupabaseClient>() ?: standaloneSupabase
        return EditorApi(createEditorHttpClient(), BuildKonfig.EDITOR_API_URL, supabase)
    }

    /** Keeps the job on the phone (id, title, dates, last status) so My edits has it even offline. */
    private suspend fun saveRecord(job: EditJob) {
        val repo = KoinPlatformTools.defaultContext().getOrNull()?.getOrNull<EditorRepository>() ?: return
        try {
            repo.remember(job)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best effort: the server list still has the job.
        }
    }

    // --- notifications ----------------------------------------------------------------

    private fun ensureChannel() {
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "AI video edits", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Progress of videos being edited with AI"
                }
            )
        }
    }

    private fun foreground(text: String, percent: Int?, indeterminate: Boolean): ForegroundInfo {
        ensureChannel()
        val n = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle(title)
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, percent ?: 0, indeterminate || percent == null)
            .setContentIntent(openMyEditsIntent())
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notificationId, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notificationId, n)
        }
    }

    private fun notifyDone(heading: String, text: String) {
        ensureChannel()
        val n = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(heading)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openMyEditsIntent())
            .build()
        runCatching { notifier.notify(notificationId + 1, n) }
    }

    private fun openMyEditsIntent(): PendingIntent {
        val launch = applicationContext.packageManager.getLaunchIntentForPackage(applicationContext.packageName)
            ?: Intent()
        launch.putExtra(EXTRA_OPEN, OPEN_MY_EDITS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            applicationContext, 7301, launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val KEY_PROMPT_ID = "prompt_id"
        const val KEY_TITLE = "title"
        const val KEY_URI = "uri"
        const val KEY_NAME = "name"
        const val KEY_MIME = "mime"
        const val KEY_SIZE = "size"
        const val KEY_LOCAL_ID = "local_id"
        const val KEY_STYLE_TITLE = "style_title"
        const val KEY_STYLE_NOTES = "style_notes"
        const val KEY_STYLE_REF = "style_ref"
        const val CHANNEL_ID = "ai_video_edits"
        const val EXTRA_OPEN = "helios_open"
        const val OPEN_MY_EDITS = "my_edits"

        /** Only used when the app's UI (and its Koin graph) isn't running. */
        private val standaloneSupabase: SupabaseClient by lazy { createSupabaseClient() }
    }
}
