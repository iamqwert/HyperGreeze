package io.github.iamqwert.hypergreeze

/**
 * One displayable line of a release-notes section. The update dialog's
 * renderer turns these into styled text; keeping the shape here lets the pure
 * parsing be pinned by JVM tests without Compose.
 */
sealed interface ReleaseNoteLine {
    /** A `####` group heading. */
    data class Section(val text: String) : ReleaseNoteLine

    /** A `-` bullet (inline `**bold**` / backticks still present). */
    data class Bullet(val text: String) : ReleaseNoteLine

    /** A paragraph or `>` note. */
    data class Paragraph(val text: String) : ReleaseNoteLine
}

/**
 * Pure parsing of GitHub release notes for the in-app update dialog.
 *
 * Both update paths land in one Markdown-like shape: the API response's `body`
 * is Markdown already, and the Atom fallback's XML-escaped HTML `<content>` is
 * converted to the same headings/bullets. The dialog then only needs one
 * lightweight renderer, and none of this adds a Markdown dependency.
 */
object ReleaseNotes {

    private val LANGUAGE_HEADING = Regex("^###\\s+(简体中文|English)\\s*$")
    private val HR_LINE = Regex("^[-*_]{3,}$")

    /**
     * Selects the section matching the UI language. Notes without language
     * headings (older single-language releases) are returned unchanged; if the
     * requested heading is missing, the first available section is used rather
     * than showing an empty dialog.
     */
    @JvmStatic
    fun forLanguage(notes: String, chinese: Boolean): String {
        val trimmed = notes.trim()
        if (trimmed.isEmpty()) return ""
        val lines = trimmed.lines()
        val headings = lines.mapIndexedNotNull { index, raw ->
            val match = LANGUAGE_HEADING.matchEntire(raw.trim())
            if (match != null) index to match.groupValues[1] else null
        }
        if (headings.isEmpty()) return trimmed
        val wanted = if (chinese) "简体中文" else "English"
        val start = headings.firstOrNull { it.second == wanted }?.first
            ?: headings.first().first
        val end = headings.firstOrNull { it.first > start }?.first ?: lines.size
        return lines.subList(start + 1, end).joinToString("\n").trim()
    }

    /** Splits a selected section into headings, bullets and paragraphs. */
    @JvmStatic
    fun parseLines(section: String): List<ReleaseNoteLine> {
        if (section.isBlank()) return emptyList()
        val out = ArrayList<ReleaseNoteLine>()
        for (raw in section.lines()) {
            val line = raw.trim()
            if (line.isEmpty() || HR_LINE.matches(line)) continue
            when {
                line.startsWith("#### ") ->
                    out.add(ReleaseNoteLine.Section(line.removePrefix("#### ").trim()))

                line.startsWith("### ") || line.startsWith("## ") ||
                    line.startsWith("# ") -> Unit

                line.startsWith("- ") || line.startsWith("* ") ->
                    out.add(ReleaseNoteLine.Bullet(line.substring(2).trim()))

                line.startsWith(">") ->
                    out.add(ReleaseNoteLine.Paragraph(line.removePrefix(">").trim()))

                else -> out.add(ReleaseNoteLine.Paragraph(line))
            }
        }
        return out
    }

    /**
     * Converts the Atom entry's XML-escaped HTML body into the same lightweight
     * Markdown the API `body` uses: `###`/`####` headings, `-` bullets and
     * `**bold**`. Everything else is decoded to text; tags that have no display
     * equivalent are dropped rather than shown raw.
     */
    @JvmStatic
    fun fromAtomHtml(encodedHtml: String): String {
        if (encodedHtml.isEmpty()) return ""
        // First pass: XML entities exposed by the feed (the feed stores HTML
        // as escaped text).
        var text = decodeEntities(encodedHtml)
        text = Regex("(?i)<h([1-6])[^>]*>").replace(text) { match ->
            "\n" + "#".repeat(match.groupValues[1].toInt()) + " "
        }
        text = Regex("(?i)</h[1-6]>").replace(text, "\n")
        text = Regex("(?i)<li[^>]*>").replace(text, "\n- ")
        text = Regex("(?i)</li>").replace(text, "\n")
        text = Regex("(?i)<(?:br|hr)\\s*/?>").replace(text, "\n")
        text = Regex("(?i)</p>").replace(text, "\n")
        text = Regex("(?i)<(?:strong|b)[^>]*>").replace(text, "**")
        text = Regex("(?i)</(?:strong|b)>").replace(text, "**")
        text = Regex("(?i)</?code[^>]*>").replace(text, "")
        text = Regex("(?i)<[^>]+>").replace(text, "")
        // Second pass: HTML entities inside the now-plain text.
        text = decodeEntities(text)

        val out = ArrayList<String>()
        for (raw in text.lines()) {
            val line = raw.trim()
            if (line.isEmpty()) {
                if (out.isNotEmpty() && out.last().isNotEmpty()) out.add("")
            } else {
                out.add(line)
            }
        }
        while (out.isNotEmpty() && out.last().isEmpty()) {
            out.removeAt(out.lastIndex)
        }
        return out.joinToString("\n")
    }

    private fun decodeEntities(input: String): String {
        if (input.indexOf('&') < 0) return input
        val out = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (ch != '&') {
                out.append(ch)
                i++
                continue
            }
            val semi = input.indexOf(';', i + 1)
            if (semi > i && semi - i <= 12) {
                val body = input.substring(i + 1, semi)
                val decoded = when {
                    body.equals("amp", ignoreCase = true) -> "&"
                    body.equals("lt", ignoreCase = true) -> "<"
                    body.equals("gt", ignoreCase = true) -> ">"
                    body.equals("quot", ignoreCase = true) -> "\""
                    body.equals("apos", ignoreCase = true) -> "'"
                    body.equals("nbsp", ignoreCase = true) -> " "
                    body.startsWith("#x", ignoreCase = true) ->
                        decodeCodePoint(body.substring(2), 16)

                    body.startsWith("#") -> decodeCodePoint(body.substring(1), 10)
                    else -> null
                }
                if (decoded != null) {
                    out.append(decoded)
                    i = semi + 1
                    continue
                }
            }
            out.append(ch)
            i++
        }
        return out.toString()
    }

    private fun decodeCodePoint(text: String, radix: Int): String? {
        val cp = text.toIntOrNull(radix) ?: return null
        if (!Character.isValidCodePoint(cp)) return null
        return String(Character.toChars(cp))
    }
}
