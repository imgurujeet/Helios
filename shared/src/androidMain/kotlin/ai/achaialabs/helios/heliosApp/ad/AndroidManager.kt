package ai.achaialabs.helios.heliosApp.ad

import ai.achaialabs.helios.BuildKonfig
import ai.achaialabs.helios.heliosApp.ActivityProvider
import android.Manifest
import android.content.Context
import android.util.Log
import androidx.annotation.RequiresPermission
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class AndroidAdManager(
    private val context: Context
) : AdManager {

    private var rewardedAd: RewardedAd? = null

    private var nativeAd: NativeAd? = null
    private val _rewardedAdState =
        MutableStateFlow<RewardedAdState>(
            RewardedAdState.Idle
        )

    override val rewardedAdState =
        _rewardedAdState.asStateFlow()

    private val _nativeAdState =
        MutableStateFlow<NativeAdState>(
            NativeAdState.Idle
        )

    override val nativeAdState =
        _nativeAdState.asStateFlow()


    override fun preloadRewardedAd() {

        if (rewardedAd != null) return

        _rewardedAdState.value =
            RewardedAdState.Loading

        RewardedAd.load(
            context,
            //"ca-app-pub-3940256099942544/5224354917",
            BuildKonfig.REWARDED_AD_UNIT_ID,
            AdRequest.Builder().build(),

            object : RewardedAdLoadCallback() {

                override fun onAdLoaded(
                    ad: RewardedAd
                ) {

                    rewardedAd = ad

                    _rewardedAdState.value =
                        RewardedAdState.Loaded
                }

                override fun onAdFailedToLoad(
                    error: LoadAdError
                ) {

                    rewardedAd = null

                    _rewardedAdState.value =
                        RewardedAdState.Error(
                            error.message
                        )
                }
            }
        )
    }

    override fun showRewardedAd(
        onRewardEarned: () -> Unit
    ) {

        val activity =
            ActivityProvider.currentActivity ?: return

        val ad = rewardedAd ?: return

        _rewardedAdState.value =
            RewardedAdState.Showing

        ad.show(activity) {

            onRewardEarned()

            rewardedAd = null

            _rewardedAdState.value =
                RewardedAdState.Idle

            preloadRewardedAd()
        }
    }



    @RequiresPermission(Manifest.permission.INTERNET)
    override fun preloadNativeAd() {

        if (nativeAd != null) return

        _nativeAdState.value =
            NativeAdState.Loading

        val adLoader = AdLoader.Builder(
            context,
            //"ca-app-pub-3940256099942544/2247696110",
            BuildKonfig.NATIVE_AD_UNIT_ID
        )
            .forNativeAd { ad ->

                nativeAd?.destroy()

                nativeAd = ad

                _nativeAdState.value =
                    NativeAdState.Loaded
            }
            .withAdListener(
                object : AdListener() {

                    override fun onAdFailedToLoad(
                        error: LoadAdError
                    ) {


                        _nativeAdState.value =
                            NativeAdState.Error(
                                error.message
                            )
                    }
                }
            )
            .build()

        adLoader.loadAd(
            AdRequest.Builder().build()
        )
    }


    // --- Interstitial (video) -------------------------------------------------

    private var interstitialAd: InterstitialAd? = null
    private var interstitialLoading = false

    override fun preloadInterstitialAd() {
        val unitId = BuildKonfig.INTERSTITIAL_AD_UNIT_ID
        if (unitId.isBlank() || interstitialAd != null || interstitialLoading) return
        interstitialLoading = true
        InterstitialAd.load(
            context,
            unitId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialLoading = false
                    interstitialAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialLoading = false
                    interstitialAd = null
                    Log.w("AdManager", "Interstitial failed to load: ${error.message}")
                }
            }
        )
    }

    override fun showInterstitialAd(onDismissed: () -> Unit): Boolean {
        val activity = ActivityProvider.currentActivity ?: return false
        val ad = interstitialAd ?: run { preloadInterstitialAd(); return false }
        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                onDismissed()
                preloadInterstitialAd()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                onDismissed()
                preloadInterstitialAd()
            }
        }
        ad.show(activity)
        return true
    }

    override fun clear() {

        rewardedAd = null
        interstitialAd = null

        nativeAd?.destroy()
        nativeAd = null
    }

    override fun getNativeAd(): NativeAd? {
        return nativeAd
    }
}