package ai.achaialabs.helios.personalai.sources

import ai.achaialabs.helios.personalai.data.PersonalContextRepository
import ai.achaialabs.helios.personalai.model.ContextSource
import ai.achaialabs.helios.personalai.model.SourceDocument

/** Result of reading a source. */
sealed interface SourceFetchResult {
    data class Success(val documents: List<SourceDocument>) : SourceFetchResult
    /** The user has to grant (or re-grant) access in a consent screen first. */
    data object NeedsConsent : SourceFetchResult
    data object NotSupported : SourceFetchResult
    data class Failed(val message: String) : SourceFetchResult
}

/**
 * Platform access to Google sources without UI. Used for automatic refreshes:
 * it only succeeds when access was already granted, it never prompts.
 */
interface GoogleSourceReader {
    suspend fun readSilently(source: ContextSource): SourceFetchResult
}

object NoGoogleSourceReader : GoogleSourceReader {
    override suspend fun readSilently(source: ContextSource) = SourceFetchResult.NotSupported
}

/**
 * Turns fetched documents into reviewable suggestions and records which sources
 * are connected. Shared by the interactive connect flow and auto updates.
 */
class ContextImporter(
    private val repository: PersonalContextRepository,
    private val googleReader: GoogleSourceReader
) {
    /** @return number of new suggestions. */
    suspend fun import(source: ContextSource, documents: List<SourceDocument>): Int {
        val added = repository.addSuggestions(ContextExtractor.extract(documents))
        repository.updateSettings {
            it.copy(
                connectedSources = if (source.isGoogle) it.connectedSources + source else it.connectedSources,
                lastSourceRefresh = PersonalContextRepository.now()
            )
        }
        return added
    }

    suspend fun disconnect(source: ContextSource, removeItems: Boolean) {
        repository.updateSettings { it.copy(connectedSources = it.connectedSources - source) }
        if (removeItems) repository.deleteFromSource(source)
    }

    /** Re-reads every connected Google source that is still authorised. */
    suspend fun refreshConnected(): Int {
        var added = 0
        repository.currentSettings().connectedSources.filter { it.isGoogle }.forEach { source ->
            val result = googleReader.readSilently(source)
            if (result is SourceFetchResult.Success) added += import(source, result.documents)
        }
        repository.updateSettings { it.copy(lastSourceRefresh = PersonalContextRepository.now()) }
        return added
    }

    /** Auto-update: at most once a day, and only if the user turned it on. */
    suspend fun autoRefreshIfDue(): Int {
        val s = repository.currentSettings()
        if (!s.autoUpdate || s.connectedSources.none { it.isGoogle }) return 0
        if (PersonalContextRepository.now() - s.lastSourceRefresh < DAY_MS) return 0
        return refreshConnected()
    }

    private companion object {
        const val DAY_MS = 24L * 60 * 60 * 1000
    }
}
