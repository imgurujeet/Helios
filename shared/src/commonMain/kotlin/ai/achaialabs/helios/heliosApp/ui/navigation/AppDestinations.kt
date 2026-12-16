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