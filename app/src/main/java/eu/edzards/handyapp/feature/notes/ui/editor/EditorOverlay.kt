package eu.edzards.handyapp.feature.notes.ui.editor

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.feature.notes.domain.markdown.DisplayMap
import eu.edzards.handyapp.feature.notes.domain.markdown.InlineSpan
import eu.edzards.handyapp.feature.notes.domain.markdown.LineKind
import eu.edzards.handyapp.feature.notes.domain.markdown.MarkdownLine
import eu.edzards.handyapp.feature.notes.domain.markdown.Selection
import eu.edzards.handyapp.feature.notes.domain.markdown.checklistAt
import eu.edzards.handyapp.feature.notes.domain.markdown.checklistStarts
import eu.edzards.handyapp.feature.notes.domain.markdown.isActive
import eu.edzards.handyapp.feature.notes.domain.markdown.isCode
import eu.edzards.handyapp.feature.notes.domain.markdown.isLink
import eu.edzards.handyapp.feature.notes.domain.markdown.lineIndexAt
import kotlin.math.abs
import kotlin.math.max

internal val TextStart = 16.dp
internal val TextTop = 8.dp
internal val Gutter = 40.dp

internal class OverlayColors(val outline: Color, val primary: Color, val onPrimary: Color, val muted: Color, val codeBackground: Color)

/** Where a stored line sits in the layout: displayed offsets are clamped to the (possibly one frame old) layout. */
private class Geometry(val layout: TextLayoutResult, val map: DisplayMap) {
    private val length = layout.layoutInput.text.length
    fun displayed(stored: Int) = map.toDisplayed(stored).coerceIn(0, length)
    fun firstLayoutLine(line: MarkdownLine) = layout.getLineForOffset(displayed(line.start))
    fun lastLayoutLine(line: MarkdownLine) = layout.getLineForOffset(displayed(line.end))
    fun x(stored: Int) = layout.getHorizontalPosition(displayed(stored), true)
}

internal fun DrawScope.drawBackgrounds(layout: TextLayoutResult, map: DisplayMap, lines: List<MarkdownLine>, colors: OverlayColors) {
    val g = Geometry(layout, map)
    val origin = Offset(TextStart.toPx(), TextTop.toPx())
    var i = 0
    while (i < lines.size) {
        if (!lines[i].kind.isCode) {
            i++
            continue
        }
        var last = i
        while (last + 1 < lines.size && lines[last + 1].kind.isCode && lines[last].kind != LineKind.FenceClose) last++
        val top = layout.getLineTop(g.firstLayoutLine(lines[i]))
        val bottom = layout.getLineBottom(g.lastLayoutLine(lines[last]))
        val pad = 6.dp.toPx()
        drawRoundRect(
            colors.codeBackground,
            topLeft = origin + Offset(-pad, top),
            size = Size(layout.size.width + 2 * pad, bottom - top),
            cornerRadius = CornerRadius(8.dp.toPx()),
        )
        i = last + 1
    }
}

