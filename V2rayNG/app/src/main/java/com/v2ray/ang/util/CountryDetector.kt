package com.v2ray.ang.util

/** Guesses the country of a server from its name. */
object CountryDetector {
    private const val REGIONAL_INDICATOR_A = 0x1F1E6

    // Two-letter words are only trusted for places that commonly host servers.
    private val codes = setOf(
        "AE", "AL", "AM", "AR", "AT", "AU", "AZ", "BA", "BE", "BG", "BR", "CA", "CH", "CL", "CN",
        "CY", "CZ", "DE", "DK", "EE", "EG", "ES", "FI", "FR", "GB", "GE", "GR", "HK", "HR", "HU",
        "IE", "IL", "IN", "IR", "IS", "IT", "JP", "KR", "KZ", "LT", "LU", "LV", "MD", "MX", "MY",
        "NL", "NO", "NZ", "PL", "PT", "QA", "RO", "RS", "RU", "SA", "SE", "SG", "SI", "SK", "TH",
        "TR", "TW", "UA", "US", "VN", "ZA",
    )

    private val names = listOf(
        "germany" to "DE",
        "frankfurt" to "DE",
        "آلمان" to "DE",
        "netherlands" to "NL",
        "amsterdam" to "NL",
        "هلند" to "NL",
        "finland" to "FI",
        "helsinki" to "FI",
        "فنلاند" to "FI",
        "france" to "FR",
        "paris" to "FR",
        "فرانسه" to "FR",
        "united kingdom" to "GB",
        "london" to "GB",
        "انگلیس" to "GB",
        "united states" to "US",
        "america" to "US",
        "آمریکا" to "US",
        "امریکا" to "US",
        "turkey" to "TR",
        "istanbul" to "TR",
        "ترکیه" to "TR",
        "emirates" to "AE",
        "dubai" to "AE",
        "امارات" to "AE",
        "sweden" to "SE",
        "سوئد" to "SE",
        "switzerland" to "CH",
        "سوئیس" to "CH",
        "austria" to "AT",
        "اتریش" to "AT",
        "poland" to "PL",
        "لهستان" to "PL",
        "russia" to "RU",
        "روسیه" to "RU",
        "canada" to "CA",
        "کانادا" to "CA",
        "japan" to "JP",
        "ژاپن" to "JP",
        "singapore" to "SG",
        "سنگاپور" to "SG",
        "hong kong" to "HK",
        "هنگ کنگ" to "HK",
        "armenia" to "AM",
        "ارمنستان" to "AM",
        "iran" to "IR",
        "ایران" to "IR",
        "italy" to "IT",
        "spain" to "ES",
        "india" to "IN",
        "korea" to "KR",
        "australia" to "AU",
    )

    private val codeRegex = Regex("(?<![A-Za-z])[A-Z]{2}(?![A-Za-z])")
    private val flagRegex = Regex("(?:\\uD83C[\\uDDE6-\\uDDFF]){2}\\s*")

    /** The name without its flag emoji, because the flag is shown as a picture next to it. */
    fun withoutFlag(remarks: String): String = flagRegex.replace(remarks, "").trim().ifEmpty { remarks }

    /** @return Upper-case ISO code, or null when nothing reliable was found. */
    fun detect(remarks: String): String? {
        fromFlagEmoji(remarks)?.let { return it }
        names.firstOrNull { remarks.contains(it.first, ignoreCase = true) }?.let { return it.second }
        return codeRegex.findAll(remarks)
            .map { if (it.value == "UK") "GB" else it.value }
            .firstOrNull { it in codes }
    }

    private fun fromFlagEmoji(text: String): String? {
        var previous: Char? = null
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            index += Character.charCount(codePoint)
            val offset = codePoint - REGIONAL_INDICATOR_A
            if (offset !in 0..25) {
                previous = null
                continue
            }
            val letter = 'A' + offset
            previous?.let { return "$it$letter" }
            previous = letter
        }
        return null
    }
}
