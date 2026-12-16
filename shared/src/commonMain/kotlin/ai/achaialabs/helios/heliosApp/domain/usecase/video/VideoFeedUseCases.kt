package ai.achaialabs.helios.heliosApp.domain.usecase.video

import ai.achaialabs.helios.heliosApp.data.repository.FEED_PAGE_SIZE
import ai.achaialabs.helios.heliosApp.domain.model.HomeFeedType
import ai.achaialabs.helios.heliosApp.domain.model.Prompt
import ai.achaialabs.helios.heliosApp.domain.repository.PromptRepository
import kotlinx.coroutines.flow.Flow

/** Cached Videos feed from Room (offline first). Grid and reels share it, so they always match. */
class ObserveVideoPromptsUseCase(private val repository: PromptRepository) {
    operator fun invoke(): Flow<List<Prompt>> =
        repository.observeHomePrompts(HomeFeedType.VIDEO)
}

/** Refreshes the first page. force = false skips the network while the cache is fresh. */
class RefreshVideoPromptsUseCase(private val repository: PromptRepository) {
    suspend operator fun invoke(force: Boolean): Result<Boolean> =
        repository.refreshFeed(HomeFeedType.VIDEO, force)
}

/**
 * Loads the page after the [loadedCount] cached videos.
 * Returns true when the backend has no more videos.
 */
class LoadMoreVideoPromptsUseCase(private val repository: PromptRepository) {
    suspend operator fun invoke(loadedCount: Int): Result<Boolean> =
        repository.syncHomePrompts(
            page = loadedCount / FEED_PAGE_SIZE,
            pageSize = FEED_PAGE_SIZE,
            feedType = HomeFeedType.VIDEO
        )
}

/** Mirrors backend uploads/edits/deletes into the cache while collected. */
class SyncVideoRealtimeUseCase(private val repository: PromptRepository) {
    suspend operator fun invoke() = repository.syncVideoFeedRealtime()
}
