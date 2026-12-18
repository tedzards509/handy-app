package eu.edzards.handyapp.feature.notes.domain.markdown

sealed interface LineKind {
    data object Paragraph : LineKind
    data object Blank : LineKind
    data class Heading(val level: Int) : LineKind
    data class Bullet(val char: Char) : LineKind
    data class Ordered(val number: Int, val delimiter: Char) : LineKind
    data class Task(val checked: Boolean) : LineKind
    data object Quote : LineKind
    data object FenceOpen : LineKind
    data object FenceClose : LineKind
    data object CodeLine : LineKind
    data object Rule : LineKind
}

val LineKind.isList get() = this is LineKind.Bullet || this is LineKind.Ordered || this is LineKind.Task

val LineKind.isCode get() = this == LineKind.FenceOpen || this == LineKind.FenceClose || this == LineKind.CodeLine

/**
 * One line of a note, all offsets absolute in the note text. [end] excludes the newline. The marker is
 * [markerStart] until [contentStart]; leading whitespace before it sets [indent] (4 columns per level, tab = 4).
 */
data class MarkdownLine(
    val start: Int,
    val end: Int,
    val kind: LineKind,
    val indent: Int,
    val markerStart: Int,
    val contentStart: Int,
    val spans: List<InlineSpan>,
)

enum class InlineType { Bold, Italic, Strike, Code, Link, Url, Email, Escape }

/**
 * Markers are [start] until [contentStart] and [contentEnd] until [end]. [url] is the target to open for links,
 * bare URLs (`www.` gets `https://`) and emails (`mailto:`).
 */
data class InlineSpan(
    val type: InlineType,
    val start: Int,
    val end: Int,
    val contentStart: Int,
    val contentEnd: Int,
    val url: String? = null,
)

val InlineType.isLink get() = this == InlineType.Link || this == InlineType.Url || this == InlineType.Email

/** A replacement of [start] until [end] in the text it was computed for. */
data class TextEdit(val start: Int, val end: Int, val text: String)

data class Selection(val start: Int, val end: Int = start) {
    val min get() = minOf(start, end)
    val max get() = maxOf(start, end)
    val collapsed get() = start == end
}

/** [edits] are ascending and non-overlapping; [selection] is in the edited text. */
data class EditResult(val edits: List<TextEdit>, val selection: Selection)

fun CharSequence.applyEdits(edits: List<TextEdit>): String {
    val out = StringBuilder(this)
    edits.asReversed().forEach { out.replace(it.start, it.end, it.text) }
    return out.toString()
}

/** Maps an offset through [edits]; an offset inside a replaced range lands after its new text. */
fun mapOffset(offset: Int, edits: List<TextEdit>): Int {
    var delta = 0
    for (edit in edits) {
        when {
            offset >= edit.end -> delta += edit.text.length - (edit.end - edit.start)
            offset > edit.start -> return edit.start + delta + edit.text.length
            else -> break
        }
    }
    return offset + delta
}

fun Selection.mappedThrough(edits: List<TextEdit>) = Selection(mapOffset(start, edits), mapOffset(end, edits))

/** Index of the line containing [offset] (a newline belongs to the line before it). */
fun List<MarkdownLine>.lineIndexAt(offset: Int): Int {
    var low = 0
    var high = lastIndex
    while (low < high) {
        val mid = (low + high + 1) / 2
        if (this[mid].start <= offset) low = mid else high = mid - 1
    }
    return low
}

/** Indices of the lines touched by [selection]. */
fun List<MarkdownLine>.linesIn(selection: Selection): IntRange = lineIndexAt(selection.min)..lineIndexAt(selection.max)
