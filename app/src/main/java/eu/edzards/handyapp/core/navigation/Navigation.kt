package eu.edzards.handyapp.core.navigation

import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy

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

/** Pops only while [entry] is resumed, so a second back tap during the exit transition cannot pop twice. */
fun NavController.popFrom(entry: NavBackStackEntry) {
    if (entry.isResumed) popBackStack()
}

/** Navigates only while [entry] is resumed, so a double tap opens one screen. */
fun NavController.navigateFrom(entry: NavBackStackEntry, route: Any) {
    if (entry.isResumed) navigate(route)
}

private val NavBackStackEntry.isResumed get() = lifecycle.currentState == Lifecycle.State.RESUMED
