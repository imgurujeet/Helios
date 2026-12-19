package ai.achaialabs.helios.heliosApp.data.repository

import ai.achaialabs.helios.heliosApp.data.mapper.toDomain
import ai.achaialabs.helios.heliosApp.data.remote.datasource.PromptRemoteDataSource
import ai.achaialabs.helios.heliosApp.data.remote.mapper.toEntity
import ai.achaialabs.helios.heliosApp.domain.model.FeedMedia
import ai.achaialabs.helios.heliosApp.domain.model.HomeFeedType
import ai.achaialabs.helios.heliosApp.domain.model.Prompt
import ai.achaialabs.helios.heliosApp.domain.repository.PromptRepository
import ai.achaialabs.helios.personalai.library.LibraryPrompt
import ai.achaialabs.helios.personalai.library.PromptLibrary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * Gives Helios Personal AI read access to the prompt library: live search on
 * the backend, falling back to the prompts cached on the phone when offline.
 */
class HeliosPromptLibrary(
    private val remote: PromptRemoteDataSource,
    private val repository: PromptRepository
) : PromptLibrary {

    override suspend fun search(query: String, limit: Int): List<LibraryPrompt> {
        val q = query.trim()
        if (q.length < 2) return featured(limit)
        return try {
            remote.searchPrompts(q).map { it.toEntity().toDomain().toLibrary() }.take(limit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            cached().filter { it.matches(q) }.take(limit)
        }
    }

    override suspend fun featured(limit: Int): List<LibraryPrompt> {
        val popular = runCatching { repository.observeHomePrompts(HomeFeedType.POPULAR).first() }
            .getOrDefault(emptyList())
            .map { it.toLibrary() }
        return popular.ifEmpty { cached() }.take(limit)
    }

    private suspend fun cached(): List<LibraryPrompt> =
        HomeFeedType.entries.flatMap { type ->
            runCatching { repository.observeHomePrompts(type).first() }.getOrDefault(emptyList())
        }.distinctBy { it.id }.map { it.toLibrary() }

    private fun LibraryPrompt.matches(q: String): Boolean {
        val words = q.lowercase().split(' ').filter { it.length > 1 }
        val text = "$title ${category.orEmpty()} $prompt".lowercase()
        return words.any { it in text }
    }
}

private fun Prompt.toLibrary() = LibraryPrompt(
    id = id,
    title = content.title,
    prompt = content.promptText,
    imageUrl = when (val m = media) {
        is FeedMedia.Image -> m.imageUrl
        is FeedMedia.Video -> m.thumbnailUrl
    },
    category = category.name,
    isVideo = media is FeedMedia.Video,
    isPremium = isPremium
)
