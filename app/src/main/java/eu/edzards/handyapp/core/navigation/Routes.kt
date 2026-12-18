package eu.edzards.handyapp.core.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarViewMonth
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.ui.graphics.vector.ImageVector
import eu.edzards.handyapp.R
import kotlinx.serialization.Serializable

/** Nested graph of the calendar area (home, bottom of the back stack). */
@Serializable data object CalendarGraph

/** Nested graph of the notebook area; its back stack is saved while the calendar is shown. */
@Serializable data object NotebookGraph

@Serializable data object ScheduleRoute
@Serializable data object DailyRoute
@Serializable data object MultiDayRoute
@Serializable data object MonthlyRoute
@Serializable data object WeeksRoute
@Serializable data object WeekTemplatesRoute
@Serializable data class WeekTemplateRoute(val templateId: String)
@Serializable data object NotesRoute
@Serializable data object DiaryRoute
@Serializable data object DiaryFieldsRoute
@Serializable data object ActivitiesRoute
@Serializable data class ActivityListRoute(val listId: String)
@Serializable data class NoteEditorRoute(val noteId: String)

data class TopLevelDestination(val route: Any, @StringRes val label: Int, val icon: ImageVector)

/** [graph] is the area's nested graph route ([CalendarGraph] or [NotebookGraph]). */
data class DrawerSection(@StringRes val title: Int, val graph: Any, val destinations: List<TopLevelDestination>)

val drawerSections = listOf(
    DrawerSection(
        R.string.section_calendar,
        CalendarGraph,
        listOf(
            TopLevelDestination(ScheduleRoute, R.string.nav_schedule, Icons.Outlined.ViewAgenda),
            TopLevelDestination(DailyRoute, R.string.nav_daily, Icons.Outlined.ViewDay),
            TopLevelDestination(MultiDayRoute, R.string.nav_multi_day, Icons.Outlined.ViewWeek),
            TopLevelDestination(MonthlyRoute, R.string.nav_monthly, Icons.Outlined.CalendarViewMonth),
            TopLevelDestination(WeeksRoute, R.string.nav_weeks, Icons.Outlined.DateRange),
        ),
    ),
    DrawerSection(
        R.string.section_notebook,
        NotebookGraph,
        listOf(
            TopLevelDestination(NotesRoute, R.string.nav_notes, Icons.Outlined.Description),
            TopLevelDestination(DiaryRoute, R.string.nav_diary, Icons.AutoMirrored.Outlined.MenuBook),
            TopLevelDestination(ActivitiesRoute, R.string.nav_activities, Icons.Outlined.Lightbulb),
        ),
    ),
)
