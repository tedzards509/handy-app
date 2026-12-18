package eu.edzards.handyapp.feature.notes.domain.markdown

/** Title and preview derived from a note body (or its first 600 characters). The title is blank for a blank note. */
data class NoteHeading(val title: String, val preview: String)

fun noteHeading(body: String, previewLength: Int = 200): NoteHeading {
    val texts = parseMarkdown(body).asSequence().map { plainText(body, it) }.filter { it.isNotBlank() }.iterator()
    val title = if (texts.hasNext()) texts.next() else ""
    val preview = StringBuilder()
    while (texts.hasNext() && preview.length < previewLength) {
        if (preview.isNotEmpty()) preview.append('\n')
        preview.append(texts.next())
    }
    return NoteHeading(title, preview.take(previewLength).toString())
}

/** The line's content without line or inline markers; links keep their text. */
private fun plainText(text: String, line: MarkdownLine): String {
    if (line.kind == LineKind.FenceOpen || line.kind == LineKind.FenceClose || line.kind == LineKind.Rule) return ""
    val removed = line.spans.filter { it.type != InlineType.Url && it.type != InlineType.Email }.flatMap {
        if (it.type == InlineType.Escape) listOf(TextEdit(it.start, it.contentStart, "")) else listOf(TextEdit(it.start, it.contentStart, ""), TextEdit(it.contentEnd, it.end, ""))
    }.sortedBy { it.start }.map { TextEdit(it.start - line.contentStart, it.end - line.contentStart, "") }
    return text.substring(line.contentStart, line.end).applyEdits(removed).trim()
}
