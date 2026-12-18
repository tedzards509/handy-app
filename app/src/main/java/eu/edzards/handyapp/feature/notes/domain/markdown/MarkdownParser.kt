package eu.edzards.handyapp.feature.notes.domain.markdown

/** Splits [text] into classified lines in one forward pass; the only state crossing lines is "inside a fence". */
fun parseMarkdown(text: CharSequence): List<MarkdownLine> {
    val lines = ArrayList<MarkdownLine>()
    var inFence = false
    var start = 0
    while (true) {
        var end = start
        while (end < text.length && text[end] != '\n') end++
        val line = parseLine(text, start, end, inFence)
        when (line.kind) {
            LineKind.FenceOpen -> inFence = true
            LineKind.FenceClose -> inFence = false
            else -> Unit
        }
        lines += line
        if (end >= text.length) return lines
        start = end + 1
    }
}

/** Remembers the last parse, so all readers of one text version share it. */
class MarkdownCache {
    private var text: String? = null
    private var lines: List<MarkdownLine> = emptyList()

    fun parse(text: CharSequence): List<MarkdownLine> {
        if (this.text?.contentEquals(text) != true) {
            val string = text.toString()
            lines = parseMarkdown(string)
            this.text = string
        }
        return lines
    }
}

private fun parseLine(text: CharSequence, start: Int, end: Int, inFence: Boolean): MarkdownLine {
    var columns = 0
    var i = start
    while (i < end && (text[i] == ' ' || text[i] == '\t')) {
        columns += if (text[i] == '\t') 4 else 1
        i++
    }
    val indent = columns / 4
    fun line(kind: LineKind, contentStart: Int = i, spans: Boolean = false) = MarkdownLine(
        start, end, kind, indent, i, contentStart,
        if (spans) parseInline(text, contentStart, end) else emptyList(),
    )

    if (text.startsWith("```", i)) {
        return if (!inFence) line(LineKind.FenceOpen, end) else if (isBlank(text, i + 3, end)) line(LineKind.FenceClose, end) else line(LineKind.CodeLine)
    }
    if (inFence) return line(LineKind.CodeLine)
    if (i == end) return line(LineKind.Blank)
    val c = text[i]
    if (c == '#') {
        var level = 0
        while (i + level < end && text[i + level] == '#') level++
        if (level <= 3 && markerEnds(text, i + level, end)) return line(LineKind.Heading(level), i + level + 1, true)
    }
    if (c == '-' && end - i >= 3 && (i until end).all { text[it] == '-' || text[it] == ' ' } && (i until end).count { text[it] == '-' } >= 3) {
        return line(LineKind.Rule, end)
    }
    if ((c == '-' || c == '*' || c == '+') && markerEnds(text, i + 1, end)) {
        if (i + 4 < end && text[i + 2] == '[' && text[i + 4] == ']' && text[i + 3] in " xX" && markerEnds(text, i + 5, end)) {
            return line(LineKind.Task(text[i + 3] != ' '), i + 6, true)
        }
        return line(LineKind.Bullet(c), i + 2, true)
    }
    if (c.isDigit()) {
        var d = i
        while (d < end && text[d].isDigit() && d - i < 9) d++
        if (d < end && (text[d] == '.' || text[d] == ')') && markerEnds(text, d + 1, end)) {
            return line(LineKind.Ordered(text.substring(i, d).toInt(), text[d]), d + 2, true)
        }
    }
    if (c == '>' && markerEnds(text, i + 1, end)) return line(LineKind.Quote, i + 2, true)
    return line(LineKind.Paragraph, spans = true)
}

private fun markerEnds(text: CharSequence, at: Int, end: Int) = at < end && text[at] == ' '

private fun isBlank(text: CharSequence, from: Int, to: Int) = (from until to).all { text[it].isWhitespace() }

private const val ESCAPABLE = "\\`*_{}[]()#+-.!~>|"
private val EMAIL = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}")

fun parseInline(text: CharSequence, from: Int, to: Int): List<InlineSpan> {
    val out = ArrayList<InlineSpan>(0)
    parseInline(text, from, to, out)
    return out
}

