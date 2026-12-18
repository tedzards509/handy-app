package eu.edzards.handyapp.feature.notes.domain.markdown

/** A task line and the deeper-indented lines directly under it, as line indices [first]..[last]. */
data class ChecklistItem(val first: Int, val last: Int, val checked: Boolean)

/** The run of task lines at one indent around line [index], each owning its nested lines; null outside a checklist. */
fun checklistAt(lines: List<MarkdownLine>, index: Int): List<ChecklistItem>? {
    var top = index
    while (lines[top].kind !is LineKind.Task) {
        if (top == 0 || lines[top].kind == LineKind.Blank) return null
        top--
    }
    val indent = lines[top].indent
    if ((top + 1..index).any { lines[it].indent <= indent }) return null
    while (true) top = previousItem(lines, top) ?: break
    val items = ArrayList<ChecklistItem>()
    var i = top
    while (i < lines.size && lines[i].kind is LineKind.Task && lines[i].indent == indent) {
        var last = i
        while (last + 1 < lines.size && isChild(lines[last + 1], indent)) last++
        items += ChecklistItem(i, last, (lines[i].kind as LineKind.Task).checked)
        i = last + 1
    }
    return items
}

private fun previousItem(lines: List<MarkdownLine>, item: Int): Int? {
    val indent = lines[item].indent
    var j = item - 1
    while (j >= 0 && isChild(lines[j], indent)) j--
    return j.takeIf { it >= 0 && lines[it].kind is LineKind.Task && lines[it].indent == indent }
}

private fun isChild(line: MarkdownLine, indent: Int) = line.kind != LineKind.Blank && line.indent > indent

/** The first line of every checklist, for the ⋮ buttons. */
fun checklistStarts(lines: List<MarkdownLine>): List<Int> =
    lines.indices.filter { lines[it].kind is LineKind.Task && previousItem(lines, it) == null }

/** Flips the box of the task line [index]. */
fun toggleTask(lines: List<MarkdownLine>, index: Int): TextEdit {
    val line = lines[index]
    val checked = (line.kind as LineKind.Task).checked
    return TextEdit(line.markerStart + 3, line.markerStart + 4, if (checked) " " else "x")
}

/** Moves checked items below unchecked ones, both groups keeping their order; null when already sorted. */
fun sortChecklist(lines: List<MarkdownLine>, text: CharSequence, index: Int, selection: Selection): EditResult? {
    val items = checklistAt(lines, index) ?: return null
    val sorted = items.filter { !it.checked } + items.filter { it.checked }
    if (sorted == items) return null
    return rewrite(lines, text, items, sorted, selection)
}

fun uncheckAll(lines: List<MarkdownLine>, text: CharSequence, index: Int, selection: Selection): EditResult? {
    val items = checklistAt(lines, index) ?: return null
    val sorted = items.filter { !it.checked } + items.filter { it.checked }
    return rewrite(lines, text, items, sorted, selection) { item, block -> if (item.checked) uncheck(block) else block }
}

fun deleteChecked(lines: List<MarkdownLine>, text: CharSequence, index: Int, selection: Selection): EditResult? {
    val items = checklistAt(lines, index) ?: return null
    if (items.none { it.checked }) return null
    return rewrite(lines, text, items, items.filter { !it.checked }, selection)
}

fun deleteChecklist(lines: List<MarkdownLine>, text: CharSequence, index: Int, selection: Selection): EditResult? {
    val items = checklistAt(lines, index) ?: return null
    return rewrite(lines, text, items, emptyList(), selection)
}

private fun uncheck(block: String): String {
    val marker = block.indexOf('[')
    return block.substring(0, marker + 1) + " " + block.substring(marker + 2)
}

/** Replaces the checklist with [order] (blocks transformed by [transform]); the selection follows moved items. */
private fun rewrite(
    lines: List<MarkdownLine>,
    text: CharSequence,
    items: List<ChecklistItem>,
    order: List<ChecklistItem>,
    selection: Selection,
    transform: (ChecklistItem, String) -> String = { _, block -> block },
): EditResult {
    fun start(item: ChecklistItem) = lines[item.first].start
    fun end(item: ChecklistItem) = lines[item.last].end
    val rangeStart = start(items.first())
    val rangeEnd = end(items.last())
    val newStarts = HashMap<ChecklistItem, Int>()
    val out = StringBuilder()
    order.forEach { item ->
        if (out.isNotEmpty()) out.append('\n')
        newStarts[item] = rangeStart + out.length
        out.append(transform(item, text.substring(start(item), end(item))))
    }
    var editStart = rangeStart
    var editEnd = rangeEnd
    if (order.isEmpty()) {
        if (editEnd < text.length) editEnd++ else if (editStart > 0) editStart--
    }
    val edit = TextEdit(editStart, editEnd, out.toString())
    fun map(offset: Int): Int {
        if (offset < rangeStart || offset > rangeEnd) return mapOffset(offset, listOf(edit))
        val item = items.firstOrNull { offset >= start(it) && offset <= end(it) } ?: return rangeStart
        val newStart = newStarts[item] ?: return editStart
        return newStart + minOf(offset - start(item), out.length - (newStart - rangeStart))
    }
    return EditResult(listOf(edit), Selection(map(selection.start), map(selection.end)))
}
