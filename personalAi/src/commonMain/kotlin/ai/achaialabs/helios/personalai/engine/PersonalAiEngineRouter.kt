package ai.achaialabs.helios.personalai.engine

import ai.achaialabs.helios.personalai.data.PersonalContextRepository
import ai.achaialabs.helios.personalai.model.AiEngineMode
import ai.achaialabs.helios.personalai.model.EngineKind
import ai.achaialabs.helios.personalai.model.PersonalizationRequest
import ai.achaialabs.helios.personalai.model.PersonalizedPrompt
import kotlinx.coroutines.CancellationException

/**
 * The single entry point for personalisation:
 *
 * 1. understand the request ([RequestAnalyzer])
 * 2. retrieve approved, relevant context ([ContextRetriever])
 * 3. run the engine for the selected mode
 * 4. return a ready-to-use prompt
 *
 * Privacy guarantees live here, not in the UI:
 * - OFFLINE never calls an online engine, even as a fallback.
 * - ONLINE is only used after the user consented; if it fails we fall back to
 *   offline engines (which never send anything).
 */
class PersonalAiEngineRouter(
    private val repository: PersonalContextRepository,
    private val onDevice: OnDeviceModelEngine,
    private val rules: LocalRulesEngine,
    private val online: GeminiOnlineEngine
) {
    suspend fun personalize(request: PersonalizationRequest): PersonalizedPrompt {
        val settings = repository.currentSettings()
        val analysis = RequestAnalyzer.analyze(request.task, request.basePrompt)
        val context = ContextRetriever.retrieve(
            analysis = analysis,
            items = repository.currentItems(),
            disabledCategories = settings.disabledCategories
        )

        if (settings.engineMode == AiEngineMode.ONLINE && settings.onlineConsentGiven) {
            try {
                return online.personalize(request, analysis, context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Status and error code only; never the request or context.
                println("HeliosPersonalAi: online failed: ${e::class.simpleName}: ${e.message?.take(240)}")
                val tag = when (e) {
                    is OnlineEngineException -> e.tag
                    else -> e::class.simpleName ?: "network"
                }
                return offline(request, analysis, context).copy(
                    notice = "Helios online isn't reachable right now ($tag), so I used offline mode instead."
                )
            }
        }
        return offline(request, analysis, context)
    }

    /**
     * Offline is the instant built-in engine: Helios' own rules plus the user's
     * key-point choices. The on-device model is slow on most phones, so it only
     * runs when the user asks for it with [polish].
     */
    private suspend fun offline(
        request: PersonalizationRequest,
        analysis: RequestAnalysis,
        context: List<ai.achaialabs.helios.personalai.model.ContextItem>
    ): PersonalizedPrompt = rules.personalize(request, analysis, context)

    /** Rewrites [current] with the on-device model; null if it's unavailable or the rewrite isn't better. */
    suspend fun polish(request: PersonalizationRequest, current: PersonalizedPrompt): PersonalizedPrompt? {
        if (!onDevice.isAvailable()) return null
        val text = onDevice.polish(current.prompt, fromLibrary = !request.basePrompt.isNullOrBlank()) ?: return null
        return current.copy(prompt = text, engine = EngineKind.ON_DEVICE_MODEL)
    }

    /** Whether the on-device model is installed (enables "Polish with Gemma"). */
    suspend fun offlineEngineKind(): EngineKind =
        if (onDevice.isAvailable()) EngineKind.ON_DEVICE_MODEL else EngineKind.LOCAL_RULES
}
