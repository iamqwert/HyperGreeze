package io.github.iamqwert.hypergreeze

/** One displayable release-note line. */
sealed interface ReleaseNoteLine {
    data class Section(val text: String) : ReleaseNoteLine
    data class Bullet(val text: String) : ReleaseNoteLine
    data class Paragraph(val text: String) : ReleaseNoteLine
}

/** Parses GitHub release notes (API Markdown or Atom HTML) for the update dialog. */
object ReleaseNotes {

    private val LANGUAGE_HEADING = Regex("^###\\s+(简体中文|English)\\s*$")
    private val HR_LINE = Regex("^[-*_]{3,}$")

    /** Picks the section matching the UI language; falls back to the whole text. */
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

                line.startsWith("#") -> Unit

                line.startsWith("- ") || line.startsWith("* ") ->
                    out.add(ReleaseNoteLine.Bullet(line.substring(2).trim()))

                line.startsWith(">") ->
                    out.add(ReleaseNoteLine.Paragraph(line.removePrefix(">").trim()))

                else -> out.add(ReleaseNoteLine.Paragraph(line))
            }
        }
        return out
    }

    /** Converts the Atom entry's XML-escaped HTML body to the API's Markdown shape. */
    @JvmStatic
    fun fromAtomHtml(encodedHtml: String): String {
        if (encodedHtml.isEmpty()) return ""
        // XML-escaped HTML first, then HTML entities in the resulting text.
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
