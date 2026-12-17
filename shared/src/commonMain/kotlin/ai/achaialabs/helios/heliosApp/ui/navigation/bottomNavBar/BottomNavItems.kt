package ai.achaialabs.helios.heliosApp.ui.navigation.bottomNavBar

import ai.achaialabs.helios.heliosApp.ui.navigation.Explore
import ai.achaialabs.helios.heliosApp.ui.navigation.Home
import ai.achaialabs.helios.heliosApp.ui.navigation.Profile
import ai.achaialabs.helios.heliosApp.ui.navigation.Videos
import ai.achaialabs.helios.heliosApp.ui.navigation.bottomNavBar.model.BottomNavItem
import ai.achaialabs.helios.heliosApp.ui.navigation.bottomNavBar.model.NavItemIconSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SmartDisplay
import helios.shared.generated.resources.Res
import helios.shared.generated.resources.ic_astrnt
import helios.shared.generated.resources.ic_saturn
import helios.shared.generated.resources.ic_solar_system

val bottomNavItem = listOf(

    BottomNavItem(
        icon = NavItemIconSource.Drawable(resId = Res.drawable.ic_saturn),
        label = "Home",
        destination = Home
    ),
    BottomNavItem(
        icon = NavItemIconSource.Drawable(resId = Res.drawable.ic_solar_system),
        label = "Explore",
        destination = Explore

    ),
    // Loved moved into Profile; its slot is now the Videos tab.
    BottomNavItem(
        icon = NavItemIconSource.Vector(imageVector = Icons.Rounded.SmartDisplay),
        label = "Videos",
        destination = Videos
    ),
    BottomNavItem(
        icon = NavItemIconSource.Drawable(resId = Res.drawable.ic_astrnt),
        label = "Profile",
        destination = Profile
    ),



)