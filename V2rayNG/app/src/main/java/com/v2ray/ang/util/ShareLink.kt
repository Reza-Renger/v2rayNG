package com.v2ray.ang.util

/**
 * Panels write links that are not valid URIs: raw JSON in "extra", brackets in a name, a lone
 * percent sign. java.net.URI refuses the whole link then, and the server silently disappears
 * from the subscription. Only the offending characters are escaped here.
 */
object ShareLink {
    private const val ILLEGAL = "\"<>\\^`{|}"
    private const val HEX = "0123456789abcdefABCDEF"

    fun sanitize(link: String): String {
        val schemeEnd = link.indexOf("://")
        if (schemeEnd < 0) return escape(link)
        val start = schemeEnd + 3
        val fragmentStart = link.indexOf('#', start).let { if (it < 0) link.length else it }
        val queryStart = link.indexOf('?', start).let { if (it < 0 || it > fragmentStart) fragmentStart else it }

        val head = link.substring(start, queryStart)
        // A web address may have an @ in its path, a server link has it only behind the password.
        val at = if (link.startsWith("http", ignoreCase = true)) -1 else head.lastIndexOf('@')
        val pathStart = head.indexOf('/', at + 1).let { if (it < 0) head.length else it }

        return buildString {
            append(link, 0, start)
            if (at >= 0) append(escape(head.substring(0, at), "/@[]")).append('@')
            append(escape(head.substring(at + 1, pathStart)))
            append(escape(head.substring(pathStart), "[]"))
            append(escape(link.substring(queryStart, fragmentStart)))
            if (fragmentStart < link.length) {
                append('#').append(escape(link.substring(fragmentStart + 1), "#"))
            }
        }
    }

    /** One line of a subscription without the damage that copying and web pages do to it. */
    fun normalizeLine(line: String): String {
        val trimmed = line.trim { it.isWhitespace() || it == '\uFEFF' || it == '\u200B' }
        val schemeEnd = trimmed.indexOf("://")
        if (schemeEnd <= 0) return trimmed
        return trimmed.substring(0, schemeEnd).lowercase() + trimmed.substring(schemeEnd).replace("&amp;", "&")
    }

    private fun escape(text: String, extra: String = ""): String = buildString(text.length) {
        text.forEachIndexed { index, char ->
            val isStrayPercent = char == '%' &&
                    (text.getOrNull(index + 1)?.let { it in HEX } != true || text.getOrNull(index + 2)?.let { it in HEX } != true)
            if (isStrayPercent || char in ILLEGAL || char in extra || char.isISOControl() || Character.isSpaceChar(char)) {
                char.toString().toByteArray(Charsets.UTF_8).forEach { byte ->
                    append('%').append(HEX_DIGITS[(byte.toInt() shr 4) and 0xF]).append(HEX_DIGITS[byte.toInt() and 0xF])
                }
            } else {
                append(char)
            }
        }
    }

    private const val HEX_DIGITS = "0123456789ABCDEF"
}
