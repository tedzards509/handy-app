package eu.edzards.handyapp.feature.notes.domain.markdown

enum class Format { Heading, Task, Bullet, Numbered, Quote, Bold, Italic, Strike, Code }

enum class Inline(val marker: String, val type: InlineType, val format: Format) {
    Bold("**", InlineType.Bold, Format.Bold),
    Italic("*", InlineType.Italic, Format.Italic),
    Strike("~~", InlineType.Strike, Format.Strike),
    Code("`", InlineType.Code, Format.Code),
}

enum class LineFormat(val format: Format) { Task(Format.Task), Bullet(Format.Bullet), Numbered(Format.Numbered), Quote(Format.Quote) }

private fun LineKind.format(): Format? = when (this) {
    is LineKind.Heading -> Format.Heading
    is LineKind.Task -> Format.Task
    is LineKind.Bullet -> Format.Bullet
    is LineKind.Ordered -> Format.Numbered
    LineKind.Quote -> Format.Quote
    else -> null
}

/** Lines the toolbar acts on: the touched lines without blanks and code, or the cursor's line alone. */
private fun targetLines(lines: List<MarkdownLine>, selection: Selection): List<MarkdownLine> {
    val touched = lines.linesIn(selection).map { lines[it] }.filter { !it.kind.isCode && it.kind != LineKind.Rule }
    return touched.filter { it.kind != LineKind.Blank }.ifEmpty { touched }
}

/** Formats highlighted in the toolbar: line kinds shared by all target lines, inline spans around the cursor. */
fun activeFormats(lines: List<MarkdownLine>, selection: Selection): Set<Format> {
    val targets = targetLines(lines, selection)
    val out = HashSet<Format>()
    targets.map { it.kind.format() }.distinct().singleOrNull()?.let { out += it }
    val line = lines[lines.lineIndexAt(selection.min)]
    Inline.entries.forEach { inline ->
        if (line.spans.any { it.type == inline.type && selection.min >= it.contentStart && selection.max <= it.contentEnd }) out += inline.format
    }
    return out
}

/** Toggles a list or quote marker on the target lines, replacing other line markers and keeping the indent. */
fun toggleLine(lines: List<MarkdownLine>, selection: Selection, format: LineFormat): EditResult {
    val targets = targetLines(lines, selection)
    val off = targets.all { it.kind.format() == format.format }
    var number = 0
    return setMarkers(targets, selection) {
        if (off) {
            ""
        } else {
            when (format) {
                LineFormat.Task -> "- [ ] "
                LineFormat.Bullet -> "- "
                LineFormat.Numbered -> "${++number}. "
                LineFormat.Quote -> "> "
            }
        }
    }
}

/** Aa: body → H1 → H2 → H3 → body, decided by the first target line. */
fun cycleHeading(lines: List<MarkdownLine>, selection: Selection): EditResult {
    val targets = targetLines(lines, selection)
    val level = ((targets.firstOrNull()?.kind as? LineKind.Heading)?.level ?: 0) + 1
    return setMarkers(targets, selection) { if (level > 3) "" else "#".repeat(level) + " " }
}

private fun setMarkers(targets: List<MarkdownLine>, selection: Selection, marker: (MarkdownLine) -> String): EditResult {
    val edits = targets.map { TextEdit(it.markerStart, it.contentStart, marker(it)) }
    return EditResult(edits, selection.mappedThrough(edits))
}

fun indent(lines: List<MarkdownLine>, selection: Selection): EditResult {
    val edits = lines.linesIn(selection).map { TextEdit(lines[it].start, lines[it].start, "    ") }
    return EditResult(edits, selection.mappedThrough(edits))
}

fun outdent(lines: List<MarkdownLine>, text: CharSequence, selection: Selection): EditResult {
    val edits = lines.linesIn(selection).map { lines[it] }.filter { it.markerStart > it.start }.map {
        TextEdit(it.start, it.markerStart, outdented(text.substring(it.start, it.markerStart)))
    }
    return EditResult(edits, selection.mappedThrough(edits))
}

/**
 * Without a selection: inserts the marker pair around the cursor, or jumps past the span the cursor is in. With one:
 * wraps it, or unwraps it when it is exactly such a span (with or without its markers).
 */
fun toggleInline(lines: List<MarkdownLine>, selection: Selection, inline: Inline): EditResult {
    val m = inline.marker
    val spans = lines[lines.lineIndexAt(selection.min)].spans.filter { it.type == inline.type }
    if (selection.collapsed) {
        val p = selection.start
        spans.firstOrNull { p >= it.contentStart && p <= it.contentEnd }?.let { return EditResult(emptyList(), Selection(it.end)) }
        return EditResult(listOf(TextEdit(p, p, m + m)), Selection(p + m.length))
    }
    val exact = spans.firstOrNull {
        (it.start == selection.min && it.end == selection.max) || (it.contentStart == selection.min && it.contentEnd == selection.max)
    }
    if (exact != null) {
        val edits = listOf(TextEdit(exact.start, exact.contentStart, ""), TextEdit(exact.contentEnd, exact.end, ""))
        return EditResult(edits, Selection(exact.start, exact.contentEnd - (exact.contentStart - exact.start)))
    }
    val edits = listOf(TextEdit(selection.min, selection.min, m), TextEdit(selection.max, selection.max, m))
    return EditResult(edits, Selection(selection.min + m.length, selection.max + m.length))
}

/** Wraps the selection as link text, or inserts `[text](url)` at the cursor. */
fun insertLink(text: CharSequence, selection: Selection, label: String, url: String): EditResult {
    val shown = if (selection.collapsed) label.ifBlank { url } else text.substring(selection.min, selection.max)
    val link = "[$shown]($url)"
    return EditResult(listOf(TextEdit(selection.min, selection.max, link)), Selection(selection.min + link.length))
}

/** Rewrites a link: a bare URL whose text now differs becomes `[text](url)`. */
fun editLink(span: InlineSpan, label: String, url: String): TextEdit {
    val replacement = if (label.isBlank() || (span.type != InlineType.Link && label == url)) url else "[$label]($url)"
    return TextEdit(span.start, span.end, replacement)
}

/** Keeps the text of a `[text](url)` link. */
fun removeLink(text: CharSequence, span: InlineSpan) = TextEdit(span.start, span.end, text.substring(span.contentStart, span.contentEnd))

/** Wraps the selected lines in fences, or inserts an empty fenced block on or after the cursor's line. */
fun codeBlock(lines: List<MarkdownLine>, selection: Selection): EditResult {
    val range = lines.linesIn(selection)
    val first = lines[range.first]
    val last = lines[range.last]
    if (!selection.collapsed) {
        val edits = listOf(TextEdit(first.start, first.start, "```\n"), TextEdit(last.end, last.end, "\n```"))
        return EditResult(edits, Selection(selection.start + 4, selection.end + 4))
    }
    return if (first.kind == LineKind.Blank) {
        EditResult(listOf(TextEdit(first.start, first.end, "```\n\n```")), Selection(first.start + 4))
    } else {
        EditResult(listOf(TextEdit(first.end, first.end, "\n```\n\n```")), Selection(first.end + 5))
    }
}
