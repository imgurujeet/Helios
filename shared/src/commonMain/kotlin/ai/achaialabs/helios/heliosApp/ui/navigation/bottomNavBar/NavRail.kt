package ai.achaialabs.helios.heliosApp.ui.navigation.bottomNavBar

import ai.achaialabs.helios.personalai.ui.PersonalAiRailButton
import ai.achaialabs.helios.heliosApp.ui.navigation.Home
import ai.achaialabs.helios.heliosApp.ui.navigation.bottomNavBar.model.NavItemIconSource
import ai.achaialabs.helios.heliosApp.utils.Haptics
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import helios.shared.generated.resources.Res
import helios.shared.generated.resources.ic_logo
import org.jetbrains.compose.resources.painterResource

private val SelectedTint = Color(0xF0D55900)

/** Switches to a top-level tab: pops back to Home, then pushes the tab (if not Home). */
fun navigateToTab(backStack: MutableList<NavKey>, destination: NavKey) {
    while (backStack.isNotEmpty() && backStack.last() !is Home) {
        backStack.removeAt(backStack.lastIndex)
    }
    if (backStack.isEmpty() || backStack.last() != destination) {
        backStack.add(destination)
    }
}

/**
 * Left-side navigation for wide windows (landscape phones, foldables, tablets).
 * Same tabs and behaviour as the bottom bar.
 */
@Composable
fun HeliosNavRail(
    backStack: MutableList<NavKey>,
    modifier: Modifier = Modifier,
    onPersonalAiClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .windowInsetsPadding(
                    WindowInsets.systemBars
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)
                )
                .width(80.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))
            Image(
                painter = painterResource(Res.drawable.ic_logo),
                contentDescription = "Helios",
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(Modifier.height(28.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                bottomNavItem.forEach { item ->
                    val selected = backStack.lastOrNull() == item.destination
                    RailItem(
                        selected = selected,
                        label = item.label,
                        icon = item.icon,
                        onClick = {
                            if (!selected) {
                                Haptics.vibrateClick()
                                navigateToTab(backStack, item.destination)
                            }
                        }
                    )
                }
            }
            // Helios Personal AI: set apart from the regular tabs.
            if (onPersonalAiClick != null) {
                Spacer(Modifier.height(18.dp))
                HorizontalDivider(
                    modifier = Modifier.width(40.dp),
                    thickness = 0.8.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                Spacer(Modifier.height(14.dp))
                PersonalAiRailButton(
                    onClick = {
                        Haptics.vibrateClick()
                        onPersonalAiClick()
                    }
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Personal AI",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        VerticalDivider(
            thickness = 0.8.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            modifier = Modifier.padding(vertical = 16.dp)
        )
    }
}

@Composable
private fun RailItem(
    selected: Boolean,
    label: String,
    icon: NavItemIconSource,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.1f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "railScale"
    )
    val pillColor by animateColorAsState(
        targetValue = if (selected) SelectedTint.copy(alpha = 0.16f) else Color.Transparent,
        label = "railPill"
    )
    val tint = if (selected) SelectedTint
    else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 56.dp, height = 32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(pillColor)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            when (icon) {
                is NavItemIconSource.Vector -> Icon(
                    imageVector = icon.imageVector,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = tint
                )

                is NavItemIconSource.Drawable -> Icon(
                    painter = painterResource(icon.resId),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = tint
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = tint
        )
    }
}