private fun parseInline(text: CharSequence, from: Int, to: Int, out: MutableList<InlineSpan>) {
    var i = from
    while (i < to) {
        val c = text[i]
        val wordStart = i == from || !text[i - 1].isLetterOrDigit()
        val next = when {
            c == '\\' && i + 1 < to && text[i + 1] in ESCAPABLE -> {
                out += InlineSpan(InlineType.Escape, i, i + 2, i + 1, i + 2)
                i + 2
            }
            c == '`' -> {
                val close = indexOf(text, '`', i + 1, to)
                if (close > i + 1) {
                    out += InlineSpan(InlineType.Code, i, close + 1, i + 1, close)
                    close + 1
                } else {
                    i + 1
                }
            }
            c == '[' -> link(text, i, to)?.also { out += it }?.end ?: (i + 1)
            wordStart && (text.startsWith("https://", i) || text.startsWith("http://", i) || text.startsWith("www.", i)) -> {
                val end = urlEnd(text, i, to)
                val url = text.substring(i, end)
                if (end > i + 4) out += InlineSpan(InlineType.Url, i, end, i, end, if (url.startsWith("www.")) "https://$url" else url)
                maxOf(end, i + 1)
            }
            wordStart && c.isLetterOrDigit() -> email(text, i, to)?.also { out += it }?.end ?: (i + 1)
            c == '*' || c == '_' || c == '~' -> delimited(text, i, from, to, out)
            else -> i + 1
        }
        i = next
    }
}

private fun indexOf(text: CharSequence, c: Char, from: Int, to: Int): Int {
    for (i in from until to) if (text[i] == c) return i
    return -1
}

private fun link(text: CharSequence, i: Int, to: Int): InlineSpan? {
    val close = indexOf(text, ']', i + 1, to)
    if (close < 0 || close + 1 >= to || text[close + 1] != '(') return null
    var paren = close + 2
    var depth = 0
    while (paren < to && (text[paren] != ')' || depth > 0)) {
        if (text[paren] == '(') depth++ else if (text[paren] == ')') depth--
        paren++
    }
    if (paren >= to || paren == close + 2) return null
    val url = text.substring(close + 2, paren)
    if (url.any { it.isWhitespace() }) return null
    return InlineSpan(InlineType.Link, i, paren + 1, i + 1, close, url)
}

private fun urlEnd(text: CharSequence, start: Int, to: Int): Int {
    var end = start
    while (end < to && !text[end].isWhitespace() && text[end] != '<' && text[end] != '>') end++
    while (end > start) {
        val last = text[end - 1]
        val unbalanced = last == ')' && (start until end).count { text[it] == '(' } < (start until end).count { text[it] == ')' }
        if (last in ".,;:!?" || unbalanced) end-- else break
    }
    return end
}

private fun email(text: CharSequence, i: Int, to: Int): InlineSpan? {
    var end = i
    while (end < to && !text[end].isWhitespace()) end++
    if (indexOf(text, '@', i, end) < 0) return null
    val match = EMAIL.matchAt(text, i) ?: return null
    val last = match.range.last + 1
    return InlineSpan(InlineType.Email, i, last, i, last, "mailto:${match.value}")
}

/** Bold (`**`, `__`), strikethrough (`~~`) or italic (`*`, `_`); `_` inside a word is literal. */
private fun delimited(text: CharSequence, i: Int, from: Int, to: Int, out: MutableList<InlineSpan>): Int {
    val c = text[i]
    val double = i + 1 < to && text[i + 1] == c
    if (c == '~' && !double) return i + 1
    val width = if (double) 2 else 1
    val open = i + width
    if (open >= to || text[open].isWhitespace() || (!double && text[open] == c)) return open
    if (c == '_' && i > from && text[i - 1].isLetterOrDigit()) return open
    var j = open + 1
    while (j + width <= to) {
        if (text[j] == '\\') {
            j += 2
        } else if (text[j] == '`') {
            val close = indexOf(text, '`', j + 1, to)
            j = if (close > j + 1) close + 1 else j + 1
        } else if (text[j] == c) {
            val run = run(text, j, to, c)
            val fits = if (double) run >= 2 else run == 1
            val valid = fits && !text[j - 1].isWhitespace() && !(c == '_' && j + width < to && text[j + width].isLetterOrDigit())
            if (valid) {
                val type = when {
                    c == '~' -> InlineType.Strike
                    double -> InlineType.Bold
                    else -> InlineType.Italic
                }
                val close = j + run - width
                out += InlineSpan(type, i, close + width, open, close)
                parseInline(text, open, close, out)
                return close + width
            }
            j += run
        } else {
            j++
        }
    }
    return open
}

private fun run(text: CharSequence, at: Int, to: Int, c: Char): Int {
    var n = 0
    while (at + n < to && text[at + n] == c) n++
    return n
}
