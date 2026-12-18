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
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import eu.edzards.handyapp.feature.notes.domain.markdown.InlineType
import eu.edzards.handyapp.feature.notes.domain.markdown.LineKind
import eu.edzards.handyapp.feature.notes.domain.markdown.Selection
import eu.edzards.handyapp.feature.notes.domain.markdown.TextEdit
import eu.edzards.handyapp.feature.notes.domain.markdown.isActive
import eu.edzards.handyapp.feature.notes.domain.markdown.renumber
import eu.edzards.handyapp.feature.notes.domain.markdown.smartEdit

/**
 * Runs the smart-editing rules and renumbering inside the keystroke's edit, so one undo reverts both. It leaves the
 * user's change in place and only adds edits; any edit ends the keyboard's composition, so rules act only on a pure
 * newline, space or backspace (see [smartEdit]) and renumbering writes only numbers that are wrong.
 */
class SmartInputTransformation(private val controller: EditorController) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (changes.changeCount == 0) return
        if (changes.changeCount == 1) {
            val range = changes.getRange(0)
            val original = changes.getOriginalRange(0)
            var inserted = asCharSequence().substring(range.min, range.max)
            if ('\r' in inserted) {
                inserted = inserted.replace("\r\n", "\n").replace('\r', '\n')
                replace(range.min, range.max, inserted)
            }
            val change = TextEdit(original.min, original.max, inserted)
            val selection = Selection(originalSelection.start, originalSelection.end)
            smartEdit(originalText, selection, change, controller.parse(originalText))?.let { result ->
                result.edits.asReversed().forEach { replace(it.start, it.end, it.text) }
                this.selection = TextRange(result.selection.start, result.selection.end)
                // An insertion would merge with the typing before it into one undo step; rewriting the character
                // before it records a replacement, which undo never merges.
                val start = changes.getRange(0).min
                if (changes.changeCount == 1 && changes.getOriginalRange(0).collapsed && start > 0) {
                    replace(start - 1, start, asCharSequence().substring(start - 1, start))
                }
            }
        }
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

    /** Space above and below a heading, by its number of '#' (the extra line height is split evenly). */
    val headingSpacing = listOf(44, 38, 32).map {
        ParagraphStyle(lineHeight = it.sp, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None))
    }

    /** Small space below the title; nothing sits above it. */
    val titleSpacing = ParagraphStyle(lineHeight = 44.sp, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Top, LineHeightStyle.Trim.None))
}

/** Displayed in place of a '\n' next to a paragraph-styled line (see [LivePreviewTransformation]). */
const val LINE_BREAK = '\u200B'

/** Live preview: hides markers on inactive lines (see [livePreview]) and styles every line. */
class LivePreviewTransformation(private val controller: EditorController, private val styles: MarkdownStyles) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        val text = asCharSequence().toString()
        val cursor = if (controller.editing) Selection(selection.start, selection.end) else null
        val lines = controller.parse(text)
        val map = controller.displayMap(text, cursor)
        map.replacements.asReversed().forEach { replace(it.start, it.end, it.text) }
        // A paragraph style turns each '\n' at its edges into an extra empty line, so those '\n' are displayed as a
        // zero-width space (same length: offsets and the DisplayMap stay valid) and the paragraph break is the newline.
        val titleLine = lines.firstOrNull { it.kind != LineKind.Blank }?.takeIf { it.kind == LineKind.Paragraph || it.kind is LineKind.Heading }
        val spaced = lines.mapNotNull { line ->
            val kind = line.kind
            when {
                line == titleLine -> line to styles.titleSpacing
                kind is LineKind.Heading -> line to styles.headingSpacing[kind.level - 1]
                else -> null
            }
        }
        for ((line) in spaced) {
            for (newline in listOf(line.start - 1, line.end)) {
                if (newline in text.indices && text[newline] == '\n') {
                    val at = map.toDisplayed(newline)
                    replace(at, at + 1, LINE_BREAK.toString())
                }
            }
        }

        fun style(style: SpanStyle, start: Int, end: Int) {
            val from = map.toDisplayed(start)
            val to = map.toDisplayed(end)
            if (to > from) addStyle(style, from, to)
        }
        for ((line, spacing) in spaced) {
            val from = map.toDisplayed(line.start)
            val to = map.toDisplayed(line.end) + if (line.end < text.length) 1 else 0
            addStyle(spacing, from, to)
        }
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
