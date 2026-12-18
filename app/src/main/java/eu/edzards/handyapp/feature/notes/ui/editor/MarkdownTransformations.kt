@file:OptIn(ExperimentalFoundationApi::class)

package eu.edzards.handyapp.feature.notes.ui.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import eu.edzards.handyapp.feature.notes.domain.markdown.InlineType
import eu.edzards.handyapp.feature.notes.domain.markdown.LineKind
import eu.edzards.handyapp.feature.notes.domain.markdown.Selection
import eu.edzards.handyapp.feature.notes.domain.markdown.TextEdit
import eu.edzards.handyapp.feature.notes.domain.markdown.isActive
import eu.edzards.handyapp.feature.notes.domain.markdown.renumber
import eu.edzards.handyapp.feature.notes.domain.markdown.smartEdit

/** Runs the smart-editing rules and renumbering inside the keystroke's edit, so one undo reverts both. */
class SmartInputTransformation(private val controller: EditorController) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (changes.changeCount == 0) return
        if (changes.changeCount == 1) {
            val range = changes.getRange(0)
            val original = changes.getOriginalRange(0)
            val change = TextEdit(original.min, original.max, asCharSequence().substring(range.min, range.max))
            val selection = Selection(originalSelection.start, originalSelection.end)
            smartEdit(originalText, selection, change, controller.parse(originalText))?.let { result ->
                revertAllChanges()
                result.edits.asReversed().forEach { replace(it.start, it.end, it.text) }
                this.selection = TextRange(result.selection.start, result.selection.end)
            }
        }
        if (changes.changeCount == 0) return
        val text = asCharSequence()
        val from = changes.getRange(0).min
        val to = changes.getRange(changes.changeCount - 1).max
        renumber(controller.parse(text), text, from, to).asReversed().forEach { replace(it.start, it.end, it.text) }
    }
}

/** Span and paragraph styles of the live preview, built once per theme. */
class MarkdownStyles(colors: ColorScheme) {
    val dim = SpanStyle(color = colors.onSurfaceVariant.copy(alpha = 0.4f))
    val marker = SpanStyle(color = colors.onSurfaceVariant)
    val hidden = SpanStyle(color = Color.Transparent)
    val muted = SpanStyle(color = colors.onSurfaceVariant)
    val checked = SpanStyle(color = colors.onSurfaceVariant, textDecoration = TextDecoration.LineThrough)
    val title = SpanStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold)
    val headings = listOf(22, 19, 17).map { SpanStyle(fontSize = it.sp, fontWeight = FontWeight.Bold) }
    val bold = SpanStyle(fontWeight = FontWeight.Bold)
    val italic = SpanStyle(fontStyle = FontStyle.Italic)
    val strike = SpanStyle(textDecoration = TextDecoration.LineThrough)
    val code = SpanStyle(fontFamily = FontFamily.Monospace, background = colors.surfaceVariant)
    val codeBlock = SpanStyle(fontFamily = FontFamily.Monospace)
    val link = SpanStyle(color = colors.primary, textDecoration = TextDecoration.Underline)
    private val hanging = HashMap<Int, ParagraphStyle>()

    /** Wrapped lines align with the text after an indent plus marker of [columns] characters. */
    fun hanging(columns: Int) = hanging.getOrPut(columns) { ParagraphStyle(textIndent = TextIndent(restLine = (columns * 0.55).em)) }
}

/** Live preview: hides markers on inactive lines (see [livePreview]) and styles every line. */
class LivePreviewTransformation(private val controller: EditorController, private val styles: MarkdownStyles) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        val text = asCharSequence().toString()
        val cursor = if (controller.editing) Selection(selection.start, selection.end) else null
        val lines = controller.parse(text)
        val map = controller.displayMap(text, cursor)
        map.replacements.asReversed().forEach { replace(it.start, it.end, it.text) }

        fun style(style: SpanStyle, start: Int, end: Int) {
            val from = map.toDisplayed(start)
            val to = map.toDisplayed(end)
            if (to > from) addStyle(style, from, to)
        }
        val titleLine = lines.firstOrNull { it.kind != LineKind.Blank }?.takeIf { it.kind == LineKind.Paragraph || it.kind is LineKind.Heading }
        for (line in lines) {
            val active = line.isActive(cursor)
            when (val kind = line.kind) {
                is LineKind.Heading -> if (active) style(styles.dim, line.markerStart, line.contentStart)
                is LineKind.Bullet, is LineKind.Ordered -> style(styles.marker, line.markerStart, line.contentStart)
                is LineKind.Task -> {
                    style(styles.hidden, line.markerStart, line.contentStart)
                    if (kind.checked) style(styles.checked, line.contentStart, line.end)
                }
                LineKind.Quote -> {
                    style(styles.hidden, line.markerStart, line.contentStart)
                    style(styles.muted, line.contentStart, line.end)
                }
                LineKind.Rule -> style(if (active) styles.dim else styles.hidden, line.start, line.end)
                LineKind.FenceOpen, LineKind.FenceClose -> style(styles.dim, line.start, line.end)
                LineKind.CodeLine -> style(styles.codeBlock, line.start, line.end)
                else -> Unit
            }
            if (line == titleLine) {
                style(styles.title, line.contentStart, line.end)
            } else if (line.kind is LineKind.Heading) {
                style(styles.headings[(line.kind as LineKind.Heading).level - 1], line.contentStart, line.end)
            }
            if (line.kind.let { it is LineKind.Bullet || it is LineKind.Ordered || it is LineKind.Task || it == LineKind.Quote }) {
                val from = map.toDisplayed(line.start)
                val to = map.toDisplayed(line.end)
                if (to > from) addStyle(styles.hanging(line.contentStart - line.start), from, to)
            }
            for (span in line.spans) {
                when (span.type) {
                    InlineType.Bold -> style(styles.bold, span.contentStart, span.contentEnd)
                    InlineType.Italic -> style(styles.italic, span.contentStart, span.contentEnd)
                    InlineType.Strike -> style(styles.strike, span.contentStart, span.contentEnd)
                    InlineType.Code -> style(styles.code, span.contentStart, span.contentEnd)
                    InlineType.Link, InlineType.Url, InlineType.Email -> style(styles.link, span.contentStart, span.contentEnd)
                    InlineType.Escape -> Unit
                }
                if (active && span.type != InlineType.Url && span.type != InlineType.Email) {
                    style(styles.dim, span.start, span.contentStart)
                    style(styles.dim, span.contentEnd, span.end)
                }
            }
        }
    }
}
