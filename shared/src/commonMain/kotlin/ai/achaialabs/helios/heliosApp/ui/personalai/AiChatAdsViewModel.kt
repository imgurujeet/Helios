package ai.achaialabs.helios.heliosApp.ui.personalai

import ai.achaialabs.helios.heliosApp.ad.AdManager
import ai.achaialabs.helios.heliosApp.domain.service.AdFreeAccessManager
import ai.achaialabs.helios.heliosApp.domain.usecase.auth.GetCurrentUserUseCase
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Clock

/**
 * Ads in the Personal AI chat, for free users only (never for Pro, and not
 * while a rewarded ad-free window is active).
 *
 * - A native ad sits quietly under the latest reply.
 * - A video ad plays at a natural break: after every [REPLIES_PER_VIDEO]th
 *   finished reply, and never twice within [MIN_GAP_MS].
 */
class AiChatAdsViewModel(
    getCurrentUser: GetCurrentUserUseCase,
    adFreeAccess: AdFreeAccessManager,
    private val adManager: AdManager
) : ViewModel() {

    val showAds: StateFlow<Boolean> =
        combine(getCurrentUser(), adFreeAccess.isAdFreeActive) { user, adFree ->
            user?.isPro != true && !adFree
        }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        showAds
            .onEach { show ->
                if (show) {
                    adManager.preloadNativeAd()
                    adManager.preloadInterstitialAd()
                }
            }
            .launchIn(viewModelScope)
    }

    fun onReplyReady() {
        if (!showAds.value) return
        repliesSinceVideo++
        val now = Clock.System.now().toEpochMilliseconds()
        if (repliesSinceVideo < REPLIES_PER_VIDEO || now - lastVideoAt < MIN_GAP_MS) {
            adManager.preloadInterstitialAd()
            return
        }
        if (adManager.showInterstitialAd()) {
            repliesSinceVideo = 0
            lastVideoAt = now
        }
    }

    private companion object {
        const val REPLIES_PER_VIDEO = 3
        const val MIN_GAP_MS = 3 * 60_000L

        // Kept for the whole app session, so leaving and reopening the chat doesn't reset the pace.
        var repliesSinceVideo = 0
        var lastVideoAt = 0L
    }
}
