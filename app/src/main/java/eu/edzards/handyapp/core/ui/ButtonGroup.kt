package eu.edzards.handyapp.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// M3 Expressive small button group: 40dp tall, 2dp gaps when connected, 8dp inner corners.
private val Height = 40.dp
private val Full = Height / 2
private val Inner = 8.dp
private val Squared = 12.dp

/**
 * Material 3 Expressive button group with at most one selected option. Tapping the selected option calls [onSelect]
 * again, so callers can deselect. [connected] buttons share the full width in one row (keep labels short, up to ~5
 * options; numbers up to 10); otherwise buttons wrap, for user-defined labels.
 */
@Composable
fun <T> SingleChoiceButtonGroup(
    options: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    icon: ((T) -> ImageVector?)? = null,
    connected: Boolean = true,
) {
    val haptics = rememberHaptics()
    ButtonGroupLayout(options, connected, modifier.selectableGroup()) { i, option, itemModifier ->
        val on = option == selected
        GroupButton(
            on, label(option), icon?.invoke(option), i, options.size, connected,
            itemModifier.selectable(on, role = Role.RadioButton) { haptics.tick(); onSelect(option) },
        )
    }
}

/** Multi-select variant of [SingleChoiceButtonGroup]; [onToggle] receives the tapped option. */
@Composable
fun <T> MultiChoiceButtonGroup(
    options: List<T>,
    selected: Collection<T>,
    onToggle: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    icon: ((T) -> ImageVector?)? = null,
    connected: Boolean = true,
) {
    val haptics = rememberHaptics()
    ButtonGroupLayout(options, connected, modifier) { i, option, itemModifier ->
        val on = option in selected
        GroupButton(
            on, label(option), icon?.invoke(option), i, options.size, connected,
            itemModifier.toggleable(on, role = Role.Checkbox) { haptics.toggle(it); onToggle(option) },
        )
    }
}

@Composable
private fun <T> ButtonGroupLayout(
    options: List<T>,
    connected: Boolean,
    modifier: Modifier,
    button: @Composable (Int, T, Modifier) -> Unit,
) {
    if (connected) {
        Row(modifier.fillMaxWidth(), Arrangement.spacedBy(2.dp)) {
            options.forEachIndexed { i, option -> button(i, option, Modifier.weight(1f)) }
        }
    } else {
        FlowRow(modifier, Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, option -> button(i, option, Modifier) }
        }
    }
}

/** Connected: outer ends round, selected morphs fully round. Standalone: round, selected morphs to squarer. */
internal fun groupCorners(selected: Boolean, index: Int, count: Int, connected: Boolean): Pair<Dp, Dp> = when {
    !connected -> if (selected) Squared to Squared else Full to Full
    selected -> Full to Full
    else -> (if (index == 0) Full else Inner) to (if (index == count - 1) Full else Inner)
}

@Composable
private fun GroupButton(
    selected: Boolean,
    text: String,
    icon: ImageVector?,
    index: Int,
    count: Int,
    connected: Boolean,
    modifier: Modifier,
) {
    val (startTarget, endTarget) = groupCorners(selected, index, count, connected)
    val start by animateDpAsState(startTarget, label = "groupStart")
    val end by animateDpAsState(endTarget, label = "groupEnd")
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(if (selected) colors.primary else colors.surfaceContainerHighest, label = "groupBg")
    val content by animateColorAsState(if (selected) colors.onPrimary else colors.onSurfaceVariant, label = "groupFg")
    // Clip before the click modifier so the ripple follows the morphing shape.
    Row(
        Modifier
            .height(Height)
            .clip(RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end))
            .background(container)
            .then(modifier)
            .padding(horizontal = if (connected) 4.dp else 16.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = content, modifier = Modifier.size(18.dp)) }
        Text(text, color = content, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
