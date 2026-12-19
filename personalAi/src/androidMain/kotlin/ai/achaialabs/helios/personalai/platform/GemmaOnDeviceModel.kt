package ai.achaialabs.helios.personalai.platform

import ai.achaialabs.helios.personalai.engine.ModelDownloadState
import ai.achaialabs.helios.personalai.engine.OnDeviceModel
import ai.achaialabs.helios.personalai.engine.OnDeviceModelInfo
import ai.achaialabs.helios.personalai.engine.OnDeviceModelStatus
import android.content.Context
import android.util.Log
import android.net.Uri
import android.provider.OpenableColumns
import android.os.StatFs
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Gemma 3 1B (int4) running fully on the phone through LiteRT-LM.
 *
 * The ~584 MB model file is not bundled with the app: it is downloaded once
 * from [modelUrl] into app-private storage (resumable), and can be removed
 * again to free space. Inference runs on the CPU so it works on any arm64 phone.
 */
class GemmaOnDeviceModel(
    private val context: Context,
    private val modelUrl: String
) : OnDeviceModel {

    private val dir = File(context.filesDir, "models")
    private val modelFile = File(dir, MODEL_FILE_NAME)
    private val partFile = File(dir, "$MODEL_FILE_NAME.part")

    private val engineLock = Mutex()
    private var engine: Engine? = null

    @Volatile
    private var downloading = false

    override suspend fun status(): OnDeviceModelStatus = when {
        modelFile.isFile && modelFile.length() > 0 -> OnDeviceModelStatus.AVAILABLE
        downloading -> OnDeviceModelStatus.DOWNLOADING
        modelUrl.isBlank() -> OnDeviceModelStatus.UNAVAILABLE
        // Only offer the download when the file is really there, so people never hit a server error.
        isHosted() -> OnDeviceModelStatus.DOWNLOADABLE
        else -> OnDeviceModelStatus.UNAVAILABLE
    }

    /** Remembered once found; re-checked on the next status() call if not (e.g. offline). */
    @Volatile
    private var hosted = false

    private suspend fun isHosted(): Boolean {
        if (hosted) return true
        hosted = withContext(Dispatchers.IO) {
            runCatching {
                val c = (URL(modelUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "HEAD"
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    instanceFollowRedirects = true
                }
                try { c.responseCode in 200..299 } finally { c.disconnect() }
            }.getOrDefault(false)
        }
        return hosted
    }

    override suspend fun info() = OnDeviceModelInfo(name = "Gemma 3 1B", sizeMb = APPROX_SIZE_MB, removable = true)

    override fun download(): Flow<ModelDownloadState> = flow {
        if (modelFile.isFile) {
            emit(ModelDownloadState.Completed)
            return@flow
        }
        if (modelUrl.isBlank()) {
            emit(ModelDownloadState.Failed("The offline model isn't available yet"))
            return@flow
        }
        downloading = true
        try {
            dir.mkdirs()
            emit(ModelDownloadState.Started)

            var existing = if (partFile.isFile) partFile.length() else 0L
            val connection = (URL(modelUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                if (existing > 0) setRequestProperty("Range", "bytes=$existing-")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) throw IOException(
                    if (code in 400..499) "the model isn't available to download yet"
                    else "the download server is busy, please try again later"
                )
                // Server ignored the Range request: start over.
                if (code != HttpURLConnection.HTTP_PARTIAL && existing > 0) {
                    partFile.delete()
                    existing = 0L
                }
                val remaining = connection.contentLengthLong
                val total = if (remaining > 0) existing + remaining else -1L

                val needed = (if (remaining > 0) remaining else APPROX_SIZE_MB * MB) + 64 * MB
                if (StatFs(dir.path).availableBytes < needed) {
                    throw IOException("Not enough free storage. About ${needed / MB} MB is needed.")
                }

                var done = existing
                var lastEmit = 0L
                connection.inputStream.use { input ->
                    FileOutputStream(partFile, existing > 0).use { output ->
                        val buffer = ByteArray(256 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            done += read
                            if (done - lastEmit >= 2 * MB) {
                                lastEmit = done
                                emit(ModelDownloadState.Progress(done, total))
                            }
                        }
                    }
                }
                if (total > 0 && done < total) throw IOException("Download was interrupted")
                if (!partFile.renameTo(modelFile)) throw IOException("Couldn't save the model")
                emit(ModelDownloadState.Completed)
            } finally {
                connection.disconnect()
            }
        } catch (e: IOException) {
            // The partial file is kept, so the next attempt resumes.
            emit(ModelDownloadState.Failed(e.message ?: "Network error"))
        } finally {
            downloading = false
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun generate(prompt: String): String = withContext(Dispatchers.Default) {
        engineLock.withLock {
            // Loads the model once per app session. The GPU is usually several times
            // faster on phones; if this phone's GPU can't run it, fall back to the CPU.
            val engine = engine ?: (openEngine(Backend.GPU()) ?: openEngine(Backend.CPU())
                ?: error("couldn't load the offline model")).also { engine = it }
            engine.createConversation(
                ConversationConfig(
                    samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.7)
                )
            ).use { conversation ->
                conversation.sendMessage(prompt).toString()
            }
        }
    }

    private fun openEngine(backend: Backend): Engine? {
        val candidate = Engine(
            EngineConfig(
                modelPath = modelFile.absolutePath,
                backend = backend,
                cacheDir = context.cacheDir.absolutePath
            )
        )
        return try {
            candidate.initialize()
            Log.i(TAG, "Offline model loaded on ${backend.name}")
            candidate
        } catch (e: Throwable) {
            Log.w(TAG, "Offline model couldn't load on ${backend.name}: ${e.message}")
            runCatching { candidate.close() }
            null
        }
    }

    override suspend fun storageBytes(): Long = withContext(Dispatchers.IO) {
        (if (modelFile.isFile) modelFile.length() else 0L) + (if (partFile.isFile) partFile.length() else 0L)
    }

    override val canImport: Boolean get() = true

    /** Imports a .litertlm file the user downloaded themselves (e.g. from Hugging Face). */
    override fun importFrom(source: String): Flow<ModelDownloadState> = flow {
        val uri = Uri.parse(source)
        val resolver = context.contentResolver
        var name = ""
        var size = -1L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                name = c.getString(0).orEmpty()
                if (!c.isNull(1)) size = c.getLong(1)
            }
        }
        if (!name.endsWith(".litertlm", ignoreCase = true)) {
            emit(ModelDownloadState.Failed("pick a .litertlm model file (for example $MODEL_FILE_NAME)"))
            return@flow
        }
        if (size in 0 until 50 * MB) {
            emit(ModelDownloadState.Failed("that file is too small to be a model"))
            return@flow
        }
        downloading = true
        try {
            dir.mkdirs()
            if (size > 0 && StatFs(dir.path).availableBytes < size + 64 * MB) {
                throw IOException("not enough free storage. About ${size / MB} MB is needed.")
            }
            emit(ModelDownloadState.Started)
            partFile.delete()
            var done = 0L
            var lastEmit = 0L
            val input = resolver.openInputStream(uri) ?: throw IOException("couldn't open the file")
            input.use { inp ->
                FileOutputStream(partFile).use { out ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = inp.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        done += read
                        if (done - lastEmit >= 4 * MB) {
                            lastEmit = done
                            emit(ModelDownloadState.Progress(done, size))
                        }
                    }
                }
            }
            engineLock.withLock {
                runCatching { engine?.close() }
                engine = null
            }
            modelFile.delete()
            if (!partFile.renameTo(modelFile)) throw IOException("couldn't save the model")
            emit(ModelDownloadState.Completed)
        } catch (e: IOException) {
            partFile.delete()
            emit(ModelDownloadState.Failed(e.message ?: "import failed"))
        } finally {
            downloading = false
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun delete() {
        engineLock.withLock {
            runCatching { engine?.close() }
            engine = null
        }
        withContext(Dispatchers.IO) {
            modelFile.delete()
            partFile.delete()
        }
    }

    companion object {
        private const val TAG = "HeliosGemma"
        const val MODEL_FILE_NAME = "gemma3-1b-it-int4.litertlm"
        private const val APPROX_SIZE_MB = 584
        private const val MB = 1024L * 1024L
    }
}

/**
 * Picks the best offline model on this phone: Gemini Nano when Android
 * provides it (no app download needed), otherwise the downloadable Gemma.
 */
class AndroidOnDeviceModel(
    private val nano: OnDeviceModel,
    private val gemma: OnDeviceModel
) : OnDeviceModel {

    private suspend fun active(): OnDeviceModel {
        // A Gemma the user already downloaded keeps working even on Nano phones.
        if (gemma.status() == OnDeviceModelStatus.AVAILABLE) return gemma
        return when (nano.status()) {
            OnDeviceModelStatus.UNAVAILABLE -> gemma
            else -> nano
        }
    }

    override suspend fun status() = active().status()
    override fun download(): Flow<ModelDownloadState> = flow { emitAll(active().download()) }
    override suspend fun generate(prompt: String) = active().generate(prompt)
    override suspend fun info() = active().info()
    override suspend fun delete() = gemma.delete()
    override suspend fun storageBytes() = gemma.storageBytes()
    override val canImport: Boolean get() = gemma.canImport
    override fun importFrom(source: String) = gemma.importFrom(source)
}
