package ai.achaialabs.helios.personalai.data

import ai.achaialabs.helios.personalai.model.AiEngineMode
import ai.achaialabs.helios.personalai.model.ContextCategory
import ai.achaialabs.helios.personalai.model.ContextItem
import ai.achaialabs.helios.personalai.model.ContextSource
import ai.achaialabs.helios.personalai.model.PersonalAiSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.random.Random
import kotlin.time.Clock

/** Local source of truth for the user's personal context and Personal AI settings. */
class PersonalContextRepository(
    private val db: PersonalAiDatabase
) {
    private val contextDao = db.contextDao()
    private val settingsDao = db.settingsDao()

    val items: Flow<List<ContextItem>> = contextDao.observeVisible().map { list -> list.map { it.toModel() } }

    val settings: Flow<PersonalAiSettings> = settingsDao.observe().map { it?.toModel() ?: PersonalAiSettings() }

    suspend fun currentItems(): List<ContextItem> = contextDao.getVisible().map { it.toModel() }

    suspend fun currentSettings(): PersonalAiSettings = settingsDao.get()?.toModel() ?: PersonalAiSettings()

    suspend fun updateSettings(transform: (PersonalAiSettings) -> PersonalAiSettings) {
        settingsDao.upsert(transform(currentSettings()).toEntity())
    }

    suspend fun addManual(category: ContextCategory, label: String, value: String) {
        save(
            ContextItem(
                id = newId(),
                category = category,
                label = label.trim(),
                value = value.trim(),
                source = ContextSource.MANUAL,
                updatedAt = now()
            )
        )
    }

    suspend fun edit(item: ContextItem, category: ContextCategory, label: String, value: String) {
        save(item.copy(category = category, label = label.trim(), value = value.trim(), pendingReview = false, updatedAt = now()))
    }

    suspend fun setEnabled(item: ContextItem, enabled: Boolean) {
        save(item.copy(enabled = enabled, updatedAt = now()))
    }

    suspend fun approve(items: List<ContextItem>) {
        if (items.isEmpty()) return
        val t = now()
        contextDao.upsert(items.map { it.copy(pendingReview = false, enabled = true, updatedAt = t).toEntity() })
    }

    /** Soft delete so cloud backup can mirror the deletion; purged after sync. */
    suspend fun delete(items: List<ContextItem>) {
        if (items.isEmpty()) return
        val t = now()
        contextDao.upsert(items.map { it.copy(deleted = true, updatedAt = t).toEntity() })
        if (!currentSettings().cloudBackup) contextDao.purgeAllTombstones()
    }

    suspend fun deleteFromSource(source: ContextSource) {
        delete(currentItems().filter { it.source == source })
    }

    /**
     * Incremental import: adds extracted facts as suggestions the user reviews.
     * Facts that already exist (same category + value) are skipped, so repeated
     * refreshes never duplicate or overwrite what the user edited.
     */
    suspend fun addSuggestions(suggestions: List<ContextItem>): Int {
        val existing = currentItems().map { key(it.category, it.value) }.toMutableSet()
        val fresh = suggestions.filter { existing.add(key(it.category, it.value)) }
        if (fresh.isNotEmpty()) contextDao.upsert(fresh.map { it.toEntity() })
        return fresh.size
    }

    suspend fun deleteEverything() {
        contextDao.deleteAll()
        updateSettings { PersonalAiSettings(engineMode = it.engineMode, onlineConsentGiven = it.onlineConsentGiven) }
    }

    // --- sync helpers -------------------------------------------------------

    internal suspend fun unsynced(): List<ContextItemEntity> = contextDao.getUnsynced()
    internal suspend fun markSynced(ids: List<String>, at: Long) {
        if (ids.isNotEmpty()) contextDao.markSynced(ids, at)
        contextDao.purgeSyncedTombstones()
    }

    /** Applies remote rows when they are newer than the local copy (last write wins). */
    internal suspend fun applyRemote(remote: List<ContextItemEntity>) {
        val toWrite = remote.filter { r ->
            val local = contextDao.get(r.id)
            local == null || r.updatedAt > local.updatedAt
        }
        if (toWrite.isNotEmpty()) contextDao.upsert(toWrite)
        contextDao.purgeSyncedTombstones()
    }

    private suspend fun save(item: ContextItem) {
        contextDao.upsert(listOf(item.toEntity()))
    }

    companion object {
        fun now(): Long = Clock.System.now().toEpochMilliseconds()
        fun newId(): String = buildString {
            append(now().toString(36))
            repeat(10) { append(ALPHABET[Random.nextInt(ALPHABET.length)]) }
        }

        private const val ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"
        private fun key(category: ContextCategory, value: String) =
            category.name + "|" + value.trim().lowercase()
    }
}

// --- mapping -----------------------------------------------------------------

internal fun ContextItemEntity.toModel() = ContextItem(
    id = id,
    category = enumOr(category, ContextCategory.PERSONAL),
    label = label,
    value = value,
    source = enumOr(source, ContextSource.MANUAL),
    enabled = enabled,
    pendingReview = pendingReview,
    updatedAt = updatedAt,
    deleted = deleted,
    syncedAt = syncedAt
)

internal fun ContextItem.toEntity() = ContextItemEntity(
    id = id,
    category = category.name,
    label = label,
    value = value,
    source = source.name,
    enabled = enabled,
    pendingReview = pendingReview,
    updatedAt = updatedAt,
    deleted = deleted,
    syncedAt = syncedAt
)

private fun PersonalAiSettingsEntity.toModel() = PersonalAiSettings(
    engineMode = enumOr(engineMode, AiEngineMode.OFFLINE),
    autoUpdate = autoUpdate,
    cloudBackup = cloudBackup,
    onlineConsentGiven = onlineConsentGiven,
    disabledCategories = disabledCategories.toEnumSet<ContextCategory>(),
    connectedSources = connectedSources.toEnumSet<ContextSource>(),
    lastSourceRefresh = lastSourceRefresh,
    lastCloudPull = lastCloudPull
)

private fun PersonalAiSettings.toEntity() = PersonalAiSettingsEntity(
    engineMode = engineMode.name,
    autoUpdate = autoUpdate,
    cloudBackup = cloudBackup,
    onlineConsentGiven = onlineConsentGiven,
    disabledCategories = disabledCategories.joinToString(",") { it.name },
    connectedSources = connectedSources.joinToString(",") { it.name },
    lastSourceRefresh = lastSourceRefresh,
    lastCloudPull = lastCloudPull
)

private inline fun <reified E : Enum<E>> enumOr(name: String, fallback: E): E =
    enumValues<E>().firstOrNull { it.name == name } ?: fallback

private inline fun <reified E : Enum<E>> String.toEnumSet(): Set<E> =
    split(',').mapNotNull { n -> enumValues<E>().firstOrNull { it.name == n } }.toSet()
