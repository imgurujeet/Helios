package ai.achaialabs.helios.heliosApp.ui.videos.reels

import ai.achaialabs.helios.heliosApp.editor.EditorFeature
import ai.achaialabs.helios.heliosApp.ad.AdManager
import ai.achaialabs.helios.heliosApp.ad.NativeAdState
import ai.achaialabs.helios.heliosApp.ad.RewardedAdState
import ai.achaialabs.helios.heliosApp.domain.model.EditStyleHint
import ai.achaialabs.helios.heliosApp.domain.model.FeedMedia
import ai.achaialabs.helios.heliosApp.domain.model.Prompt
import ai.achaialabs.helios.heliosApp.domain.model.Tool
import ai.achaialabs.helios.heliosApp.domain.repository.EditorRepository
import ai.achaialabs.helios.heliosApp.editor.EditJobScheduler
import ai.achaialabs.helios.heliosApp.domain.service.AdFreeAccessManager
import ai.achaialabs.helios.heliosApp.domain.usecase.GetPremiumStatusUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.ObserveToolsUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.SyncToolsUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.ToggleLikeUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.video.LoadMoreVideoPromptsUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.video.ObserveVideoPromptsUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.video.RefreshVideoPromptsUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.ObservePromptByIdUseCase
import ai.achaialabs.helios.heliosApp.firebase.analytics.AnalyticsService
import ai.achaialabs.helios.heliosApp.firebase.remoteconfig.RemoteConfigService
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock

data class VideoReelsUiState(
    val videos: List<Prompt> = emptyList(),
    /** Index of the video the user tapped; null until the cached feed has loaded. */
    val initialIndex: Int? = null,
    val tools: List<Tool> = emptyList(),
    val isPro: Boolean = false,
    val isAdFreeActive: Boolean = false,
    val adFreeMinutes: Int = 0,
    val revealedIds: Set<String> = emptySet(),
    val rewardedAdState: RewardedAdState = RewardedAdState.Idle,
    val showAds: Boolean = true,
    val nativeAdState: NativeAdState = NativeAdState.Idle,
    val isPaginating: Boolean = false,
    /** Videos whose style can be applied to the user's own clip (AI video editor). */
    val editableIds: Set<String> = emptySet(),
)

/** Who may use "Create with this style": the same rule as the Instructions guide. */
enum class EditAccess { Allowed, NeedsUnlock, NeedsPro }

