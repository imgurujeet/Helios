package ai.achaialabs.helios.heliosApp.data.local.dao

import androidx.room.Dao
import androidx.room.Query

/**
 * Keeps the offline cache small. "Pinned" prompts are never removed:
 * anything shown in a cached feed (Home / Videos), liked or bookmarked.
 */
@Dao
interface CacheDao {

    /** Drops feed positions past the limit (deep infinite-scroll pages). */
    @Query("DELETE FROM home_feed WHERE position >= :maxPosition")
    suspend fun trimFeeds(maxPosition: Int): Int

    /** Removes unpinned prompts not refreshed from the network since [staleBefore]. */
    @Query(
        """
        DELETE FROM prompts
        WHERE isLiked = 0
          AND isBookmarked = 0
          AND id NOT IN (SELECT promptId FROM home_feed)
          AND cachedAt < :staleBefore
        """
    )
    suspend fun deleteStaleUnpinned(staleBefore: Long): Int

    /** Hard cap: keeps only the [keep] most recently cached unpinned prompts. */
    @Query(
        """
        DELETE FROM prompts
        WHERE id IN (
            SELECT id FROM prompts
            WHERE isLiked = 0
              AND isBookmarked = 0
              AND id NOT IN (SELECT promptId FROM home_feed)
            ORDER BY cachedAt DESC
            LIMIT -1 OFFSET :keep
        )
        """
    )
    suspend fun trimUnpinned(keep: Int): Int

    @Query("SELECT COUNT(*) FROM prompts")
    suspend fun countPrompts(): Int
}
