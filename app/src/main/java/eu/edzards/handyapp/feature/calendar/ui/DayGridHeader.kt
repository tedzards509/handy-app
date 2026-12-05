package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.core.ui.DateBadge
import eu.edzards.handyapp.feature.calendar.domain.Event
import java.time.LocalDate
import java.time.LocalTime

@Composable
internal fun DayHeader(date: LocalDate, isToday: Boolean, showDate: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            date.format(rememberWeekdayFormatter()),
            style = MaterialTheme.typography.labelSmall,
            color = if (isToday) colors.primary else colors.onSurfaceVariant,
        )
        if (showDate) DateBadge(date.dayOfMonth, isToday, 32.dp, MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun AllDayCell(events: List<Event>, colorOf: (Event) -> Color, onClick: (Event) -> Unit, modifier: Modifier) {
    Column(modifier.padding(horizontal = 1.dp)) {
        FirstEvents(events, Modifier.padding(horizontal = 4.dp)) { event ->
            val color = colorOf(event)
            Text(
                event.title,
                style = MaterialTheme.typography.labelSmall,
                color = onColorFor(color),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(bottom = 1.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onClick(event) }
                    .eventBackground(event, color, RoundedCornerShape(4.dp), 4.dp)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
internal fun TimeLabels(hourDp: Float) {
    val formatter = rememberHourFormatter()
    Box(Modifier.width(TimeColumnWidth).fillMaxHeight()) {
        for (h in 1 until 24) {
            Text(
                LocalTime.of(h, 0).format(formatter),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (h * hourDp).dp - 8.dp)
                    .padding(end = 6.dp),
            )
        }
    }
}
