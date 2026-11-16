package eu.edzards.handyapp.core.navigation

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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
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
import kotlinx.coroutines.launch

@Composable
fun AppShell() {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val currentDestination = navController.currentBackStackEntryAsState().value?.destination
    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(Modifier.verticalScroll(rememberScrollState())) {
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
                                navController.navigateTopLevel(destination.route)
                            },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                        )
                    }
                }
            }
        },
    ) {
        NavHost(navController, startDestination = ScheduleRoute) {
            composable<ScheduleRoute> { ScheduleScreen(openDrawer) }
            composable<DailyRoute> { DailyScreen(openDrawer) }
            composable<MultiDayRoute> { MultiDayScreen(openDrawer) }
            composable<MonthlyRoute> { MonthlyScreen(openDrawer) }
            composable<WeekTemplatesRoute> { WeekTemplatesScreen(openDrawer) }
            composable<NotesRoute> {
                NotesScreen(
                    openDrawer,
                    onOpenNote = { navController.navigate(NoteEditorRoute(it)) },
                    onOpenDiary = { navController.navigate(DiaryRoute) },
                    onOpenActivities = { navController.navigate(ActivitiesRoute) },
                )
            }
            composable<NoteEditorRoute> { NoteEditorScreen(it.toRoute<NoteEditorRoute>().noteId) { navController.popBackStack() } }
            composable<DiaryRoute> { DiaryScreen(openDrawer) }
            composable<ActivitiesRoute> { ActivitiesScreen(openDrawer) { navController.navigate(ActivityListRoute(it)) } }
            composable<ActivityListRoute> {
                val listId = it.toRoute<ActivityListRoute>().listId
                ActivityListScreen(listId, { navController.popBackStack() }) { navController.navigate(FillSlotRoute(listId)) }
            }
            composable<FillSlotRoute> { FillSlotScreen(it.toRoute<FillSlotRoute>().listId) { navController.popBackStack() } }
            composable<RemindersRoute> { RemindersScreen(openDrawer) }
        }
    }
}

private fun NavHostController.navigateTopLevel(route: Any) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