class VideoReelsViewModel(
    observeVideoPrompts: ObserveVideoPromptsUseCase,
    private val refreshVideoPrompts: RefreshVideoPromptsUseCase,
    private val observePromptById: ObservePromptByIdUseCase,
    private val loadMoreVideoPrompts: LoadMoreVideoPromptsUseCase,
    private val toggleLikeUseCase: ToggleLikeUseCase,
    observeToolsUseCase: ObserveToolsUseCase,
    private val syncToolsUseCase: SyncToolsUseCase,
    getPremiumStatus: GetPremiumStatusUseCase,
    private val adManager: AdManager,
    private val adFreeAccessManager: AdFreeAccessManager,
    remoteConfigService: RemoteConfigService,
    private val analytics: AnalyticsService,
    private val editorRepository: EditorRepository,
    private val editJobScheduler: EditJobScheduler,
) : ViewModel() {

    /** Ids already sent to the editor's availability check (the repository caches answers). */
    private val checkedEditIds = mutableSetOf<String>()

    private val _uiState = MutableStateFlow(
        VideoReelsUiState(adFreeMinutes = remoteConfigService.getRewardedAdFreeMinutes())
    )
    val uiState = _uiState.asStateFlow()

    private var startPromptId: String? = null
    private var hasReachedEnd = false
    private var isLoadingMore = false
    /** Size of the cached feed alone (without a pinned start video), for paging. */
    private var feedSize = 0

    /**
     * The tapped prompt, observed directly. A video opened from Home may not be in the cached
     * Videos feed yet, so it is shown first and the feed continues after it.
     */
    private val startPrompt = MutableStateFlow<StartLookup>(StartLookup.Pending)

    private sealed interface StartLookup {
        data object Pending : StartLookup
        data class Done(val prompt: Prompt?) : StartLookup
    }

    init {
        combine(observeVideoPrompts(), startPrompt) { feed, start ->
            feedSize = feed.size
            val pinned = (start as? StartLookup.Done)?.prompt
            if (pinned == null || feed.any { it.id == pinned.id }) feed
            else listOf(pinned) + feed
        }
            .onEach { videos ->
                _uiState.update { state ->
                    state.copy(
                        videos = videos,
                        initialIndex = state.initialIndex ?: resolveStartIndex(videos)
                    )
                }
                checkEditable(videos)
            }
            .launchIn(viewModelScope)

        observeToolsUseCase()
            .onEach { tools -> _uiState.update { it.copy(tools = tools) } }
            .launchIn(viewModelScope)
        viewModelScope.launch { syncToolsUseCase() }

        getPremiumStatus()
            .onEach { isPro -> _uiState.update { it.copy(isPro = isPro, showAds = !isPro) } }
            .launchIn(viewModelScope)

        // Same rewarded-ad setup as the prompt detail screen.
        adManager.rewardedAdState
            .onEach { ad -> _uiState.update { it.copy(rewardedAdState = ad) } }
            .launchIn(viewModelScope)
        adManager.nativeAdState
            .onEach { ad -> _uiState.update { it.copy(nativeAdState = ad) } }
            .launchIn(viewModelScope)
        uiState.map { it.isPro }
            .distinctUntilChanged()
            .onEach { isPro -> if (!isPro) adManager.preloadRewardedAd() }
            .launchIn(viewModelScope)

        adFreeAccessManager.adFreeUntil
            .onEach { until ->
                val active = until > Clock.System.now().toEpochMilliseconds()
                _uiState.update { it.copy(isAdFreeActive = active) }
            }
            .launchIn(viewModelScope)
    }

    /** Called once by the screen with the tapped video. */
    fun start(promptId: String) {
        if (startPromptId != null) return
        startPromptId = promptId
        observePromptById(promptId)
            .onEach { prompt -> startPrompt.value = StartLookup.Done(prompt) }
            .launchIn(viewModelScope)
        // Fills the feed if the Videos tab was never opened (respects the 5-minute freshness rule).
        viewModelScope.launch { refreshVideoPrompts(force = false) }
        _uiState.update { state ->
            state.copy(initialIndex = state.initialIndex ?: resolveStartIndex(state.videos))
        }
    }

    /** Needs both the tapped id and the cached list; falls back to the first video. */
    private fun resolveStartIndex(videos: List<Prompt>): Int? {
        val id = startPromptId ?: return null
        if (videos.isEmpty()) return null
        val index = videos.indexOfFirst { it.id == id }
        return when {
            index >= 0 -> index
            // Wait for the direct lookup before giving up on the tapped video.
            startPrompt.value is StartLookup.Pending -> null
            else -> 0
        }
    }

    /** Loads the next page when the user is close to the last cached video. */
    fun onVideoVisible(index: Int) {
        val state = _uiState.value
        state.videos.getOrNull(index)?.let {
            analytics.logEvent("video_viewed", mapOf("prompt_id" to it.id))
        }
        if (index < state.videos.size - 3 || isLoadingMore || hasReachedEnd) return

        isLoadingMore = true
        viewModelScope.launch {
            _uiState.update { it.copy(isPaginating = true) }
            loadMoreVideoPrompts(loadedCount = feedSize)
                .onSuccess { isEnd -> hasReachedEnd = isEnd }
            _uiState.update { it.copy(isPaginating = false) }
            isLoadingMore = false
        }
    }

    fun onLikeClick(promptId: String) {
        analytics.logEvent("video_liked", mapOf("prompt_id" to promptId))
        viewModelScope.launch { toggleLikeUseCase(promptId) }
    }

    fun onInstructionsOpened(promptId: String) {
        analytics.logEvent("video_instructions_opened", mapOf("prompt_id" to promptId))
    }

    /**
     * Unlocks the guide of a free video, mirroring PromptDetailViewModel.revealPrompt:
     * Pro or active ad-free time -> open; otherwise show a rewarded ad, which also grants
     * the ad-free minutes. Premium videos are handled by the gate (Pro only).
     */
    fun revealGuide(promptId: String) {
        val state = _uiState.value
        // Videos: one ad per new video prompt. The ad-free timer doesn't skip it (Pro does).
        if (state.isPro) {
            unlock(promptId)
            return
        }

        when (state.rewardedAdState) {
            RewardedAdState.Loaded -> adManager.showRewardedAd {
                viewModelScope.launch {
                    adFreeAccessManager.grantRewardedAdFreeAccess()
                    unlock(promptId)
                }
            }

            // Ad is loading or already on screen: the gate shows a spinner / ignores taps.
            RewardedAdState.Loading, RewardedAdState.Showing -> Unit

            // Nothing loaded yet: start loading so the button shows a spinner, not a dead tap.
            RewardedAdState.Idle -> adManager.preloadRewardedAd()

            // No ad available: don't punish the user, open it and try loading an ad again.
            is RewardedAdState.Error -> {
                unlock(promptId)
                adManager.preloadRewardedAd()
            }
        }
    }

    /** One batch request per new page of videos; failures just hide the button. */
    private fun checkEditable(videos: List<Prompt>) {
        if (!EditorFeature.RELEASED || !editorRepository.isEnabled || !editJobScheduler.isSupported) return
        val fresh = videos.map { it.id }.filter { it !in checkedEditIds }
        if (fresh.isEmpty()) return
        checkedEditIds += fresh
        viewModelScope.launch {
            val available = editorRepository.availablePromptIds(fresh)
            if (available.isNotEmpty()) _uiState.update { it.copy(editableIds = it.editableIds + available) }
            // Not signed in yet (or offline): let a later page try these again.
            if (available.isEmpty()) checkedEditIds -= fresh.toSet()
        }
    }

    /**
     * The single lock rule for AI editing. Open to every user for now (the editor's
     * daily quota still applies). To gate it again, return NeedsPro / NeedsUnlock here.
     */
    @Suppress("UNUSED_PARAMETER")
    fun editAccess(prompt: Prompt): EditAccess = EditAccess.Allowed

    /** What the editor needs to copy this reel's style when no admin style is linked. */
    fun styleHint(prompt: Prompt): EditStyleHint {
        val guide = prompt.videoGuide
        val notes = buildString {
            fun add(label: String?, text: String?) {
                val t = text?.trim().orEmpty()
                if (t.isEmpty()) return
                if (isNotEmpty()) append("\n\n")
                if (label != null) append(label).append(": ")
                append(t)
            }
            add(null, guide?.summary)
            add(null, prompt.content.description)
            add("What the reel shows", prompt.content.promptText)
            guide?.tips?.takeIf { it.isNotEmpty() }?.let { add("Tips", it.joinToString("; ")) }
            guide?.steps?.takeIf { it.isNotEmpty() }?.let { steps ->
                add("Steps", steps.joinToString("; ") { step ->
                    buildString {
                        append(step.title).append(": ").append(step.description)
                        step.prompt?.let { append(" (prompt: ").append(it).append(')') }
                    }
                })
            }
        }.take(EditStyleHint.MAX_NOTES)
        return EditStyleHint(
            title = prompt.content.title,
            notes = notes.ifBlank { null },
            referenceUrl = (prompt.media as? FeedMedia.Video)?.videoUrl
        )
    }

    fun onCreateWithStyle(promptId: String) {
        analytics.logEvent("video_edit_opened", mapOf("prompt_id" to promptId))
    }

    private fun unlock(promptId: String) {
        analytics.logEvent("video_instructions_unlocked", mapOf("prompt_id" to promptId))
        _uiState.update { it.copy(revealedIds = it.revealedIds + promptId) }
    }
}
