package ai.achaialabs.helios.heliosApp.editor

import ai.achaialabs.helios.heliosApp.data.remote.editor.createEditorHttpClient
import ai.achaialabs.helios.heliosApp.domain.model.EditJob
import ai.achaialabs.helios.heliosApp.domain.model.EditStyleHint
import ai.achaialabs.helios.heliosApp.domain.model.PickedVideo
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.workDataOf
import io.ktor.client.HttpClient
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.isSuccess
import io.ktor.utils.io.jvm.javaio.copyTo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import org.koin.android.ext.koin.androidContext
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

// --- picking --------------------------------------------------------------------------

@Composable
actual fun rememberVideoPicker(onPicked: (PickedVideo?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        onPicked(uri?.let { describe(context, it) })
    }
    return remember(launcher) {
        { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
    }
}

/** Size, name, type and length of a picked video, without reading it into memory. */
private fun describe(context: Context, uri: Uri): PickedVideo {
    val resolver = context.contentResolver
    // Keep access so the background upload can still read it.
    runCatching { resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    var name: String? = null
    var size: Long? = null
    runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                name = c.getString(0)
                size = c.getLong(1).takeIf { it > 0 }
            }
        }
    }
    if (size == null) {
        size = runCatching { resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } }.getOrNull()?.takeIf { it > 0 }
    }
    val duration = runCatching {
        MediaMetadataRetriever().run {
            try {
                setDataSource(context, uri)
                extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.div(1000.0)
            } finally {
                release()
            }
        }
    }.getOrNull()
    val mime = resolver.getType(uri) ?: "video/mp4"
    val ext = if (mime == "video/quicktime") ".mov" else ".mp4"
    return PickedVideo(
        uri = uri.toString(),
        displayName = (name ?: "video$ext").take(120),
        mimeType = mime,
        sizeBytes = size,
        durationSeconds = duration
    )
}

// --- playing ---------------------------------------------------------------------------

@OptIn(UnstableApi::class)
@Composable
actual fun EditVideoPlayer(url: String, token: String?, modifier: Modifier) {
    val context = LocalContext.current
    // Private video: plain HTTP source with the Bearer header, deliberately not the shared reels cache.
    val player = remember(url, token) {
        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .apply { if (token != null) setDefaultRequestProperties(mapOf("Authorization" to "Bearer $token")) }
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(http))
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(url))
                prepare()
                playWhenReady = true
            }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(
        modifier = modifier,
        factory = { PlayerView(it).apply { this.player = player; useController = true } },
        update = { it.player = player }
    )
}

// --- scheduling ------------------------------------------------------------------------

class AndroidEditJobScheduler(private val context: Context) : EditJobScheduler {
    override val isSupported = true

    override fun start(promptId: String, title: String?, video: PickedVideo, style: EditStyleHint?) {
        val localId = "upload-" + UUID.randomUUID().toString()
        val request = OneTimeWorkRequestBuilder<EditJobWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .setInputData(
                workDataOf(
                    EditJobWorker.KEY_PROMPT_ID to promptId,
                    EditJobWorker.KEY_TITLE to (title ?: "Your video"),
                    EditJobWorker.KEY_URI to video.uri,
                    EditJobWorker.KEY_NAME to video.displayName,
                    EditJobWorker.KEY_MIME to video.mimeType,
                    EditJobWorker.KEY_SIZE to (video.sizeBytes ?: -1L),
                    EditJobWorker.KEY_LOCAL_ID to localId,
                    EditJobWorker.KEY_STYLE_TITLE to style?.title,
                    EditJobWorker.KEY_STYLE_NOTES to style?.notes?.take(EditStyleHint.MAX_NOTES),
                    EditJobWorker.KEY_STYLE_REF to style?.referenceUrl
                )
            )
            .addTag("ai_video_edit")
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(localId, ExistingWorkPolicy.KEEP, request)
    }
}

// --- saving & sharing --------------------------------------------------------------------

/**
 * Downloads the finished MP4 from its signed `download_url` (no header needed)
 * into the gallery (Movies/Helios) or into the cache for sharing.
 */
class AndroidEditMediaActions(
    private val context: Context,
    private val http: HttpClient
) : EditMediaActions {

    override suspend fun saveToGallery(job: EditJob): String = withContext(Dispatchers.IO) {
        val url = job.video?.downloadUrl ?: return@withContext "This video isn't ready to save yet"
        val name = fileName(job)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Helios")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val item = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext "Couldn't save the video"
            val ok = runCatching { resolver.openOutputStream(item)?.use { download(url, it) } ?: false }.getOrDefault(false)
            if (!ok) {
                resolver.delete(item, null, null)
                return@withContext "Couldn't download the video. Try again."
            }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(item, values, null, null)
            "Saved to your gallery (Movies/Helios)"
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Helios")
            val ok = runCatching {
                dir.mkdirs()
                File(dir, name).outputStream().use { download(url, it) }
            }.getOrDefault(false)
            if (ok) "Saved to Movies/Helios" else "Allow storage access to save videos on this phone"
        }
    }

    override suspend fun share(job: EditJob) {
        val url = job.video?.downloadUrl ?: return
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "edits").apply { mkdirs() }
            // Keep only the latest shared file: these are private videos.
            dir.listFiles()?.forEach { it.delete() }
            File(dir, fileName(job)).also { f -> f.outputStream().use { download(url, it) } }
        }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".provider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share video").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private suspend fun download(url: String, out: OutputStream): Boolean {
        var ok = false
        http.prepareGet(url).execute { res ->
            if (res.status.isSuccess()) {
                res.bodyAsChannel().copyTo(out)
                ok = true
            }
        }
        return ok
    }

    private fun fileName(job: EditJob): String {
        val base = job.title.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifBlank { "Helios edit" }.take(40)
        return "$base ${job.id.take(6)}.mp4"
    }
}

actual val editorPlatformModule: org.koin.core.module.Module = org.koin.dsl.module {
    single<EditJobScheduler> { AndroidEditJobScheduler(androidContext().applicationContext) }
    single<EditMediaActions> {
        AndroidEditMediaActions(
            androidContext().applicationContext,
            createEditorHttpClient()
        )
    }
}
