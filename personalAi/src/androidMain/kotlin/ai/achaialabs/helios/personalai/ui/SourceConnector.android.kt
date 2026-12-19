package ai.achaialabs.helios.personalai.ui

import ai.achaialabs.helios.personalai.model.ContextSource
import ai.achaialabs.helios.personalai.model.SourceDocument
import ai.achaialabs.helios.personalai.platform.GoogleApiFetcher
import ai.achaialabs.helios.personalai.platform.GoogleScopes
import android.app.Activity
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.auth.api.identity.Identity
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

private const val MAX_DOC_CHARS = 200_000
private const val MAX_FILES = 10

@Composable
actual fun rememberContextSourceConnector(
    onStarted: (ContextSource) -> Unit,
    onImported: (ContextSource, List<SourceDocument>) -> Unit,
    onFailed: (ContextSource, String) -> Unit
): ContextSourceConnector {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fetcher: GoogleApiFetcher = koinInject()

    val started by rememberUpdatedState(onStarted)
    val imported by rememberUpdatedState(onImported)
    val failed by rememberUpdatedState(onFailed)

    var pendingGoogleSource by remember { mutableStateOf<ContextSource?>(null) }

    fun fetchGoogle(source: ContextSource, token: String) = scope.launch {
        runCatching { fetcher.fetch(source, token) }
            .onSuccess { imported(source, it) }
            .onFailure { failed(source, it.message ?: "Couldn't read ${source.title}") }
    }

    // Google's own consent screen, shown when access hasn't been granted yet.
    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val source = pendingGoogleSource ?: return@rememberLauncherForActivityResult
        pendingGoogleSource = null
        if (result.resultCode != Activity.RESULT_OK) {
            failed(source, "Permission not granted")
            return@rememberLauncherForActivityResult
        }
        val token = runCatching {
            Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(result.data).accessToken
        }.getOrNull()
        if (token == null) failed(source, "Permission not granted") else fetchGoogle(source, token)
    }

    val documentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        started(ContextSource.DOCUMENT)
        scope.readAndImport(ContextSource.DOCUMENT, uris.take(MAX_FILES), imported, failed) { uri ->
            readText(context, uri)
        }
    }

    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_FILES)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        started(ContextSource.PHOTO)
        scope.readAndImport(ContextSource.PHOTO, uris, imported, failed) { uri ->
            // On-device text recognition (business cards, flyers, notes).
            val text = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                .process(InputImage.fromFilePath(context, uri))
                .await()
                .text
            SourceDocument(ContextSource.PHOTO, "", text)
        }
    }

    return remember(context) {
        object : ContextSourceConnector {
            override val supported = ContextSource.entries.toSet() - ContextSource.MANUAL

            override fun connect(source: ContextSource) {
                when (source) {
                    ContextSource.DOCUMENT -> documentLauncher.launch(
                        arrayOf("text/plain", "text/markdown", "text/csv", "text/html", "application/json")
                    )
                    ContextSource.PHOTO -> photoLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                    ContextSource.GMAIL, ContextSource.CALENDAR, ContextSource.DRIVE -> {
                        started(source)
                        scope.launch {
                            runCatching {
                                Identity.getAuthorizationClient(context)
                                    .authorize(GoogleScopes.request(source))
                                    .await()
                            }.onSuccess { auth ->
                                val token = auth.accessToken
                                val pending = auth.pendingIntent
                                if (auth.hasResolution() && pending != null) {
                                    pendingGoogleSource = source
                                    consentLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                                } else if (token != null) {
                                    fetchGoogle(source, token)
                                } else {
                                    failed(source, "Permission not granted")
                                }
                            }.onFailure {
                                failed(source, it.message ?: "Couldn't connect to Google")
                            }
                        }
                    }
                    ContextSource.MANUAL -> Unit
                }
            }
        }
    }
}

private fun CoroutineScope.readAndImport(
    source: ContextSource,
    uris: List<Uri>,
    onImported: (ContextSource, List<SourceDocument>) -> Unit,
    onFailed: (ContextSource, String) -> Unit,
    read: suspend (Uri) -> SourceDocument
) = launch {
    val docs = withContext(Dispatchers.IO) { uris.mapNotNull { runCatching { read(it) }.getOrNull() } }
    if (docs.isEmpty()) onFailed(source, "Couldn't read the selected files")
    else onImported(source, docs.filter { it.text.isNotBlank() || it.title.isNotBlank() })
}

private fun readText(context: Context, uri: Uri): SourceDocument {
    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        .orEmpty()
        .substringBeforeLast('.')
    val text = context.contentResolver.openInputStream(uri)?.use { input ->
        input.bufferedReader().readText().take(MAX_DOC_CHARS)
    }.orEmpty()
    return SourceDocument(ContextSource.DOCUMENT, name, text)
}
