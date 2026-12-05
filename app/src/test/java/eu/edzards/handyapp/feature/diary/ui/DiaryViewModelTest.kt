package eu.edzards.handyapp.feature.diary.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import eu.edzards.handyapp.feature.diary.domain.DiaryEntry
import eu.edzards.handyapp.feature.diary.domain.DiaryField
import eu.edzards.handyapp.feature.diary.domain.DiaryRepository
import eu.edzards.handyapp.feature.diary.domain.DiaryValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

private class MutableClock(var now: LocalDateTime) : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()
    override fun withZone(zone: ZoneId): Clock = fixed(instant(), zone)
    override fun instant(): Instant = now.atZone(zone).toInstant()
}

private class FakeDiaryRepository : DiaryRepository {
    val saved = MutableStateFlow<List<Pair<LocalDate, DiaryValue>>>(emptyList())
    val ensured = mutableListOf<LocalDate>()

    override fun observeFields(includeArchived: Boolean): Flow<List<DiaryField>> = flowOf(emptyList())
    override suspend fun saveFields(fields: List<DiaryField>) = Unit
    override suspend fun archiveField(id: String) = Unit
    override fun observeEntry(date: LocalDate): Flow<DiaryEntry?> = flowOf(null)
    override fun observeEntryDates(): Flow<List<LocalDate>> = flowOf(emptyList())
    override suspend fun ensureEntry(date: LocalDate) { ensured += date }
    override suspend fun saveValue(date: LocalDate, value: DiaryValue) { saved.value += date to value }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DiaryViewModelTest {
    private val day = LocalDate.of(2026, 1, 10)
    private val clock = MutableClock(day.atTime(12, 0))
    private val repo = FakeDiaryRepository()
    private val store = ViewModelStore()
    private lateinit var vm: DiaryViewModel

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = ViewModelProvider(store, viewModelFactory { initializer { DiaryViewModel(repo, clock) } })[DiaryViewModel::class.java]
    }

    @After fun tearDown() = Dispatchers.resetMain()

    /** Clears the ViewModel inside the test: runTest would otherwise run the endless rollover poll. */
    private fun test(body: suspend TestScope.() -> Unit) = runTest {
        try { body() } finally { store.clear() }
    }

    @Test
    fun todayRollsOverAt6AndViewedDayFollows() = test {
        clock.now = day.plusDays(1).atTime(5, 59)
        advanceTimeBy(30_001)
        assertEquals(listOf(day), repo.ensured)
        clock.now = day.plusDays(1).atTime(6, 0)
        advanceTimeBy(30_001)
        assertEquals(listOf(day, day.plusDays(1)), repo.ensured)
        vm.setNumber("f", 3)
        assertEquals(day.plusDays(1), repo.saved.value.single().first)
    }

    @Test
    fun textEditsOnTwoDaysAreBothSaved() = test {
        vm.setText("f", "today")
        vm.shift(-1)
        vm.setText("f", "yesterday")
        advanceTimeBy(500)
        assertEquals(
            setOf(day to "today", day.minusDays(1) to "yesterday"),
            repo.saved.value.map { (d, v) -> d to v.text }.toSet(),
        )
    }

    @Test
    fun pendingTextIsSavedWhenCleared() = test {
        vm.setText("f", "draft")
        store.clear()
        val saved = withContext(Dispatchers.Default) { withTimeout(5_000) { repo.saved.first { it.isNotEmpty() } } }
        assertEquals(listOf(day to "draft"), saved.map { (d, v) -> d to v.text })
    }
}
