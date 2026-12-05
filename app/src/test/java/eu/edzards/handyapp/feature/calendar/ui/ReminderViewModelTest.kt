package eu.edzards.handyapp.feature.calendar.ui

import eu.edzards.handyapp.core.notification.domain.ReminderNotifier
import eu.edzards.handyapp.feature.reminders.domain.Reminder
import eu.edzards.handyapp.feature.reminders.domain.ReminderRepository
import eu.edzards.handyapp.feature.reminders.domain.ReminderType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private class FakeReminders : ReminderRepository {
    val reminders = MutableStateFlow(emptyMap<String, Reminder>())
    override fun observeReminders() = reminders.map { it.values.toList() }
    override suspend fun getReminder(id: String) = reminders.value[id]
    override suspend fun saveReminder(reminder: Reminder) {
        reminders.value += reminder.id to reminder
    }
    override suspend fun deleteReminder(id: String) {
        reminders.value -= id
    }
    override suspend fun complete(id: String) = Unit
    override fun observeCompletions(reminderId: String) = flowOf(emptyList<Instant>())
}

private class FakeReminderNotifier : ReminderNotifier {
    val scheduled = mutableListOf<Reminder>()
    override suspend fun schedule(reminder: Reminder) {
        scheduled += reminder
    }
    override suspend fun complete(reminderId: String) = Unit
    override fun cancelReminder(id: String) = Unit
}

@OptIn(ExperimentalCoroutinesApi::class)
class ReminderViewModelTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val now = LocalDateTime.of(2026, 11, 16, 8, 0).atZone(zone).toInstant()
    private val repository = FakeReminders()
    private val rules = FakeRules()
    private val notifier = FakeReminderNotifier()
    private val vm by lazy { ReminderViewModel(repository, rules, notifier, Clock.fixed(now, zone)) }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private fun save(existing: Reminder?, type: ReminderType, date: LocalDate = LocalDate.of(2026, 11, 20), offsets: List<Int> = emptyList()) =
        vm.save(existing, "Call", type, 2, ChronoUnit.DAYS, date, minuteOfDay = 9 * 60 + 30, offsets = offsets)

    @Test
    fun onceIsDueAtTheChosenLocalDateAndTimeAndScheduled() {
        save(null, ReminderType.ONCE, offsets = listOf(10, 10))
        val saved = repository.reminders.value.values.single()
        val due = LocalDateTime.of(2026, 11, 20, 9, 30).atZone(zone).toInstant()
        assertEquals(due to due, saved.anchorAt to saved.nextDueAt)
        assertEquals(listOf(saved), notifier.scheduled)
        assertEquals(listOf(10), rules.rules.value.values.map { it.minutesBefore })
    }

    @Test
    fun cooldownStartsNowAndKeepsItsAnchorWhenEdited() {
        save(null, ReminderType.COOLDOWN)
        val created = repository.reminders.value.values.single()
        assertEquals(now to now.plus(2, ChronoUnit.DAYS), created.anchorAt to created.nextDueAt)

        save(created, ReminderType.COOLDOWN, date = LocalDate.of(2027, 1, 1))
        assertEquals(now, repository.reminders.value.getValue(created.id).anchorAt)
    }
}
