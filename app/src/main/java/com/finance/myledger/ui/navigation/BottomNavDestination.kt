package com.finance.myledger.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.People
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Top-level bottom-nav destinations. Detail routes (e.g. transactions) still push on top.
 */
sealed class BottomNavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Dashboard : BottomNavDestination(
        route = Routes.DASHBOARD,
        label = "Home",
        icon = Icons.Outlined.Home
    )

    data object TimeAnalytics : BottomNavDestination(
        route = Routes.TIME_ANALYTICS,
        label = "Trends",
        icon = Icons.Outlined.Analytics
    )

    /** People & places: money in and money out by who it's with (replaces the Merchants tab). */
    data object People : BottomNavDestination(
        route = Routes.PEOPLE,
        label = "People",
        icon = Icons.Outlined.People
    )

    companion object {
        val items = listOf(Dashboard, TimeAnalytics, People)
    }
}

object Routes {
    const val DASHBOARD = "dashboard"
    const val TIME_ANALYTICS = "time_analytics"
    const val PEOPLE = "people"
    const val TRANSACTIONS = "transactions"
    const val REVIEW = "review"
}
