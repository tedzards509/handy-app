package eu.edzards.handyapp.core.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.time.format.DateTimeFormatter

/** Formatter for the configuration locale's best pattern of the ICU [skeleton]. */
@Composable
fun rememberSkeletonFormatter(skeleton: String): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale, skeleton) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale) }
}

/** [twentyFourHour] or [twelveHour] skeleton, following the device's 24-hour setting. */
@Composable
fun rememberClockFormatter(twentyFourHour: String, twelveHour: String): DateTimeFormatter =
    rememberSkeletonFormatter(if (DateFormat.is24HourFormat(LocalContext.current)) twentyFourHour else twelveHour)

@Composable
fun rememberTimeFormatter(): DateTimeFormatter = rememberClockFormatter("Hm", "hm")
