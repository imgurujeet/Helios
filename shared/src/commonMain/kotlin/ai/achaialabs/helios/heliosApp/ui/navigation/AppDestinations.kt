package ai.achaialabs.helios.heliosApp.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object Home : NavKey

@Serializable
data object Explore : NavKey

@Serializable
data object Profile : NavKey


@Serializable
data class ViewAll(val categoryId: String, val categoryName: String) : NavKey


@Serializable
data object Search : NavKey

@Serializable
data class PromptDetail(val promptId: String,val categoryId: String? = null) : NavKey

@Serializable
data object Favourite : NavKey

/** Videos tab: grid of video prompts. */
@Serializable
data object Videos : NavKey

/** Full-screen reels player, opened at [promptId]. */
@Serializable
data class VideoReels(val promptId: String) : NavKey

/** Helios Personal AI. Optionally starts from a library prompt. */
@Serializable
data class PersonalAi(
    val seedTitle: String? = null,
    val seedPrompt: String? = null,
    val seedImageUrl: String? = null
) : NavKey

/** What Helios knows about the user, and controls for it. */
@Serializable
data object MyContext : NavKey

/** The user's AI video edits (from Profile, the create sheet or a notification). */
@Serializable
data object MyEdits : NavKey
