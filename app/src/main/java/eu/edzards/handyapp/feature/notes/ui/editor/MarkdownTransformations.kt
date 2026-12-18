@file:OptIn(ExperimentalFoundationApi::class)

package eu.edzards.handyapp.feature.notes.ui.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import eu.edzards.handyapp.feature.notes.domain.markdown.InlineType
import eu.edzards.handyapp.feature.notes.domain.markdown.LineKind
import eu.edzards.handyapp.feature.notes.domain.markdown.Selection
import eu.edzards.handyapp.feature.notes.domain.markdown.TextEdit
import eu.edzards.handyapp.feature.notes.domain.markdown.ellipsisAt
import eu.edzards.handyapp.feature.notes.domain.markdown.hiddenRanges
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

/** Span styles of the live preview, built once per theme. No ParagraphStyle: it adds an empty line at each '\n'. */
class MarkdownStyles(colors: ColorScheme) {
    val dim = SpanStyle(color = colors.onSurfaceVariant.copy(alpha = 0.4f))
    val marker = SpanStyle(color = colors.onSurfaceVariant)
    val transparent = SpanStyle(color = Color.Transparent)

    /** Drawn at (nearly) zero width: the characters stay in the text the keyboard reads, but take no room. */
    val hidden = SpanStyle(color = Color.Transparent, fontSize = 0.01.sp, letterSpacing = 0.sp)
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

    /**
     * Line spacing comes from the size of each line's '\n' (a line is as tall as its largest character; about two
     * thirds of the extra room lands above the text): a little for every hard line break, more for headings by their
     * number of '#', and for the title.
     */
    val lineBreak = spacing(17)
    val headingBreaks = listOf(31, 27, 23).map(::spacing)
    val titleBreak = spacing(31)

    private fun spacing(size: Int) = SpanStyle(color = Color.Transparent, fontSize = size.sp)
}

/**
 * Live preview by styles only: the displayed text is the stored text, character for character, because the keyboard
 * reads the displayed text and edits the stored one. Inactive lines shrink their markers (see [hiddenRanges]).
 */
class LivePreviewTransformation(private val controller: EditorController, private val styles: MarkdownStyles) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        val text = asCharSequence()
        val cursor = if (controller.editing) Selection(selection.start, selection.end) else null
        val lines = controller.parse(text)
        val titleLine = lines.firstOrNull { it.kind != LineKind.Blank }?.takeIf { it.kind == LineKind.Paragraph || it.kind is LineKind.Heading }

        fun style(style: SpanStyle, start: Int, end: Int) {
            if (end > start) addStyle(style, start, end)
        }
        for (line in lines) {
            val active = line.isActive(cursor)
            val kind = line.kind
            when (kind) {
                is LineKind.Heading -> if (active) style(styles.dim, line.markerStart, line.contentStart)
                is LineKind.Bullet, is LineKind.Ordered -> style(styles.marker, line.markerStart, line.contentStart)
                is LineKind.Task -> {
                    style(styles.transparent, line.markerStart, line.contentStart)
                    if (kind.checked) style(styles.checked, line.contentStart, line.end)
                }
                LineKind.Quote -> {
                    style(styles.transparent, line.markerStart, line.contentStart)
                    style(styles.muted, line.contentStart, line.end)
                }
                LineKind.Rule -> style(if (active) styles.dim else styles.transparent, line.start, line.end)
                LineKind.FenceOpen, LineKind.FenceClose -> style(styles.dim, line.start, line.end)
                LineKind.CodeLine -> style(styles.codeBlock, line.start, line.end)
                else -> Unit
            }
            when {
                line == titleLine -> style(styles.title, line.contentStart, line.end)
                kind is LineKind.Heading -> style(styles.headings[kind.level - 1], line.contentStart, line.end)
            }
            if (line.end < text.length) {
                val spacing = when {
                    line == titleLine -> styles.titleBreak
                    kind is LineKind.Heading -> styles.headingBreaks[kind.level - 1]
                    else -> styles.lineBreak
                }
                addStyle(spacing, line.end, line.end + 1)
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
            if (!active) {
                hiddenRanges(line, text).forEach { style(styles.hidden, it.start, it.end) }
                line.spans.forEach { span -> ellipsisAt(span, text)?.let { style(styles.transparent, it, it + 1) } }
            }
        }
    }
}
