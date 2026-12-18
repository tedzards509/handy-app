package eu.edzards.handyapp.core.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavGraph
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @get:Rule val rule = createComposeRule()
    private val restoration = StateRestorationTester(rule)
    private lateinit var nav: NavHostController

    /** Same graph shape as AppShell, with placeholder screens. */
    @Before
    fun setUp() {
        restoration.setContent {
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
                navigation<NotesGraph>(startDestination = NotesRoute) {
                    screen<NotesRoute>(nav) { Screen("Notes") }
                    screen<NoteEditorRoute>(nav) { Screen("NoteEditor") }
                }
                navigation<DiaryGraph>(startDestination = DiaryRoute) {
                    screen<DiaryRoute>(nav) { Screen("Diary") }
                    screen<DiaryFieldsRoute>(nav) { Screen("DiaryFields") }
                }
                navigation<ActivitiesGraph>(startDestination = ActivitiesRoute) {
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
    fun sideAreaStackIsRestoredAfterVisitingCalendar() {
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
    fun switchingBetweenOpenNoteAndDiaryKeepsNoteOpen() {
        act { navigateToDrawerItem(NotesRoute) }
        openNote()
        act { navigateToDrawerItem(DiaryRoute) }
        act { navigateFrom(currentBackStackEntry!!, DiaryFieldsRoute) }
        assertEquals(listOf("Schedule", "Diary", "DiaryFields"), stack())

        act { navigateToDrawerItem(NotesRoute) }
        assertEquals(listOf("Schedule", "Notes", "NoteEditor"), stack())

        act { navigateToDrawerItem(DiaryRoute) }
        assertEquals(listOf("Schedule", "Diary", "DiaryFields"), stack())
    }

    @Test
    fun pinnedTileSwitchesAreaAndNotesNeverLandsInDiary() {
        act { navigateToDrawerItem(NotesRoute) }
        act { navigateToDrawerItemFrom(currentBackStackEntry!!, DiaryRoute) }
        assertEquals(listOf("Schedule", "Diary"), stack())

        act { navigateToDrawerItem(NotesRoute) }
        assertEquals(listOf("Schedule", "Notes"), stack())
    }

    @Test
    fun ownItemInsideSideAreaResetsToRoot() {
        act { navigateToDrawerItem(NotesRoute) }
        openNote()
        act { navigateToDrawerItem(NotesRoute) }
        assertEquals(listOf("Schedule", "Notes"), stack())

        act { navigateToDrawerItem(DiaryRoute) }
        act { navigateFrom(currentBackStackEntry!!, DiaryFieldsRoute) }
        act { navigateToDrawerItem(DiaryRoute) }
        assertEquals(listOf("Schedule", "Diary"), stack())
    }

    @Test
    fun backFromSideAreaRootReturnsToCalendar() {
        act { navigateToDrawerItem(DailyRoute) }
        act { navigateToDrawerItem(NotesRoute) }
        act { navigateToDrawerItemFrom(currentBackStackEntry!!, ActivitiesRoute) }
        act { navigateFrom(currentBackStackEntry!!, ActivityListRoute("l")) }
        assertEquals(listOf("Daily", "Activities", "ActivityList"), stack())
        act { popBackStack() }
        act { popBackStack() }
        assertEquals(listOf("Daily"), stack())

        act { navigateToDrawerItem(ActivitiesRoute) }
        assertEquals(listOf("Daily", "Activities"), stack())
    }

    @Test
    fun doubleTapOnPinnedTileSwitchesOnce() {
        act { navigateToDrawerItem(NotesRoute) }
        act {
            val notes = currentBackStackEntry!!
            navigateToDrawerItemFrom(notes, DiaryRoute)
            val diary = currentBackStackEntry!!.id
            navigateToDrawerItemFrom(notes, DiaryRoute)
            assertEquals(diary, currentBackStackEntry!!.id)
            assertNotEquals(notes.id, diary)
        }
    }

    @Test
    fun savedStacksSurviveRecreation() {
        act { navigateToDrawerItem(NotesRoute) }
        openNote()
        act { navigateToDrawerItem(DiaryRoute) }
        restoration.emulateSavedInstanceStateRestore()
        assertEquals(listOf("Schedule", "Diary"), stack())

        act { navigateToDrawerItem(NotesRoute) }
        assertEquals(listOf("Schedule", "Notes", "NoteEditor"), stack())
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
