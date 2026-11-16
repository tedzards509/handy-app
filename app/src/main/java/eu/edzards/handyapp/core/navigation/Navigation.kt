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

val NavController.inNotebook: Boolean
    get() = currentDestination?.hierarchy?.any { it.hasRoute<NotebookGraph>() } == true

/**
 * Drawer navigation between the calendar and notebook areas, each with its own back stack. The calendar is the home
 * area at the bottom of the stack: leaving the notebook pops and saves its stack, entering restores it, and back
 * from the notebook root returns to the calendar as it was. Inside an area a drawer item replaces the stack up to
 * the area root; Notes while in the notebook resets it to a fresh notes root.
 */
fun NavController.navigateToDrawerItem(route: Any) {
    val toNotebook = drawerSections.first { section -> section.destinations.any { it.route == route } }.graph == NotebookGraph
    fun isCurrent() = currentDestination?.hasRoute(route::class) == true
    if (!toNotebook) {
        if (inNotebook) popBackStack<NotebookGraph>(inclusive = true, saveState = true)
        if (!isCurrent()) navigate(route) { popUpTo<CalendarGraph>(); launchSingleTop = true }
        return
    }
    if (!inNotebook) {
        navigate(NotebookGraph) { launchSingleTop = true; restoreState = true }
        if (route == NotesRoute) return
    } else if (route == NotesRoute) {
        navigate(NotesRoute) { popUpTo<NotesRoute> { inclusive = true } }
        return
    }
    if (!isCurrent()) navigate(route) { popUpTo<NotesRoute>(); launchSingleTop = true }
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
