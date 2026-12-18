package eu.edzards.handyapp.feature.notes.domain.markdown

/**
 * Stored text ranges replaced in the displayed text, ascending. Converts offsets both ways: a displayed offset next to
 * removed markers maps to the stored offset after them; one inside a replacement (shortened URL) maps into its range.
 */
class DisplayMap(val replacements: List<TextEdit>) {
    private val displayedStarts = IntArray(replacements.size)

    init {
        var delta = 0
        replacements.forEachIndexed { index, edit ->
            displayedStarts[index] = edit.start + delta
            delta += edit.text.length - (edit.end - edit.start)
        }
    }

    fun toDisplayed(stored: Int): Int = mapOffset(stored, replacements)

    fun toStored(displayed: Int): Int {
        var delta = 0
        for (index in replacements.indices) {
            val edit = replacements[index]
            val start = displayedStarts[index]
            if (displayed < start) break
            if (displayed < start + edit.text.length) return minOf(edit.start + (displayed - start), edit.end)
            delta += edit.text.length - (edit.end - edit.start)
        }
        return displayed - delta
    }
}

/** True for every line touched by [selection]; null means the reading state, where no line is active. */
fun MarkdownLine.isActive(selection: Selection?) = selection != null && start <= selection.max && end >= selection.min

/**
 * The replacements that turn stored text into the live preview: inactive lines lose heading, inline, link and escape
 * markers and fence text; long URLs are shortened. Task, quote, rule, bullet and number markers stay.
 */
fun livePreview(lines: List<MarkdownLine>, text: CharSequence, selection: Selection?): DisplayMap {
    val out = ArrayList<TextEdit>()
    for (line in lines) {
        if (line.isActive(selection)) continue
        when (line.kind) {
            is LineKind.Heading -> out += TextEdit(line.markerStart, line.contentStart, "")
            LineKind.FenceOpen, LineKind.FenceClose -> if (line.end > line.start) out += TextEdit(line.start, line.end, "")
            else -> Unit
        }
        val first = out.size
        for (span in line.spans) {
            when (span.type) {
                InlineType.Url -> {
                    val short = shortenUrl(text.substring(span.start, span.end))
                    if (short.length != span.end - span.start) out += TextEdit(span.start, span.end, short)
                }
                InlineType.Email -> Unit
                InlineType.Escape -> out += TextEdit(span.start, span.contentStart, "")
                else -> {
                    out += TextEdit(span.start, span.contentStart, "")
                    out += TextEdit(span.contentEnd, span.end, "")
                }
            }
        }
        if (out.size - first > 1) out.subList(first, out.size).sortBy { it.start }
    }
    return DisplayMap(out)
}

/** Drops the scheme and `www.`, keeps 30 characters and appends an ellipsis. */
fun shortenUrl(url: String): String {
    val bare = url.removePrefix("https://").removePrefix("http://").removePrefix("www.")
    return if (bare.length > 30) bare.take(30) + "…" else bare
}
