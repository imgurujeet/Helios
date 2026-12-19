package ai.achaialabs.helios.personalai.library

/** A prompt from the Helios library, as Personal AI needs it. */
data class LibraryPrompt(
    val id: String,
    val title: String,
    val prompt: String,
    /** Preview image (for video prompts, the thumbnail). */
    val imageUrl: String?,
    val category: String? = null,
    val isVideo: Boolean = false,
    /** Premium prompts open in the library so its unlock flow applies. */
    val isPremium: Boolean = false
)

/**
 * Read-only access to the Helios prompt library. Implemented by the host app
 * so this module doesn't depend on its data layer.
 */
interface PromptLibrary {
    suspend fun search(query: String, limit: Int = 20): List<LibraryPrompt>

    /** Popular prompts to show before the user types anything. */
    suspend fun featured(limit: Int = 12): List<LibraryPrompt>
}

/** Used when no library is available (e.g. tests). */
object EmptyPromptLibrary : PromptLibrary {
    override suspend fun search(query: String, limit: Int) = emptyList<LibraryPrompt>()
    override suspend fun featured(limit: Int) = emptyList<LibraryPrompt>()
}
