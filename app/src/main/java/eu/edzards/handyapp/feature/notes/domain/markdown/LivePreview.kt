package eu.edzards.handyapp.feature.notes.domain.markdown

/** True for every line touched by [selection]; null means the reading state, where no line is active. */
fun MarkdownLine.isActive(selection: Selection?) = selection != null && start <= selection.max && end >= selection.min

/**
 * A stored range the live preview draws at zero width while its line is inactive. The displayed text always equals
 * the stored text (the keyboard reads it), so markers are shrunk, never removed. [leading] marks a heading's `#` run.
 */
data class HiddenRange(val start: Int, val end: Int, val leading: Boolean = false)

/** Characters of a bare URL shown after its scheme and `www.` before the ellipsis. */
const val URL_VISIBLE = 30

/**
 * What the preview hides on [line] while it is inactive: heading, inline, link and escape markers, fence text, and the
 * scheme and tail of long URLs. Task, quote, rule, bullet and number markers stay (the overlay paints over some).
 */
fun hiddenRanges(line: MarkdownLine, text: CharSequence): List<HiddenRange> {
    val out = ArrayList<HiddenRange>()
    when (line.kind) {
        is LineKind.Heading -> out += HiddenRange(line.markerStart, line.contentStart, leading = true)
        LineKind.FenceOpen, LineKind.FenceClose -> if (line.end > line.start) out += HiddenRange(line.start, line.end)
        else -> Unit
    }
    for (span in line.spans) {
        when (span.type) {
            InlineType.Url -> {
                val bare = span.start + urlPrefixLength(text, span.start)
                if (bare > span.start) out += HiddenRange(span.start, bare)
                ellipsisAt(span, text)?.let { if (it + 1 < span.end) out += HiddenRange(it + 1, span.end) }
            }
            InlineType.Email -> Unit
            InlineType.Escape -> out += HiddenRange(span.start, span.contentStart)
            else -> {
                out += HiddenRange(span.start, span.contentStart)
                out += HiddenRange(span.contentEnd, span.end)
            }
        }
    }
    return out
}

/** The character of a long bare URL drawn as "…" (transparent, the overlay paints the dots); null for short URLs. */
fun ellipsisAt(span: InlineSpan, text: CharSequence): Int? {
    if (span.type != InlineType.Url) return null
    val at = span.start + urlPrefixLength(text, span.start) + URL_VISIBLE
    return at.takeIf { it < span.end }
}

private fun urlPrefixLength(text: CharSequence, start: Int): Int {
    val scheme = when {
        text.startsWith("https://", start) -> 8
        text.startsWith("http://", start) -> 7
        else -> 0
    }
    return scheme + if (text.startsWith("www.", start + scheme)) 4 else 0
}

/**
 * Where a collapsed cursor placed at [offset] (by a tap or a vertical move) belongs when its line was drawn inactive
 * under [shown], the selection the preview was drawn for: out of a heading's hidden `#` run to the heading text, out
 * of any other hidden run to its nearer edge. Typed text then never lands inside markers the user could not see.
 */
fun snapOutOfHidden(lines: List<MarkdownLine>, text: CharSequence, offset: Int, shown: Selection?): Int {
    val line = lines[lines.lineIndexAt(offset)]
    if (line.isActive(shown)) return offset
    val range = hiddenRanges(line, text).firstOrNull {
        if (it.leading) offset >= it.start && offset < it.end else offset > it.start && offset < it.end
    } ?: return offset
    return if (range.leading || range.end - offset <= offset - range.start) range.end else range.start
}
