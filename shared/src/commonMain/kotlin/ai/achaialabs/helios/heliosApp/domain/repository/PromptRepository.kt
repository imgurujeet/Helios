package ai.achaialabs.helios.heliosApp.domain.repository

import ai.achaialabs.helios.heliosApp.domain.filter.PromptFilter
import ai.achaialabs.helios.heliosApp.domain.model.HomeFeedType
import ai.achaialabs.helios.heliosApp.domain.model.HomeHero
import ai.achaialabs.helios.heliosApp.domain.model.Prompt
import androidx.paging.Pager
import androidx.paging.PagingData
import kotlinx.coroutines.flow.Flow

interface PromptRepository {

    fun searchPrompts(query: String): Flow<PagingData<Prompt>>

    suspend fun syncSearchResults(query: String)
    fun getLikedPrompts(): Flow<PagingData<Prompt>>
    fun observeHomePrompts(feedType: HomeFeedType): Flow<List<Prompt>>
    fun getHomeHeroes(): Flow<List<HomeHero>>

    suspend fun syncHomePrompts(page: Int, pageSize: Int,feedType: HomeFeedType): Result<Boolean>
    suspend fun refreshHomeData(feedType: HomeFeedType): Result<Unit>

    /**
     * Replaces the cached first page of a feed (no hero banners).
     * With [force] = false it does nothing while the cache is younger than
     * CachePolicy.FEED_REFRESH_INTERVAL, so the screen opens instantly from Room.
     * Returns true when the network was called.
     */
    suspend fun refreshFeed(feedType: HomeFeedType, force: Boolean): Result<Boolean>

    /**
     * Keeps the cached Videos feed in sync with the backend while collected:
     * new or edited video prompts refetch the first page, deleted ones are removed locally.
     * Suspends until cancelled.
     */
    suspend fun syncVideoFeedRealtime()

    fun observePromptById(
        promptId: String
    ): Flow<Prompt?>

    suspend fun toggleLike(promptId: String)
    suspend fun toggleBookmark(promptId: String)
}