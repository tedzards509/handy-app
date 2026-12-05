package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import eu.edzards.handyapp.feature.calendar.domain.DragMode
import eu.edzards.handyapp.feature.calendar.domain.GridSpan
import eu.edzards.handyapp.feature.calendar.domain.minutesToPx
import kotlin.math.roundToInt

private val HandleTouch = 14.dp

@Composable
internal fun DraftOutline(
    day: Int,
    segment: GridSpan,
    color: Color,
    title: String,
    timeText: String,
    showTopHandle: Boolean,
    showBottomHandle: Boolean,
    columnPx: Float,
    hourPx: Float,
    onTap: () -> Unit,
    onDragStart: () -> GridSpan?,
    onDrag: (DragMode, base: GridSpan, total: Offset) -> Unit,
    onDragEnd: () -> Unit,
) {
    val density = LocalDensity.current
    val currentTap by rememberUpdatedState(onTap)
    val currentStart by rememberUpdatedState(onDragStart)
    val currentDrag by rememberUpdatedState(onDrag)
    val currentEnd by rememberUpdatedState(onDragEnd)
    val handles by rememberUpdatedState(showTopHandle to showBottomHandle)
    val appear = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(150)) }
    val touchPx = with(density) { HandleTouch.toPx() }
    val heightPx = minutesToPx(segment.duration.toFloat(), hourPx)
    val surface = MaterialTheme.colorScheme.surface

    Box(
        Modifier
            .zIndex(20f)
            .offset {
                IntOffset((day * columnPx).roundToInt(), (minutesToPx(segment.start.toFloat(), hourPx) - touchPx).roundToInt())
            }
            .size(with(density) { columnPx.toDp() }, with(density) { (heightPx + 2 * touchPx).toDp() })
            .graphicsLayer {
                alpha = appear.value
                scaleX = 0.96f + 0.04f * appear.value
            }
            .pointerInput(Unit) { detectTapGestures { currentTap() } }
            .pointerInput(Unit) {
                var mode = DragMode.MOVE
                var base: GridSpan? = null
                var total = Offset.Zero
                detectDragGestures(
                    orientationLock = null,
                    // classify by the down position: the post-slop position drifts into the neighbouring zone
                    onDragStart = { down, _, _ ->
                        val y = down.position.y
                        val (top, bottom) = handles
                        // handle zones reach at most a quarter into the outline so short events keep a move area
                        val inner = minOf(touchPx, (size.height - 2 * touchPx) / 4)
                        mode = when {
                            top && y < touchPx + inner -> DragMode.START
                            bottom && y > size.height - touchPx - inner -> DragMode.END
                            else -> DragMode.MOVE
                        }
                        base = currentStart()
                        total = Offset.Zero
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        total += amount
                        base?.let { currentDrag(mode, it, total) }
                    },
                    onDragEnd = { currentEnd() },
                    onDragCancel = { currentEnd() },
                )
            },
    ) {
        Box(
            Modifier
                .padding(vertical = HandleTouch)
                .fillMaxSize()
                .padding(end = 1.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color.copy(alpha = 0.85f))
                .border(2.dp, color, RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 2.dp),
        ) {
            Column {
                if (title.isNotEmpty()) {
                    Text(
                        title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = onColorFor(color),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(timeText, style = MaterialTheme.typography.labelSmall, color = onColorFor(color), maxLines = 1)
            }
        }
        if (showTopHandle) Handle(color, surface, Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = HandleTouch - 5.dp))
        if (showBottomHandle) {
            Handle(color, surface, Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = HandleTouch - 5.dp))
        }
    }
}

@Composable
private fun Handle(color: Color, fill: Color, modifier: Modifier) {
    Box(
        modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(fill)
            .border(2.dp, color, CircleShape),
    )
}
