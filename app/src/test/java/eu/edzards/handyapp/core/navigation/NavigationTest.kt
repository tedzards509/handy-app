package eu.edzards.handyapp.core.navigation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavGraph
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var nav: NavHostController

    /** Same graph shape as AppShell, with placeholder screens. */
    @Before
    fun setUp() {
        rule.setContent {
            nav = rememberNavController()
            NavHost(nav, startDestination = CalendarGraph) {
                navigation<CalendarGraph>(startDestination = ScheduleRoute) {
                    composable<ScheduleRoute> { Screen("Schedule") }
                    composable<DailyRoute> { Screen("Daily") }
                    composable<MultiDayRoute> { Screen("MultiDay") }
                    composable<MonthlyRoute> { Screen("Monthly") }
                    composable<WeekTemplatesRoute> { Screen("WeekTemplates") }
                    composable<RemindersRoute> { Screen("Reminders") }
                }
                navigation<NotebookGraph>(startDestination = NotesRoute) {
                    composable<NotesRoute> { Screen("Notes") }
                    composable<NoteEditorRoute> { Screen("NoteEditor") }
                    composable<DiaryRoute> { Screen("Diary") }
                    composable<ActivitiesRoute> { Screen("Activities") }
                    composable<ActivityListRoute> { Screen("ActivityList") }
                    composable<FillSlotRoute> { Screen("FillSlot") }
                }
            }
        }
    }

    @Composable
    private fun Screen(name: String) = Text(name)

    private fun act(block: NavHostController.() -> Unit) {
        rule.runOnIdle { nav.block() }
        rule.waitForIdle()
    }

    private fun stack() = rule.runOnIdle {
        nav.currentBackStack.value.map { it.destination }.filter { it !is NavGraph }
            .map { it.route!!.substringAfterLast('.').substringBefore('/').removeSuffix("Route") }
    }

    private fun openNote() = act { navigateFrom(currentBackStackEntry!!, NoteEditorRoute("n")) }

    @Test
    fun calendarItemsReplaceEachOther() {
        act { navigateToDrawerItem(DailyRoute) }
        act { navigateToDrawerItem(MonthlyRoute) }
        assertEquals(listOf("Monthly"), stack())
    }

    @Test
    fun notebookStackIsRestoredAfterVisitingCalendar() {
        act { navigateToDrawerItem(DailyRoute) }
        act { navigateToDrawerItem(NotesRoute) }
        openNote()
        assertEquals(listOf("Daily", "Notes", "NoteEditor"), stack())

        act { navigateToDrawerItem(MonthlyRoute) }
        assertEquals(listOf("Monthly"), stack())

        act { navigateToDrawerItem(NotesRoute) }
        assertEquals(listOf("Monthly", "Notes", "NoteEditor"), stack())
    }

    @Test
    fun notesItemInsideNotebookResetsToNotesRoot() {
        act { navigateToDrawerItem(NotesRoute) }
        act { navigateFrom(currentBackStackEntry!!, DiaryRoute) }
        assertEquals(listOf("Schedule", "Notes", "Diary"), stack())

        act { navigateToDrawerItem(NotesRoute) }
        assertEquals(listOf("Schedule", "Notes"), stack())
    }

    @Test
    fun notebookItemFromCalendarSitsOnNotesRoot() {
        act { navigateToDrawerItem(ActivitiesRoute) }
        assertEquals(listOf("Schedule", "Notes", "Activities"), stack())
        act { popBackStack() }
        act { popBackStack() }
        assertEquals(listOf("Schedule"), stack())
    }

    @Test
    fun doubleBackFromEntryPopsOnce() {
        act { navigateToDrawerItem(NotesRoute) }
        openNote()
        act {
            val entry = currentBackStackEntry!!
            popFrom(entry)
            popFrom(entry)
        }
        assertEquals(listOf("Schedule", "Notes"), stack())
    }

    @Test
    fun doubleTapOpensOneScreen() {
        act { navigateToDrawerItem(NotesRoute) }
        act {
            val entry = currentBackStackEntry!!
            navigateFrom(entry, NoteEditorRoute("a"))
            navigateFrom(entry, NoteEditorRoute("b"))
        }
        assertEquals(listOf("Schedule", "Notes", "NoteEditor"), stack())
    }
}
