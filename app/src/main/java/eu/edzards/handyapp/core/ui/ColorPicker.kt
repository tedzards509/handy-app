package eu.edzards.handyapp.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R
import android.graphics.Color as AndroidColor

/** ARGB color presets (Google Calendar palette); the first is the default for new calendars and categories. */
val COLOR_PRESETS = listOf(
    0xFF039BE5, 0xFF7986CB, 0xFF33B679, 0xFF8E24AA, 0xFFE67C73, 0xFFF6BF26, 0xFFF4511E, 0xFF616161,
).map { it.toInt() }

private val presetNames = listOf(
    R.string.color_peacock, R.string.color_lavender, R.string.color_sage, R.string.color_grape,
    R.string.color_flamingo, R.string.color_banana, R.string.color_tangerine, R.string.color_graphite,
)

@Composable
fun ColorDot(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(14.dp).background(color, CircleShape))
}

/** Preset swatches plus a custom swatch that reveals hue, saturation and brightness sliders. Colors are ARGB ints. */
@Composable
fun ColorPicker(color: Int, onColorChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    var custom by remember { mutableStateOf(color !in COLOR_PRESETS) }
    // Kept separately so hue survives while saturation or brightness is zero.
    var hsv by remember { mutableStateOf(FloatArray(3).also { AndroidColor.colorToHSV(color, it) }.toList()) }
    fun setHsv(index: Int, value: Float) {
        hsv = hsv.toMutableList().also { it[index] = value }
        onColorChange(AndroidColor.HSVToColor(hsv.toFloatArray()))
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            COLOR_PRESETS.forEachIndexed { i, preset ->
                Swatch(Color(preset), stringResource(presetNames[i]), selected = !custom && color == preset) {
                    haptics.tick()
                    custom = false
                    onColorChange(preset)
                }
            }
            Swatch(
                if (custom) Color(color) else MaterialTheme.colorScheme.surfaceVariant,
                stringResource(R.string.color_custom),
                selected = custom,
                icon = Icons.Outlined.Palette,
            ) {
                haptics.tick()
                custom = true
                onColorChange(AndroidColor.HSVToColor(hsv.toFloatArray()))
            }
        }
        if (custom) {
            listOf(R.string.color_hue to 360f, R.string.color_saturation to 1f, R.string.color_brightness to 1f)
                .forEachIndexed { i, (label, max) ->
                    val description = stringResource(label)
                    Slider(
                        value = hsv[i],
                        onValueChange = { setHsv(i, it) },
                        valueRange = 0f..max,
                        modifier = Modifier.semantics { contentDescription = description },
                    )
                }
        }
    }
}

@Composable
private fun Swatch(color: Color, label: String, selected: Boolean, icon: ImageVector? = null, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(color)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (color.luminance() > 0.5f) Color.Black else Color.White
        (if (selected) Icons.Outlined.Check else icon)?.let { Icon(it, contentDescription = null, tint = tint) }
    }
}
