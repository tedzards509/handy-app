package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.calendar.domain.GridSpan
import eu.edzards.handyapp.feature.calendar.domain.Placement
import eu.edzards.handyapp.feature.calendar.domain.minutesToPx
import java.time.ZoneId
import kotlin.math.roundToInt

internal data class PlacedEvent(val event: Event, val day: Int, val segment: GridSpan, val placement: Placement)

@Composable
internal fun EventBlock(
    item: PlacedEvent,
    color: Color,
    zone: ZoneId,
    dimmed: Boolean,
    columnPx: Float,
    hourPx: Float,
    onTap: () -> Unit,
    onLongPress: (() -> Unit)?,
    onDrag: (total: Offset) -> Unit,
    onRelease: (moved: Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val currentTap by rememberUpdatedState(onTap)
    val currentLongPress by rememberUpdatedState(onLongPress)
    val currentDrag by rememberUpdatedState(onDrag)
    val currentRelease by rememberUpdatedState(onRelease)
    val (event, day, segment, placement) = item
    val height = minutesToPx(maxOf(segment.duration, MIN_VISUAL_MINUTES).toFloat(), hourPx)
    val (background, content) = eventFill(event, color)
    Box(
        Modifier
            .zIndex(placement.depth.toFloat())
            .offset {
                IntOffset(
                    ((day + placement.left) * columnPx).roundToInt(),
                    minutesToPx(segment.start.toFloat(), hourPx).roundToInt(),
                )
            }
            .size(with(density) { (placement.width * columnPx).toDp() - 1.dp }, with(density) { height.toDp() - 1.dp })
            .graphicsLayer { alpha = if (dimmed) 0.35f else 1f }
            .clip(RoundedCornerShape(4.dp))
            .then(if (placement.depth > 0) Modifier.border(1.dp, MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp)) else Modifier)
            .pointerInput(event.id) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var cancelled = false
                    val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        waitForUpOrCancellation().also { if (it == null) cancelled = true }
                    }
                    val longPress = currentLongPress
                    when {
                        up != null -> {
                            up.consume()
                            currentTap()
                        }
                        cancelled -> Unit
                        longPress == null -> waitForUpOrCancellation()?.consume()
                        else -> {
                            longPress()
                            var total = Offset.Zero
                            var moved = false
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                total += change.positionChange()
                                change.consume()
                                if (!moved && total.getDistance() > viewConfiguration.touchSlop) moved = true
                                if (moved) currentDrag(total)
                            }
                            currentRelease(moved)
                        }
                    }
                }
            }
            .semantics(mergeDescendants = true) {
                onClick {
                    currentTap()
                    true
                }
            }
            .eventBackground(event, background, RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Column {
            Text(
                event.title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = if (segment.duration < 45) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (segment.duration >= 45) {
                Text(
                    eventTimeText(event, zone),
                    style = MaterialTheme.typography.labelSmall,
                    color = content,
                    maxLines = 1,
                )
            }
        }
    }
}
