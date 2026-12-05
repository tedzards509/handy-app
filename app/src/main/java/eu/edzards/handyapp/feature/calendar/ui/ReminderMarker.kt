package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import eu.edzards.handyapp.R
import kotlin.math.roundToInt

/** Compact reminder at its due time, top edge on [y]: tap edits, the check completes it. */
@Composable
internal fun ReminderMarker(title: String, x: Float, y: Float, width: Float, onClick: () -> Unit, onDone: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .zIndex(5f)
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .width(with(LocalDensity.current) { width.toDp() } - 1.dp)
            .height(20.dp)
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .border(1.dp, colors.outline, shape)
            .clickable(onClick = onClick)
            .padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(12.dp))
        Text(
            title,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 2.dp),
        )
        Icon(
            Icons.Outlined.Check,
            contentDescription = stringResource(R.string.reminder_done),
            tint = colors.primary,
            // full marker height and as wide as narrow columns allow; 48 dp would hide the title in a week view
            modifier = Modifier.fillMaxHeight().width(32.dp).clickable(onClick = onDone).wrapContentSize().size(14.dp),
        )
    }
}
