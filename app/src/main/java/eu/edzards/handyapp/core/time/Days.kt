package eu.edzards.handyapp.core.time

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

/** A diary day runs from 06:00 until 06:00 the next morning. */
const val DIARY_DAY_START_HOUR = 6

fun diaryDateAt(dateTime: LocalDateTime): LocalDate =
    dateTime.minusHours(DIARY_DAY_START_HOUR.toLong()).toLocalDate()

/** Weeks start on Monday; schedule assignments are keyed by this date. */
fun weekStartOf(date: LocalDate): LocalDate =
    date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
