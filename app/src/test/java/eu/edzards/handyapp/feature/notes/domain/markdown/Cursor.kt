package eu.edzards.handyapp.feature.notes.domain.markdown

/** Test notation: one `|` marks the cursor, two mark a selection. */
fun parseCursor(marked: String): Pair<String, Selection> {
    val first = marked.indexOf('|')
    val second = marked.indexOf('|', first + 1)
    val text = marked.replace("|", "")
    return text to if (first < 0) Selection(0) else if (second < 0) Selection(first) else Selection(first, second - 1)
}

fun withCursor(text: String, selection: Selection): String =
    if (selection.collapsed) {
        StringBuilder(text).insert(selection.start, '|').toString()
    } else {
        StringBuilder(text).insert(selection.max, '|').insert(selection.min, '|').toString()
    }

fun EditResult.applyTo(text: String) = withCursor(text.applyEdits(edits), selection)
