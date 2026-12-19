package ai.achaialabs.helios.heliosApp.ui.adaptive

import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Window-size driven layout decisions, provided once by AppNavigation.
 *
 * - Compact (phone portrait): bottom bar, 2 grid columns.
 * - Medium / expanded (phone landscape, foldables, tablets): left navigation
 *   rail and more grid columns, so content uses the extra width instead of
 *   stretching two huge cards.
 */
@Immutable
data class AdaptiveInfo(
    val useNavRail: Boolean,
    val gridColumns: Int,
    /** Space to leave under scrolling content so the bottom bar doesn't cover it. */
    val bottomBarPadding: Dp,
    /** Max width for single-column content (profile, forms) on wide screens. */
    val maxContentWidth: Dp
)

val LocalAdaptiveInfo = staticCompositionLocalOf {
    AdaptiveInfo(
        useNavRail = false,
        gridColumns = 2,
        bottomBarPadding = 100.dp,
        maxContentWidth = 720.dp
    )
}

/** Material 3 breakpoint: medium width starts at 600dp. */
private val RailBreakpoint = 600.dp
private val NavRailWidth = 80.dp
private val MinCardWidth = 190.dp

fun adaptiveInfoFor(windowWidth: Dp): AdaptiveInfo {
    val useRail = windowWidth >= RailBreakpoint
    val contentWidth = if (useRail) windowWidth - NavRailWidth else windowWidth
    val columns = (contentWidth / MinCardWidth).toInt().coerceIn(2, 6)
    return AdaptiveInfo(
        useNavRail = useRail,
        gridColumns = columns,
        bottomBarPadding = if (useRail) 24.dp else 100.dp,
        maxContentWidth = 720.dp
    )
}

/** Grid columns for prompt / video feeds on the current window. */
@Composable
@ReadOnlyComposable
fun adaptiveGridCells(): StaggeredGridCells =
    StaggeredGridCells.Fixed(LocalAdaptiveInfo.current.gridColumns)
