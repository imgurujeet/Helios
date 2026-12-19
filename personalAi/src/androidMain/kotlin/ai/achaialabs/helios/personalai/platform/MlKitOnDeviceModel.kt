package ai.achaialabs.helios.personalai.platform

import ai.achaialabs.helios.personalai.engine.ModelDownloadState
import ai.achaialabs.helios.personalai.engine.OnDeviceModel
import ai.achaialabs.helios.personalai.engine.OnDeviceModelInfo
import ai.achaialabs.helios.personalai.engine.OnDeviceModelStatus
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Gemini Nano through the ML Kit GenAI Prompt API (AICore). Available on
 * supported devices only; everything runs on the phone. When it isn't
 * available the router silently uses the local rules engine instead.
 */
class MlKitOnDeviceModel : OnDeviceModel {

    private val model: GenerativeModel by lazy { Generation.getClient() }

    override suspend fun status(): OnDeviceModelStatus = runCatching {
        when (model.checkStatus()) {
            FeatureStatus.AVAILABLE -> OnDeviceModelStatus.AVAILABLE
            FeatureStatus.DOWNLOADABLE -> OnDeviceModelStatus.DOWNLOADABLE
            FeatureStatus.DOWNLOADING -> OnDeviceModelStatus.DOWNLOADING
            else -> OnDeviceModelStatus.UNAVAILABLE
        }
    }.getOrDefault(OnDeviceModelStatus.UNAVAILABLE)

    override suspend fun info() = OnDeviceModelInfo(name = "Gemini Nano")

    override fun download(): Flow<ModelDownloadState> =
        model.download()
            .map { status ->
                when (status) {
                    is DownloadStatus.DownloadStarted -> ModelDownloadState.Started
                    is DownloadStatus.DownloadProgress -> ModelDownloadState.Progress(status.totalBytesDownloaded)
                    is DownloadStatus.DownloadCompleted -> ModelDownloadState.Completed
                    is DownloadStatus.DownloadFailed -> ModelDownloadState.Failed(status.e.message ?: "Unknown error")
                }
            }
            .catch { emit(ModelDownloadState.Failed(it.message ?: "Unknown error")) }

    override suspend fun generate(prompt: String): String {
        val response = model.generateContent(
            generateContentRequest(TextPart(prompt)) {
                temperature = 0.4f
                topK = 16
            }
        )
        return response.candidates.firstOrNull()?.text.orEmpty()
    }
}
