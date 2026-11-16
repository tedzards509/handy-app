package eu.edzards.handyapp.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R
import kotlin.math.roundToInt
import android.graphics.Color as AndroidColor

/** ARGB color presets (Google Calendar palette); the first is the default for new calendars and categories. */
val COLOR_PRESETS = listOf(
    0xFF039BE5, 0xFF7986CB, 0xFF33B679, 0xFF8E24AA, 0xFFE67C73, 0xFFF6BF26, 0xFFF4511E, 0xFF616161,
).map { it.toInt() }

private val presetNames = listOf(
    R.string.color_peacock, R.string.color_lavender, R.string.color_sage, R.string.color_grape,
    R.string.color_flamingo, R.string.color_banana, R.string.color_tangerine, R.string.color_graphite,
)

/** `RRGGBB` (no `#`, alpha dropped). */
fun colorToHex(color: Int): String = "%06X".format(color and 0xFFFFFF)

/** Opaque ARGB from `RRGGBB` with an optional `#`, or null when it is not six hex digits. */
fun parseHexColor(text: String): Int? =
    text.removePrefix("#").takeIf { it.length == 6 }?.toIntOrNull(16)?.let { it or 0xFF000000.toInt() }

@Composable
fun ColorDot(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(14.dp).background(color, CircleShape))
}

/** Preset swatches plus a custom swatch that opens [ColorPickerDialog]. Colors are ARGB ints. */
@Composable
fun ColorPicker(color: Int, onColorChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    var dialog by rememberSaveable { mutableStateOf(false) }
    val custom = color !in COLOR_PRESETS
    Presets(color, modifier, onPick = { haptics.tick(); onColorChange(it) }) {
        Swatch(
            if (custom) Color(color) else MaterialTheme.colorScheme.surfaceVariant,
            stringResource(R.string.color_custom),
            selected = custom,
            icon = Icons.Outlined.Palette,
        ) { haptics.tick(); dialog = true }
    }
    if (dialog) ColorPickerDialog(color, onDismiss = { dialog = false }) { dialog = false; onColorChange(it) }
}

/** Saturation/brightness area, hue slider, hex field and presets, with a preview. [onSave] gets ARGB. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorPickerDialog(initial: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    val haptics = rememberHaptics()
    // HSV kept separately so hue survives while saturation or brightness is zero.
    var hsv by remember { mutableStateOf(FloatArray(3).also { AndroidColor.colorToHSV(initial, it) }.toList()) }
    var hex by remember { mutableStateOf(colorToHex(initial)) }
    val color = AndroidColor.HSVToColor(hsv.toFloatArray())
    fun setHsv(h: Float = hsv[0], s: Float = hsv[1], v: Float = hsv[2]) {
        hsv = listOf(h, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
        hex = colorToHex(AndroidColor.HSVToColor(hsv.toFloatArray()))
    }
    fun setColor(argb: Int) {
        hsv = FloatArray(3).also { AndroidColor.colorToHSV(argb, it) }.toList()
        hex = colorToHex(argb)
    }

    EditorDialog(onDismiss = onDismiss, onSave = { onSave(color) }, title = stringResource(R.string.color_custom)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Color(color)))
            OutlinedTextField(
                hex,
                { text ->
                    val digits = text.removePrefix("#").uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                    hex = digits
                    parseHexColor(digits)?.let { argb -> setColor(argb) }
                },
                label = { Text(stringResource(R.string.color_hex)) },
                prefix = { Text("#") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            )
        }
        ShadeArea(hsv[0], hsv[1], hsv[2]) { s, v -> setHsv(s = s, v = v) }
        val hueLabel = stringResource(R.string.color_hue)
        Slider(
            value = hsv[0],
            onValueChange = { setHsv(h = it) },
            valueRange = 0f..360f,
            modifier = Modifier.semantics { contentDescription = hueLabel },
            track = {
                Box(
                    Modifier.fillMaxWidth().height(12.dp).clip(CircleShape)
                        .background(Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f % 360f, 1f, 1f) })),
                )
            },
        )
        Presets(color, onPick = { haptics.tick(); setColor(it) })
    }
}

/** Saturation left to right, brightness bottom to top, for [hue]. */
@Composable
private fun ShadeArea(hue: Float, saturation: Float, value: Float, onChange: (Float, Float) -> Unit) {
    val label = stringResource(R.string.color_shade)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1.6f)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
            .semantics { contentDescription = label },
    ) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        fun pick(p: Offset) = onChange(p.x / w, 1f - p.y / h)
        Box(
            Modifier
                .matchParentSize()
                .pointerInput(w, h) { detectTapGestures { pick(it) } }
                .pointerInput(w, h) { detectDragGestures(onDragStart = ::pick) { change, _ -> pick(change.position) } },
        )
        val thumb = 20.dp
        val half = with(LocalDensity.current) { (thumb / 2).roundToPx() }
        Box(
            Modifier
                .offset { IntOffset((saturation * w).roundToInt() - half, ((1f - value) * h).roundToInt() - half) }
                .size(thumb)
                .border(2.dp, Color.White, CircleShape)
                .border(3.dp, Color.Black.copy(alpha = 0.3f), CircleShape),
        )
    }
}

@Composable
private fun Presets(color: Int, modifier: Modifier = Modifier, onPick: (Int) -> Unit, trailing: @Composable () -> Unit = {}) {
    FlowRow(modifier.selectableGroup(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
        COLOR_PRESETS.forEachIndexed { i, preset ->
            Swatch(Color(preset), stringResource(presetNames[i]), selected = color == preset) { onPick(preset) }
        }
        trailing()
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
