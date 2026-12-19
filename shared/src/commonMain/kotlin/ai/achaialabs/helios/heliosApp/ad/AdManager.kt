package ai.achaialabs.helios.heliosApp.ad

import kotlinx.coroutines.flow.StateFlow

interface AdManager {

    val rewardedAdState: StateFlow<RewardedAdState>

    val nativeAdState: StateFlow<NativeAdState>
    fun preloadRewardedAd()

    fun showRewardedAd(
        onRewardEarned: () -> Unit
    )

    fun preloadNativeAd()

    fun getNativeAd(): Any?

    fun clear()

    /** Full-screen (usually video) ad between natural breaks. No-op where unsupported. */
    fun preloadInterstitialAd() {}

    /**
     * Shows the interstitial if one is ready.
     * @return true if an ad is being shown; [onDismissed] runs when it closes.
     */
    fun showInterstitialAd(onDismissed: () -> Unit = {}): Boolean = false
}