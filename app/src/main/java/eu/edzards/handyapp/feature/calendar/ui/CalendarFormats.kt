package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.runtime.Composable
import eu.edzards.handyapp.core.ui.rememberClockFormatter
import eu.edzards.handyapp.core.ui.rememberSkeletonFormatter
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
