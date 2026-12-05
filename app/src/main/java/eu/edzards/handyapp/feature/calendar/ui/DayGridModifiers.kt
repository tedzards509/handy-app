package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import kotlin.math.abs
import kotlin.math.roundToInt

/** [visible] of [count] equal columns fill the width; the rest overflow, shifted horizontally by [offset] px. */
internal fun Modifier.strip(count: Int, visible: Int, offset: () -> Float) = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val stripWidth = width * count / visible
    val placeable = measurable.measure(constraints.copy(minWidth = stripWidth, maxWidth = stripWidth))
    layout(width, placeable.height) { placeable.place(offset().roundToInt(), 0) }
}

/** Intercepts two-finger gestures before children and scrolling see them; reports vertical span changes. */
internal fun Modifier.verticalPinch(onZoom: (factor: Float, focusY: Float) -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val pressed = event.changes.filter { it.pressed }
            if (pressed.size >= 2) {
                val (a, b) = pressed
                val previous = abs(a.previousPosition.y - b.previousPosition.y)
                val current = abs(a.position.y - b.position.y)
                if (previous > 24f) onZoom(current / previous, (a.position.y + b.position.y) / 2)
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
    }
}
