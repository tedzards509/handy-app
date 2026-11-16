package eu.edzards.handyapp.feature.notes.domain

fun <T> List<T>.moved(index: Int, delta: Int): List<T> {
    val target = index + delta
    if (index !in indices || target !in indices) return this
    return toMutableList().apply { add(target, removeAt(index)) }
}

/** A note never has zero widgets: an empty text widget is the default. */
fun List<NoteWidget>.withDefault(noteId: String): List<NoteWidget> =
    ifEmpty { listOf(NoteWidget(noteId = noteId, position = 0, content = WidgetContent.Text())) }

/** Short card preview: the first non-empty text, or the unchecked checklist items. */
fun List<NoteWidget>.preview(maxLines: Int = 6): String =
    asSequence().flatMap { widget ->
        when (val content = widget.content) {
            is WidgetContent.Text -> content.text.lineSequence()
            is WidgetContent.Checklist -> content.items.asSequence().filter { !it.checked }.map { it.text }
            is WidgetContent.Unknown -> emptySequence()
        }
    }.filter { it.isNotBlank() }.take(maxLines).joinToString("\n")
