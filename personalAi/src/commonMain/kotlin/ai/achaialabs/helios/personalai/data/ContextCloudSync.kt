package ai.achaialabs.helios.personalai.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Optional cloud backup of personal context in Supabase (table
 * `personal_context_items`, protected by row-level security so a user only
 * ever sees their own rows). Runs only when the user turns backup on.
 *
 * Incremental both ways: pushes rows changed since their last sync, pulls rows
 * updated since the last pull. Deletions travel as tombstones (`deleted = true`).
 */
class ContextCloudSync(
    private val supabase: SupabaseClient,
    private val repository: PersonalContextRepository
) {
    sealed interface Result {
        data class Synced(val pushed: Int, val pulled: Int) : Result
        data object Disabled : Result
        data object SignedOut : Result
        data class Failed(val message: String) : Result
    }

    suspend fun sync(): Result {
        val settings = repository.currentSettings()
        if (!settings.cloudBackup) return Result.Disabled
        val userId = supabase.auth.currentUserOrNull()?.id ?: return Result.SignedOut

        return runCatching {
            val startedAt = PersonalContextRepository.now()

            // Push local changes.
            val unsynced = repository.unsynced()
            if (unsynced.isNotEmpty()) {
                supabase.from(TABLE).upsert(unsynced.map { it.toRemote(userId) })
                repository.markSynced(unsynced.map { it.id }, startedAt)
            }

            // Pull changes made on other devices.
            val remote = supabase.from(TABLE).select {
                filter {
                    eq("user_id", userId)
                    gt("updated_at", settings.lastCloudPull)
                }
            }.decodeList<RemoteContextItem>()
            repository.applyRemote(remote.map { it.toEntity(startedAt) })
            repository.updateSettings { it.copy(lastCloudPull = startedAt) }

            Result.Synced(pushed = unsynced.size, pulled = remote.size)
        }.getOrElse { Result.Failed(it.message ?: "Backup failed") }
    }

    /** Removes the user's cloud copy entirely (used by "Delete all" and turning backup off). */
    suspend fun deleteCloudCopy(): Boolean {
        val userId = supabase.auth.currentUserOrNull()?.id ?: return false
        return runCatching {
            supabase.from(TABLE).delete { filter { eq("user_id", userId) } }
            true
        }.getOrDefault(false)
    }

    companion object {
        const val TABLE = "personal_context_items"
    }
}

@Serializable
internal data class RemoteContextItem(
    val id: String,
    @SerialName("user_id") val userId: String,
    val category: String,
    val label: String,
    val value: String,
    val source: String,
    val enabled: Boolean,
    @SerialName("pending_review") val pendingReview: Boolean,
    val deleted: Boolean,
    /** Client clock in epoch millis; used for last-write-wins. */
    @SerialName("updated_at") val updatedAt: Long
)

private fun ContextItemEntity.toRemote(userId: String) = RemoteContextItem(
    id = id,
    userId = userId,
    category = category,
    label = label,
    value = value,
    source = source,
    enabled = enabled,
    pendingReview = pendingReview,
    deleted = deleted,
    updatedAt = updatedAt
)

private fun RemoteContextItem.toEntity(syncedAt: Long) = ContextItemEntity(
    id = id,
    category = category,
    label = label,
    value = value,
    source = source,
    enabled = enabled,
    pendingReview = pendingReview,
    updatedAt = updatedAt,
    deleted = deleted,
    syncedAt = syncedAt
)
