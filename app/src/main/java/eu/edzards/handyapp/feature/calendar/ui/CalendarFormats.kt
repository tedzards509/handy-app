package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.rememberClockFormatter
import eu.edzards.handyapp.core.ui.rememberSkeletonFormatter
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Hour-only pattern ("3 PM", "15"), short enough for the grid's time column. */
@Composable
fun rememberHourFormatter(): DateTimeFormatter = rememberClockFormatter("H", "h")

@Composable
fun rememberDateFormatter(): DateTimeFormatter = rememberSkeletonFormatter("yMMMd")

@Composable
fun rememberDateTimeFormatter(): DateTimeFormatter = rememberClockFormatter("yMMMdHm", "yMMMdhm")

@Composable
fun rememberMonthFormatter(): DateTimeFormatter = rememberSkeletonFormatter("yMMMM")

@Composable
fun rememberDayMonthFormatter(): DateTimeFormatter = rememberSkeletonFormatter("dMMM")

@Composable
fun rememberWeekdayFormatter(): DateTimeFormatter = rememberSkeletonFormatter("EEE")

/** "Dec 14 – Dec 20, 2026" for the week starting on [weekStart]. */
@Composable
fun weekRangeText(weekStart: LocalDate): String =
    stringResource(R.string.week_range, weekStart.format(rememberDayMonthFormatter()), weekStart.plusDays(6).format(rememberDateFormatter()))
