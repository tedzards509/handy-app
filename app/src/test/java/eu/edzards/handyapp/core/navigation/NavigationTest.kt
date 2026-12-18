package eu.edzards.handyapp.core.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavGraph
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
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
                    screen<ScheduleRoute>(nav) { Screen("Schedule") }
                    screen<DailyRoute>(nav) { Screen("Daily") }
                    screen<MultiDayRoute>(nav) { Screen("MultiDay") }
                    screen<MonthlyRoute>(nav) { Screen("Monthly") }
                    screen<WeeksRoute>(nav) { Screen("Weeks") }
                    screen<WeekTemplatesRoute>(nav) { Screen("WeekTemplates") }
                    screen<WeekTemplateRoute>(nav) { Screen("WeekTemplate") }
                }
                navigation<NotebookGraph>(startDestination = NotesRoute) {
                    screen<NotesRoute>(nav) { Screen("Notes") }
                    screen<NoteEditorRoute>(nav) { Screen("NoteEditor") }
                    screen<DiaryRoute>(nav) { Screen("Diary") }
                    screen<DiaryFieldsRoute>(nav) { Screen("DiaryFields") }
                    screen<ActivitiesRoute>(nav) { Screen("Activities") }
                    screen<ActivityListRoute>(nav) { Screen("ActivityList") }
                }
            }
        }
    }

    private val taps = mutableListOf<String>()

    @Composable
    private fun Screen(name: String) = Box(Modifier.fillMaxSize().clickable { taps += name }) { Text(name) }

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
    fun templateEditorSitsOnWeeksAndADrawerItemReplacesIt() {
        act { navigateToDrawerItem(WeeksRoute) }
        act { navigateFrom(currentBackStackEntry!!, WeekTemplatesRoute) }
        act { navigateFrom(currentBackStackEntry!!, WeekTemplateRoute("t")) }
        assertEquals(listOf("Weeks", "WeekTemplates", "WeekTemplate"), stack())

        act { navigateToDrawerItem(DailyRoute) }
        assertEquals(listOf("Daily"), stack())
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
    fun backWorksWhileEnteringAndPoppedScreenLetsTapsThrough() {
        act { navigateToDrawerItem(NotesRoute) }
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { nav.navigateFrom(nav.currentBackStackEntry!!, NoteEditorRoute("n")) }
        rule.mainClock.advanceTimeBy(100)
        rule.runOnIdle { nav.popFrom(nav.currentBackStackEntry!!) }
        assertEquals(listOf("Schedule", "Notes"), stack())
        rule.mainClock.advanceTimeBy(100)
        rule.onNodeWithText("Notes").performClick()
        rule.runOnIdle { assertEquals(listOf("Notes"), taps) }
    }

    @Test
    fun poppedScreenFadingOutLetsTapsThrough() {
        act { navigateToDrawerItem(NotesRoute) }
        openNote()
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { nav.popFrom(nav.currentBackStackEntry!!) }
        rule.mainClock.advanceTimeBy(100)
        rule.onNodeWithText("Notes").performClick()
        rule.runOnIdle { assertEquals(listOf("Notes"), taps) }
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
