package eu.edzards.handyapp.feature.notes.domain.markdown

/**
 * Applies the smart-editing rules to a single user [change] of [text] (offsets in [text], [selection] before it).
 * Returns edits on top of the changed text, which keep the user's own change in place, and the final selection; null
 * when no rule applies. Only a pure "\n" or " " insertion or a one-character backspace triggers a rule, so typing
 * through a keyboard's composition is never touched.
 */
fun smartEdit(
    text: CharSequence,
    selection: Selection,
    change: TextEdit,
    lines: List<MarkdownLine> = parseMarkdown(text),
): EditResult? {
    val p = change.start
    val line = lines[lines.lineIndexAt(p)]
    return when {
        change.text == "\n" && change.end == p -> enter(text, line, lines, p)
        change.text.isEmpty() && change.end == p + 1 && selection.collapsed && selection.start == p + 1 -> backspace(text, line, p)
        change.text == " " && change.end == p -> space(text, line, p)
        else -> null
    }
}

/** Enter at [p]: the changed text has the user's '\n' at [p], so everything after it sits one further. */
private fun enter(text: CharSequence, line: MarkdownLine, lines: List<MarkdownLine>, p: Int): EditResult? {
    val leading = text.substring(line.start, line.markerStart)
    val kind = line.kind
    val next = p + 1
    return when {
        kind == LineKind.CodeLine -> insert(next, leading)
        kind == LineKind.FenceOpen && p == line.end && lines.none { it.start > line.start && it.kind == LineKind.FenceClose } ->
            EditResult(listOf(TextEdit(next, next, "\n```")), Selection(next))
        !kind.isList && kind != LineKind.Quote -> null
        p < line.contentStart -> {
            val item = leading + nextMarker(text, line, same = true) + "\n"
            EditResult(listOf(TextEdit(line.start, next, item + text.substring(line.start, p))), Selection(p + item.length))
        }
        text.substring(line.contentStart, line.end).isBlank() ->
            if (line.indent > 0) {
                val outdented = outdented(leading)
                val edits = listOf(TextEdit(line.start, line.markerStart, outdented), TextEdit(p, next, ""))
                EditResult(edits, Selection(p - leading.length + outdented.length))
            } else {
                EditResult(listOf(TextEdit(line.start, line.end + 1, "")), Selection(line.start))
            }
        else -> {
            var spaces = 0
            while (p + spaces < line.end && text[p + spaces] == ' ') spaces++
            val marker = leading + nextMarker(text, line, same = false)
            EditResult(listOf(TextEdit(next, next + spaces, marker)), Selection(next + marker.length))
        }
    }
}

private fun insert(p: Int, inserted: String) = EditResult(listOf(TextEdit(p, p, inserted)), Selection(p + inserted.length))

private fun nextMarker(text: CharSequence, line: MarkdownLine, same: Boolean): String = when (val kind = line.kind) {
    is LineKind.Ordered -> "${if (same) kind.number else kind.number + 1}${kind.delimiter} "
    is LineKind.Task -> "${text[line.markerStart]} [ ] "
    else -> text.substring(line.markerStart, line.contentStart)
}

/** Backspace deleted the character at [p]; the cursor was at [p] + 1. */
private fun backspace(text: CharSequence, line: MarkdownLine, p: Int): EditResult? {
    val kind = line.kind
    return when {
        (kind.isList || kind == LineKind.Quote) && p + 1 == line.contentStart ->
            EditResult(listOf(TextEdit(line.markerStart, p, "")), Selection(line.markerStart))
        kind == LineKind.Paragraph && p + 1 == line.markerStart && line.indent > 0 -> {
            val outdented = outdented(text.substring(line.start, line.markerStart))
            EditResult(listOf(TextEdit(line.start, p, outdented)), Selection(line.start + outdented.length))
        }
        else -> null
    }
}

/** A space typed at [p] after `[]` or `[ ]` at the start of a paragraph makes it a task. */
private fun space(text: CharSequence, line: MarkdownLine, p: Int): EditResult? {
    if (line.kind != LineKind.Paragraph) return null
    val typed = text.substring(line.markerStart, p)
    if (typed != "[]" && typed != "[ ]") return null
    return EditResult(listOf(TextEdit(line.markerStart, p + 1, "- [ ] ")), Selection(line.markerStart + 6))
}

/** Leading whitespace with one indent level (4 columns, a tab counts as 4) removed from its start. */
fun outdented(leading: String): String {
    var columns = 0
    var i = 0
    while (i < leading.length && columns < 4) {
        columns += if (leading[i] == '\t') 4 else 1
        i++
    }
    return leading.substring(i)
}

/**
 * Renumbers the numbered lists around [from]..[to] (offsets in the text [lines] were parsed from): the first item
 * keeps its number, each next item at the same indent is previous + 1. Only changed numbers are rewritten.
 */
fun renumber(lines: List<MarkdownLine>, text: CharSequence, from: Int, to: Int): List<TextEdit> {
    val first = (lines.lineIndexAt(from) - 1).coerceAtLeast(0)
    val last = (lines.lineIndexAt(to) + 1).coerceAtMost(lines.lastIndex)
    val edits = sortedMapOf<Int, TextEdit>()
    val done = HashSet<Int>()
    for (index in first..last) {
        if (lines[index].kind !is LineKind.Ordered) continue
        val start = listStart(lines, index)
        if (done.add(start)) renumberFrom(lines, text, start, edits)
    }
    return edits.values.toList()
}

private fun listStart(lines: List<MarkdownLine>, index: Int): Int {
    val indent = lines[index].indent
    var start = index
    var i = index - 1
    while (i >= 0) {
        val line = lines[i]
        when {
            line.kind == LineKind.Blank -> break
            line.indent > indent -> Unit
            line.indent == indent && line.kind is LineKind.Ordered -> start = i
            else -> break
        }
        i--
    }
    return start
}

private fun renumberFrom(lines: List<MarkdownLine>, text: CharSequence, start: Int, edits: MutableMap<Int, TextEdit>) {
    val indent = lines[start].indent
    var expected = (lines[start].kind as LineKind.Ordered).number
    for (i in start until lines.size) {
        val line = lines[i]
        val kind = line.kind
        when {
            kind == LineKind.Blank -> return
            line.indent > indent -> continue
            line.indent == indent && kind is LineKind.Ordered -> {
                if (kind.number != expected) {
                    val digitsEnd = text.indexOf(kind.delimiter, line.markerStart)
                    edits[line.markerStart] = TextEdit(line.markerStart, digitsEnd, expected.toString())
                }
                expected++
            }
            else -> return
        }
    }
}