internal fun DrawScope.drawMarkers(
    layout: TextLayoutResult,
    map: DisplayMap,
    lines: List<MarkdownLine>,
    cursor: Selection?,
    colors: OverlayColors,
    more: Painter,
) {
    val g = Geometry(layout, map)
    val origin = Offset(TextStart.toPx(), TextTop.toPx())
    val starts = checklistStarts(lines).toHashSet()
    lines.forEachIndexed { index, line ->
        val kind = line.kind
        if (kind !is LineKind.Task && kind != LineKind.Quote && kind != LineKind.Rule) return@forEachIndexed
        val first = g.firstLayoutLine(line)
        val top = layout.getLineTop(first)
        val bottom = layout.getLineBottom(first)
        val centerY = origin.y + (top + bottom) / 2
        when (kind) {
            is LineKind.Task -> {
                val size = 20.dp.toPx()
                val left = origin.x + g.x(line.markerStart)
                val boxTop = centerY - size / 2
                val radius = CornerRadius(6.dp.toPx())
                if (kind.checked) {
                    drawRoundRect(colors.primary, Offset(left, boxTop), Size(size, size), radius)
                    val check = Path().apply {
                        moveTo(left + size * 0.25f, boxTop + size * 0.52f)
                        lineTo(left + size * 0.43f, boxTop + size * 0.70f)
                        lineTo(left + size * 0.76f, boxTop + size * 0.33f)
                    }
                    drawPath(check, colors.onPrimary, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                } else {
                    drawRoundRect(colors.outline, Offset(left, boxTop), Size(size, size), radius, style = Stroke(2.dp.toPx()))
                }
                if (index in starts) {
                    val icon = 24.dp.toPx()
                    translate(origin.x + layout.size.width + (Gutter.toPx() - icon) / 2, centerY - icon / 2) {
                        with(more) { draw(Size(icon, icon), colorFilter = ColorFilter.tint(colors.muted)) }
                    }
                }
            }
            LineKind.Quote -> {
                val lastBottom = layout.getLineBottom(g.lastLayoutLine(line))
                drawRect(colors.muted, Offset(origin.x + g.x(line.markerStart), origin.y + top), Size(3.dp.toPx(), lastBottom - top))
            }
            else -> if (!line.isActive(cursor)) {
                drawRect(colors.outline, Offset(origin.x, centerY), Size(layout.size.width.toFloat(), 1.dp.toPx()))
            }
        }
    }
}

internal sealed interface EditorHit {
    data class Checkbox(val line: Int) : EditorHit
    data class ChecklistMenu(val line: Int, val anchor: Offset) : EditorHit
    data class Link(val span: InlineSpan, val stored: Int) : EditorHit

    /** A tap past the end of a line whose newline is displayed as [LINE_BREAK]; [stored] is that line's end. */
    data class LineEnd(val stored: Int) : EditorHit
}

/** What a touch at [position] (in the editor box) hits: a checkbox, a checklist's ⋮ button, a link, or nothing. */
internal fun Density.hitTest(layout: TextLayoutResult, map: DisplayMap, lines: List<MarkdownLine>, position: Offset): EditorHit? {
    val g = Geometry(layout, map)
    val origin = Offset(TextStart.toPx(), TextTop.toPx())
    val pos = position - origin
    if (pos.y < 0 || pos.y > layout.size.height || lines.isEmpty()) return null
    val layoutLine = layout.getLineForVerticalPosition(pos.y)
    val index = lines.lineIndexAt(map.toStored(layout.getLineStart(layoutLine)))
    val line = lines[index]
    if (line.kind is LineKind.Task && g.firstLayoutLine(line) == layoutLine) {
        val x0 = g.x(line.markerStart)
        val x1 = g.x(line.contentStart)
        if (abs(pos.x - (x0 + x1) / 2) <= max((x1 - x0) / 2, 24.dp.toPx())) return EditorHit.Checkbox(index)
        if (pos.x > layout.size.width && checklistAt(lines, index)?.first()?.first == index) {
            return EditorHit.ChecklistMenu(index, origin + Offset(layout.size.width.toFloat(), layout.getLineBottom(layoutLine)))
        }
    }
    val near = layout.getOffsetForPosition(pos)
    for (displayed in listOf(near, near - 1)) {
        if (displayed !in 0 until layout.layoutInput.text.length || !layout.getBoundingBox(displayed).contains(pos)) continue
        val stored = map.toStored(displayed)
        val span = lines[lines.lineIndexAt(stored)].spans.firstOrNull { it.type.isLink && stored >= it.start && stored < it.end }
        if (span != null) return EditorHit.Link(span, stored)
    }
    // The field would place the cursor after the zero-width break, which is the start of the next line.
    val end = layout.getLineEnd(layoutLine)
    if (near == end && end > 0 && layout.layoutInput.text[end - 1] == LINE_BREAK) return EditorHit.LineEnd(map.toStored(end - 1))
    return null
}
