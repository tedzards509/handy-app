package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.edzards.handyapp.core.time.weekStartOf
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

@RunWith(AndroidJUnit4::class)
class MonthViewTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun jumpToTodayScrollsBackWhenTheDateIsAlreadyToday() {
        val vm = CalendarViewModel(FakeCalendarRepository(), FakeRules(), FakeNotifier(), Clock.systemDefaultZone())
        lateinit var list: LazyListState
        rule.setContent {
            list = rememberLazyListState()
            MonthView(vm, list, YearMonth.now())
        }
        val today = LocalDate.now(vm.zone)
        val todayWeek = ChronoUnit.WEEKS.between(weekStartOf(LocalDate.of(1900, 1, 1)), weekStartOf(today)).toInt()
        fun todayShown() = todayWeek - list.firstVisibleItemIndex in 0 until 6

        rule.runOnIdle { assertTrue(todayShown()) }
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(todayWeek + 50)
        rule.runOnIdle { assertFalse(todayShown()) }

        rule.runOnIdle { vm.jumpTo(today) }
        rule.runOnIdle { assertTrue(todayShown()) }
    }
}
