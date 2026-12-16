package ai.achaialabs.helios.heliosApp.ui.videos

import ai.achaialabs.helios.heliosApp.ad.AdManager
import ai.achaialabs.helios.heliosApp.ad.NativeAdState
import ai.achaialabs.helios.heliosApp.domain.usecase.GetPremiumStatusUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.video.LoadMoreVideoPromptsUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.video.ObserveVideoPromptsUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.video.RefreshVideoPromptsUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.video.SyncVideoRealtimeUseCase
import ai.achaialabs.helios.heliosApp.firebase.analytics.AnalyticsService
import ai.achaialabs.helios.heliosApp.ui.mapper.toUi
import ai.achaialabs.helios.heliosApp.ui.model.PromptUi
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VideosUiState(
    /** True only while there is nothing cached yet and the first fetch is running. */
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isPaginating: Boolean = false,
    val videos: List<PromptUi> = emptyList(),
    /** The last network call failed; the cached list is shown. */
    val isOffline: Boolean = false,
    val showAds: Boolean = true,
    val adPositions: Set<Int> = emptySet(),
    val nativeAdState: NativeAdState = NativeAdState.Idle,
)

/**
 * Videos tab, offline first:
 * Room is the single source of truth -> the cached grid shows instantly,
 * then the first page refreshes in the background when older than 5 minutes,
 * and realtime keeps it in sync with backend uploads while the tab is open.
 */
class VideosViewModel(
    observeVideoPrompts: ObserveVideoPromptsUseCase,
    private val refreshVideoPrompts: RefreshVideoPromptsUseCase,
    private val loadMoreVideoPrompts: LoadMoreVideoPromptsUseCase,
    private val syncVideoRealtime: SyncVideoRealtimeUseCase,
    getPremiumStatus: GetPremiumStatusUseCase,
    adManager: AdManager,
    private val analytics: AnalyticsService,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VideosUiState())
    val uiState = _uiState.asStateFlow()

    private var hasReachedEnd = false
    private var isLoadingMore = false
    private val adPositions = mutableSetOf<Int>()

    init {
        observeVideoPrompts()
            .onEach { prompts ->
                val videos = prompts.map { it.toUi() }
                _uiState.update { state ->
                    state.copy(
                        videos = videos,
                        isLoading = state.isLoading && videos.isEmpty(),
                        adPositions = if (state.showAds) ensureAdPositions(videos.size) else emptySet()
                    )
                }
            }
            .launchIn(viewModelScope)

        getPremiumStatus()
            .onEach { isPro ->
                _uiState.update { state ->
                    state.copy(
                        showAds = !isPro,
                        adPositions = if (!isPro) ensureAdPositions(state.videos.size) else emptySet()
                    )
                }
            }
            .launchIn(viewModelScope)

        adManager.nativeAdState
            .onEach { ad -> _uiState.update { it.copy(nativeAdState = ad) } }
            .launchIn(viewModelScope)

        viewModelScope.launch { syncVideoRealtime() }

        refresh(force = false)
    }

    /** Pull-to-refresh passes force = true; opening the tab uses the 5-minute freshness rule. */
    fun refresh(force: Boolean = true) {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = force) }
            val result = refreshVideoPrompts(force)
            if (result.isSuccess) hasReachedEnd = false
            _uiState.update {
                it.copy(
                    isRefreshing = false,
                    isLoading = false,
                    isOffline = result.isFailure
                )
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (isLoadingMore || hasReachedEnd || state.isLoading || state.videos.isEmpty()) return

        isLoadingMore = true
        viewModelScope.launch {
            _uiState.update { it.copy(isPaginating = true) }
            loadMoreVideoPrompts(loadedCount = state.videos.size)
                .onSuccess { isEnd -> hasReachedEnd = isEnd }
                .onFailure { _uiState.update { it.copy(isOffline = true) } }
            _uiState.update { it.copy(isPaginating = false) }
            isLoadingMore = false
        }
    }

    fun onVideoOpened(promptId: String) {
        analytics.logEvent("video_opened", mapOf("prompt_id" to promptId))
    }

    /** Native ad after the 6th video, then every 6-10 videos (stable while scrolling). */
    private fun ensureAdPositions(total: Int): Set<Int> {
        if (adPositions.isEmpty()) adPositions += FIRST_AD_AFTER
        while (adPositions.last() < total) {
            adPositions += adPositions.last() + (MIN_AD_GAP..MAX_AD_GAP).random()
        }
        return adPositions.filter { it < total }.toSet()
    }

    private companion object {
        const val FIRST_AD_AFTER = 6
        const val MIN_AD_GAP = 6
        const val MAX_AD_GAP = 10
    }
}
