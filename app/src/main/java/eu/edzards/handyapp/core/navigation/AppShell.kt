package eu.edzards.handyapp.core.navigation

import androidx.compose.foundation.background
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import eu.edzards.handyapp.feature.activities.ui.ActivitiesScreen
import eu.edzards.handyapp.feature.activities.ui.ActivityListScreen
import eu.edzards.handyapp.feature.calendar.ui.DailyScreen
import eu.edzards.handyapp.feature.calendar.ui.MonthlyScreen
import eu.edzards.handyapp.feature.calendar.ui.MultiDayScreen
import eu.edzards.handyapp.feature.calendar.ui.ScheduleScreen
import eu.edzards.handyapp.feature.calendar.ui.WeekTemplateScreen
import eu.edzards.handyapp.feature.calendar.ui.WeekTemplatesScreen
import eu.edzards.handyapp.feature.calendar.ui.WeeksScreen
import eu.edzards.handyapp.feature.diary.ui.DiaryScreen
import eu.edzards.handyapp.feature.diary.ui.FieldEditorScreen
import eu.edzards.handyapp.feature.notes.ui.NoteEditorScreen
import eu.edzards.handyapp.feature.notes.ui.NotesScreen
import kotlinx.coroutines.launch

@Composable
fun AppShell() {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val currentEntry by navController.currentBackStackEntryAsState()
    val currentDestination = currentEntry?.destination
    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerState) {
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
        // Opaque behind the cross-fade, so the window background never shows through.
        NavHost(navController, startDestination = CalendarGraph, Modifier.background(MaterialTheme.colorScheme.background)) {
            navigation<CalendarGraph>(startDestination = ScheduleRoute) {
                screen<ScheduleRoute>(navController) { ScheduleScreen(openDrawer) }
                screen<DailyRoute>(navController) { DailyScreen(openDrawer) }
                screen<MultiDayRoute>(navController) { MultiDayScreen(openDrawer) }
                screen<MonthlyRoute>(navController) { MonthlyScreen(openDrawer) }
                screen<WeeksRoute>(navController) { entry ->
                    WeeksScreen(openDrawer) { navController.navigateFrom(entry, WeekTemplatesRoute) }
                }
                screen<WeekTemplatesRoute>(navController) { entry ->
                    WeekTemplatesScreen(
                        onOpen = { navController.navigateFrom(entry, WeekTemplateRoute(it)) },
                        onBack = { navController.popFrom(entry) },
                    )
                }
                screen<WeekTemplateRoute>(navController) { entry ->
                    WeekTemplateScreen(entry.toRoute<WeekTemplateRoute>().templateId) { navController.popFrom(entry) }
                }
            }
            navigation<NotesGraph>(startDestination = NotesRoute) {
                screen<NotesRoute>(navController) { entry ->
                    NotesScreen(
                        openDrawer,
                        onOpenNote = { navController.navigateFrom(entry, NoteEditorRoute(it)) },
                        onOpenDiary = { navController.navigateToDrawerItemFrom(entry, DiaryRoute) },
                        onOpenActivities = { navController.navigateToDrawerItemFrom(entry, ActivitiesRoute) },
                    )
                }
                screen<NoteEditorRoute>(navController) { entry ->
                    NoteEditorScreen(entry.toRoute<NoteEditorRoute>().noteId) { navController.popFrom(entry) }
                }
            }
            navigation<DiaryGraph>(startDestination = DiaryRoute) {
                screen<DiaryRoute>(navController) { entry ->
                    DiaryScreen(openDrawer) { navController.navigateFrom(entry, DiaryFieldsRoute) }
                }
                screen<DiaryFieldsRoute>(navController) { entry -> FieldEditorScreen { navController.popFrom(entry) } }
            }
            navigation<ActivitiesGraph>(startDestination = ActivitiesRoute) {
                screen<ActivitiesRoute>(navController) { entry ->
                    ActivitiesScreen(openDrawer) { navController.navigateFrom(entry, ActivityListRoute(it)) }
                }
                screen<ActivityListRoute>(navController) { entry ->
                    ActivityListScreen(entry.toRoute<ActivityListRoute>().listId) { navController.popFrom(entry) }
                }
            }
        }
    }
}
