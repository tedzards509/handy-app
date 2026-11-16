package eu.edzards.handyapp.core.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import eu.edzards.handyapp.core.ui.rememberHaptics
import eu.edzards.handyapp.feature.activities.ui.ActivitiesScreen
import eu.edzards.handyapp.feature.activities.ui.ActivityListScreen
import eu.edzards.handyapp.feature.activities.ui.FillSlotScreen
import eu.edzards.handyapp.feature.calendar.ui.DailyScreen
import eu.edzards.handyapp.feature.calendar.ui.MonthlyScreen
import eu.edzards.handyapp.feature.calendar.ui.MultiDayScreen
import eu.edzards.handyapp.feature.calendar.ui.ScheduleScreen
import eu.edzards.handyapp.feature.calendar.ui.WeekTemplatesScreen
import eu.edzards.handyapp.feature.diary.ui.DiaryScreen
import eu.edzards.handyapp.feature.notes.ui.NoteEditorScreen
import eu.edzards.handyapp.feature.notes.ui.NotesScreen
import eu.edzards.handyapp.feature.reminders.ui.RemindersScreen
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

@Composable
fun AppShell() {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val currentEntry by navController.currentBackStackEntryAsState()
    val currentDestination = currentEntry?.destination
    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
    LaunchedEffect(drawerState) { snapshotFlow { drawerState.currentValue }.drop(1).collect { haptics.tick() } }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                // Scroll inside the sheet: a scrolling sheet modifier would shrink the sheet to its content height.
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    drawerSections.forEachIndexed { index, section ->
                        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 28.dp, vertical = 8.dp))
                        Text(
                            stringResource(section.title),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp),
                        )
                        section.destinations.forEach { destination ->
                            NavigationDrawerItem(
                                label = { Text(stringResource(destination.label)) },
                                icon = { Icon(destination.icon, contentDescription = null) },
                                selected = currentDestination?.hasRoute(destination.route::class) == true,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    navController.navigateToDrawerItem(destination.route)
                                },
                                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                            )
                        }
                    }
                }
            }
        },
    ) {
        NavHost(navController, startDestination = CalendarGraph) {
            navigation<CalendarGraph>(startDestination = ScheduleRoute) {
                composable<ScheduleRoute> { ScheduleScreen(openDrawer) }
                composable<DailyRoute> { DailyScreen(openDrawer) }
                composable<MultiDayRoute> { MultiDayScreen(openDrawer) }
                composable<MonthlyRoute> { MonthlyScreen(openDrawer) }
                composable<WeekTemplatesRoute> { WeekTemplatesScreen(openDrawer) }
                composable<RemindersRoute> { RemindersScreen(openDrawer) }
            }
            navigation<NotebookGraph>(startDestination = NotesRoute) {
                composable<NotesRoute> { entry ->
                    NotesScreen(
                        openDrawer,
                        onOpenNote = { navController.navigateFrom(entry, NoteEditorRoute(it)) },
                        onOpenDiary = { navController.navigateFrom(entry, DiaryRoute) },
                        onOpenActivities = { navController.navigateFrom(entry, ActivitiesRoute) },
                    )
                }
                composable<NoteEditorRoute> { entry ->
                    NoteEditorScreen(entry.toRoute<NoteEditorRoute>().noteId) { navController.popFrom(entry) }
                }
                composable<DiaryRoute> { DiaryScreen(openDrawer) }
                composable<ActivitiesRoute> { entry ->
                    ActivitiesScreen(openDrawer) { navController.navigateFrom(entry, ActivityListRoute(it)) }
                }
                composable<ActivityListRoute> { entry ->
                    val listId = entry.toRoute<ActivityListRoute>().listId
                    ActivityListScreen(listId, { navController.popFrom(entry) }) { navController.navigateFrom(entry, FillSlotRoute(listId)) }
                }
                composable<FillSlotRoute> { entry ->
                    FillSlotScreen(entry.toRoute<FillSlotRoute>().listId) { navController.popFrom(entry) }
                }
            }
        }
        // Swallows system back while the top entry is not resumed (mid transition), so one gesture pops once.
        val lifecycleState = currentEntry?.lifecycle?.currentStateAsState()?.value
        BackHandler(enabled = lifecycleState != null && lifecycleState != Lifecycle.State.RESUMED) {}
    }
}
