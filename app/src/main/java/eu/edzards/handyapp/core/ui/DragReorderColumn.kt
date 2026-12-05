package eu.edzards.handyapp.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import eu.edzards.handyapp.R

/**
 * Short list reordered by dragging the handle at the end of each row. Dragging starts on touch (no long press),
 * ticks on every swap and reports the result once on drop as [onMove] (from, to) in [items] indices. The new order
 * shows immediately and is kept until [items] arrive in that order. Handles also offer Move up / Move down
 * accessibility actions. Not lazy: place it in a scrolling parent when the list can outgrow the screen.
 */
@Composable
fun <T> DragReorderColumn(
    items: List<T>,
    key: (T) -> Any,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    itemContent: @Composable (T) -> Unit,
) {
    val haptics = rememberHaptics()
    val state = remember { ReorderState() }
    val keys = items.map(key)
    LaunchedEffect(keys) {
        if (state.dragged == null && (keys == state.order || keys.toSet() != state.order?.toSet())) state.order = null
    }
    val currentKeys by rememberUpdatedState(keys)
    val currentOnMove by rememberUpdatedState(onMove)
    val shown = state.order?.let { order -> items.sortedBy { order.indexOf(key(it)).takeIf { i -> i >= 0 } ?: Int.MAX_VALUE } } ?: items
    val moveUp = stringResource(R.string.move_up)
    val moveDown = stringResource(R.string.move_down)

    Column(modifier) {
        shown.forEach { item ->
            val k = key(item)
            key(k) {
                val dragged = state.dragged == k
                Row(
                    Modifier
                        .zIndex(if (dragged) 1f else 0f)
                        .graphicsLayer { translationY = if (state.dragged == k) state.offset else 0f }
                        .then(
                            if (dragged) {
                                Modifier
                                    .shadow(6.dp, RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(8.dp))
                            } else {
                                Modifier
                            },
                        )
                        .onSizeChanged { state.heights[k] = it.height },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) { itemContent(item) }
                    Icon(
                        Icons.Filled.DragHandle,
                        contentDescription = stringResource(R.string.reorder),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .padding(12.dp)
                            .semantics {
                                customActions = listOf(
                                    CustomAccessibilityAction(moveUp) { state.step(k, -1, currentKeys)?.into(currentOnMove) != null },
                                    CustomAccessibilityAction(moveDown) { state.step(k, 1, currentKeys)?.into(currentOnMove) != null },
                                )
                            }
                            .pointerInput(k) {
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        state.start(k, currentKeys)
                                        haptics.longPress()
                                    },
                                    onDragEnd = { state.finish(currentKeys)?.into(currentOnMove) },
                                    onDragCancel = { state.finish(currentKeys)?.into(currentOnMove) },
                                    onVerticalDrag = { change, dy ->
                                        change.consume()
                                        if (state.drag(dy)) haptics.tick()
                                    },
                                )
                            },
                    )
                }
            }
        }
    }
}

private fun Pair<Int, Int>.into(block: (Int, Int) -> Unit) = block(first, second)

private class ReorderState {
    /** Displayed key order while it differs from the caller's list. */
    var order by mutableStateOf<List<Any>?>(null)
    var dragged by mutableStateOf<Any?>(null)
    var offset by mutableFloatStateOf(0f)
    val heights = mutableMapOf<Any, Int>()

    fun start(key: Any, keys: List<Any>) {
        order = order ?: keys
        dragged = key
        offset = 0f
    }

    /** Applies [dy] and swaps past every neighbour whose half height is crossed; true when a swap happened. */
    fun drag(dy: Float): Boolean {
        val key = dragged ?: return false
        offset += dy
        var swapped = false
        while (true) {
            val list = order ?: return swapped
            val i = list.indexOf(key)
            val j = if (offset > 0) i + 1 else i - 1
            val h = list.getOrNull(j)?.let { heights[it] } ?: return swapped
            if (kotlin.math.abs(offset) <= h / 2f) return swapped
            order = list.toMutableList().apply { add(j, removeAt(i)) }
            offset += if (offset > 0) -h else h
            swapped = true
        }
    }

    /** Like [step]: from is the key's index in the caller's current [keys], to is its index in the shown order. */
    fun finish(keys: List<Any>): Pair<Int, Int>? {
        val key = dragged ?: return null
        dragged = null
        offset = 0f
        val to = order?.indexOf(key) ?: return null
        val from = keys.indexOf(key)
        return (from to to).takeIf { from >= 0 && to >= 0 && from != to }
    }

    fun step(key: Any, delta: Int, keys: List<Any>): Pair<Int, Int>? {
        val list = order ?: keys
        val from = list.indexOf(key)
        val to = from + delta
        if (from < 0 || to !in list.indices || key !in keys) return null
        order = list.toMutableList().apply { add(to, removeAt(from)) }
        return keys.indexOf(key) to to
    }
}
