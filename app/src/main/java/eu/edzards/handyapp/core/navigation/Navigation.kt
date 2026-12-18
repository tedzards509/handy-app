package eu.edzards.handyapp.core.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState

private val sideAreas: List<Any> = listOf(NotesGraph, DiaryGraph, ActivitiesGraph)

private fun areaOf(route: Any): Any = when (route) {
    NotesRoute -> NotesGraph
    DiaryRoute -> DiaryGraph
    ActivitiesRoute -> ActivitiesGraph
    else -> CalendarGraph
}

private val NavController.currentArea: Any
    get() = sideAreas.firstOrNull { area -> currentDestination?.hierarchy?.any { it.hasRoute(area::class) } == true }
        ?: CalendarGraph

/**
 * Drawer navigation between areas, each with its own back stack. The calendar is the home area at the bottom of the
 * stack; at most one other area (notes, diary, activities) sits above it. Switching areas pops and saves the shown
 * side area's stack and restores the target's, so back from a side area root returns to the calendar as it was.
 * Inside the calendar a drawer item replaces the stack; a side area's own item resets it to a fresh root.
 */
fun NavController.navigateToDrawerItem(route: Any) {
    val area = areaOf(route)
    val current = currentArea
    if (area == current && area != CalendarGraph) {
        navigate(route) { popUpTo(route) { inclusive = true } }
        return
    }
    if (current != CalendarGraph) popBackStack(current, inclusive = true, saveState = true)
    if (area != CalendarGraph) {
        navigate(area) { launchSingleTop = true; restoreState = true }
    } else if (currentDestination?.hasRoute(route::class) != true) {
        navigate(route) { popUpTo<CalendarGraph>(); launchSingleTop = true }
    }
}

/** [navigateToDrawerItem] only while [entry] is the current entry, so a double tap switches once. */
fun NavController.navigateToDrawerItemFrom(entry: NavBackStackEntry, route: Any) {
    if (currentBackStackEntry?.id == entry.id) navigateToDrawerItem(route)
}

/**
 * Pops only while [entry] is the current entry: works while it is still entering, and a second tap on the exiting
 * screen cannot pop twice.
 */
fun NavController.popFrom(entry: NavBackStackEntry) {
    if (currentBackStackEntry?.id == entry.id) popBackStack()
}

/** Navigates only while [entry] is the current entry, so a double tap opens one screen. */
fun NavController.navigateFrom(entry: NavBackStackEntry, route: Any) {
    if (currentBackStackEntry?.id == entry.id) navigate(route)
}

/**
 * [composable] whose content becomes a plain background once its entry is popped. NavHost draws a popped screen
 * above its destination while it fades out; without this it would swallow taps meant for the destination.
 */
inline fun <reified T : Any> NavGraphBuilder.screen(
    navController: NavController,
    noinline content: @Composable (NavBackStackEntry) -> Unit,
) {
    composable<T> { entry ->
        navController.currentBackStackEntryAsState().value // recompose when the back stack changes
        // A shown entry is current, or previous while a pushed screen enters above it or during predictive back.
        val popped = entry.id != navController.currentBackStackEntry?.id && entry.id != navController.previousBackStackEntry?.id
        if (popped) Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) else content(entry)
    }
}
