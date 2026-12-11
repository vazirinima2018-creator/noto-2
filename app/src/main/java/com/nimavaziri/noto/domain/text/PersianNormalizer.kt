package com.nimavaziri.noto.domain.text

/**
 * Normalizes Persian, Arabic, and English text for forgiving offline search across Tasks and Notes.
 * Handles Arabic/Persian letter variants (ي/ى/ئ -> ی, ك -> ک), Persian & Eastern Arabic digits,
 * diacritics/tatweel, and zero-width non-joiners (ZWNJ / نیم‌فاصله).
 */
object PersianNormalizer {

    private val DIACRITICS_REGEX = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val WHITESPACE_REGEX = Regex("[\\s\\u200C\\u200D\\u00A0]+")

    fun normalizeForSearch(input: String): String {
        if (input.isBlank()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                'ي', 'ى', 'ئ', 'ی' -> sb.append('ی')
                'ك', 'ک' -> sb.append('ک')
                'ة', 'ۀ' -> sb.append('ه')
                'ؤ' -> sb.append('و')
                'أ', 'إ', 'ٱ' -> sb.append('ا')
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                '\u200C', '\u200D' -> sb.append(' ')
                else -> sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString()
            .replace(DIACRITICS_REGEX, "")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }

    /** Also returns a spaceless form so "برنامه‌ریزی", "برنامه ریزی", and "برنامهریزی" all match. */
    fun normalizeCompact(input: String): String =
        normalizeForSearch(input).replace(" ", "")

    fun matchesQuery(candidateText: String, rawQuery: String): Boolean {
        val q = normalizeForSearch(rawQuery)
        if (q.isEmpty()) return true
        val normCandidate = normalizeForSearch(candidateText)
        if (normCandidate.contains(q)) return true
        val compactQ = q.replace(" ", "")
        return compactQ.length >= 2 && normCandidate.replace(" ", "").contains(compactQ)
    }

    fun toPersianDigits(input: String): String {
        val out = StringBuilder(input.length)
        for (c in input) {
            if (c in '0'..'9') {
                out.append(('۰'.code + (c.code - '0'.code)).toChar())
            } else {
                out.append(c)
            }
        }
        return out.toString()
    }
}
