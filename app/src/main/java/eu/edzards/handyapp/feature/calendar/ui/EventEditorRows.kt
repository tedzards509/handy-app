package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.ColorDot
import eu.edzards.handyapp.core.ui.DatePickerFor
import eu.edzards.handyapp.core.ui.TimePickerFor
import eu.edzards.handyapp.core.ui.rememberTimeFormatter
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.TextStyle

/** Editor row with a leading [icon] column; a top-aligned row lowers the icon to a text field's first line. */
@Composable
internal fun FormRow(
    icon: ImageVector?,
    modifier: Modifier = Modifier,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp)
            .padding(vertical = 4.dp),
        verticalAlignment = verticalAlignment,
    ) {
        Box(Modifier.width(40.dp).padding(top = if (verticalAlignment == Alignment.Top) 16.dp else 0.dp)) {
            if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        content()
    }
}

/** Weekday, start and end time of a template item; an end not after the start lies on the next day. */
@Composable
internal fun TemplateTimeRows(start: LocalDateTime, end: LocalDateTime, onStart: (LocalDateTime) -> Unit, onEnd: (LocalDateTime) -> Unit) {
    var picking by remember { mutableStateOf<Boolean?>(null) }
    MenuRow(
        icon = Icons.Outlined.Schedule,
        label = stringResource(R.string.weekday),
        text = start.dayOfWeek.displayName(),
        color = null,
        enabled = true,
        options = DayOfWeek.entries.map { Triple(it, it.displayName(), null) },
        onPick = { onStart(start.with(it)) },
    )
    FormRow(null) {
        TextButton(onClick = { picking = true }) { Text(start.toLocalTime().format(rememberTimeFormatter())) }
        Text(stringResource(R.string.range_separator))
        TextButton(onClick = { picking = false }) { Text(end.toLocalTime().format(rememberTimeFormatter())) }
    }
    picking?.let { isStart ->
        TimePickerFor(if (isStart) start.toLocalTime() else end.toLocalTime(), { time ->
            if (isStart) {
                onStart(start.toLocalDate().atTime(time))
            } else {
                onEnd(start.toLocalDate().atTime(time).let { if (it.isAfter(start)) it else it.plusDays(1) })
            }
        }) { picking = null }
    }
}

@Composable
private fun DayOfWeek.displayName() = getDisplayName(TextStyle.FULL, LocalConfiguration.current.locales[0])

@Composable
internal fun DateTimeRow(
    value: LocalDateTime,
    allDay: Boolean,
    readOnly: Boolean,
    isError: Boolean = false,
    onDate: (LocalDate) -> Unit,
    onTime: (LocalTime) -> Unit,
) {
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    val color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    FormRow(null) {
        TextButton(onClick = { pickDate = true }, enabled = !readOnly, modifier = Modifier.weight(1f)) {
            Text(value.toLocalDate().format(rememberDateFormatter()), color = color, modifier = Modifier.fillMaxWidth())
        }
        if (!allDay) {
            TextButton(onClick = { pickTime = true }, enabled = !readOnly) {
                Text(value.toLocalTime().format(rememberTimeFormatter()), color = color)
            }
        }
    }
    if (pickDate) DatePickerFor(value.toLocalDate(), onDate) { pickDate = false }
    if (pickTime) TimePickerFor(value.toLocalTime(), onTime) { pickTime = false }
}

@Composable
internal fun <T> MenuRow(
    icon: ImageVector?,
    label: String,
    text: String,
    color: Color?,
    enabled: Boolean,
    options: List<Triple<T, String, Color?>>,
    onPick: (T) -> Unit,
    addLabel: String? = null,
    onAdd: (() -> Unit)? = null,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, onClickLabel = label, role = Role.DropdownList) { open = true }
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(40.dp)) {
                if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (color != null) {
                ColorDot(color)
                Spacer(Modifier.width(12.dp))
            }
            Text(text)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (value, label, optionColor) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    leadingIcon = optionColor?.let { { ColorDot(it) } },
                    onClick = {
                        open = false
                        onPick(value)
                    },
                )
            }
            if (onAdd != null && addLabel != null) {
                if (options.isNotEmpty()) HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(addLabel) },
                    leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    onClick = {
                        open = false
                        onAdd()
                    },
                )
            }
        }
    }
}
