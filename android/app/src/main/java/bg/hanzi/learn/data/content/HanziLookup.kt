package bg.hanzi.learn.data.content

/**
 * Compact dictionary entry kept in memory for instant (<1 ms) tap-to-translate
 * balloons on any Chinese character inside a lesson or sentence.
 */
data class WordLookupEntry(
    val hanzi: String,
    val pinyin: String,
    val meaning: String,
    val audio: String?,
)

/**
 * Fallback entry from the `characters` table when a single character has no
 * standalone row in `words`.
 */
data class CharLookupEntry(
    val char: String,
    val definition: String,
    val radical: String,
    val strokes: Int,
)

/**
 * Lookup result for tapping a Chinese character at [clickedIndex] inside a
 * string (word or sentence).
 *
 * When the clicked character is part of a multi-character word in the sentence
 * (for example tapping `苹` inside `我要三个苹果。`), [matchedHanzi] holds the
 * full word (`苹果`) covering `[startIndex, endIndex]` while [charPinyin] and
 * [charMeaning] optionally describe the individual clicked glyph.
 */
data class HanziLookupResult(
    val clickedChar: String,
    val clickedIndex: Int,
    val matchedHanzi: String,
    val startIndex: Int,
    val endIndex: Int,
    val pinyin: String,
    val meaning: String,
    val audio: String?,
    val charPinyin: String? = null,
    val charMeaning: String? = null,
) {
    val isCompoundMatch: Boolean get() = matchedHanzi.length > 1
}

/**
 * Pure character/word resolver for tap-to-translate balloons.
 *
 * Kept pure (no Android/SQLite imports) so it can be unit-tested on the JVM.
 */
object HanziLookup {

    private const val MAX_WORD_LENGTH = 4

    /**
     * Returns true for CJK Unified Ideographs (including Extension A & Compatibility
     * Ideographs), i.e. Chinese characters that should be individually tappable.
     */
    fun isCjkCharacter(ch: Char): Boolean {
        val code = ch.code
        return (code in 0x4E00..0x9FFF) ||
            (code in 0x3400..0x4DBF) ||
            (code in 0xF900..0xFAFF)
    }

    /**
     * Resolves the meaning of the Chinese character at [index] inside [text].
     *
     * Preference order:
     * 1. Longest dictionary word (length 4 down to 2) in [words] spanning [index]
     *    whose characters are all CJK.
     * 2. Standalone single-character word in [words].
     * 3. Character-table fallback definition in [characters].
     */
    fun resolve(
        text: String,
        index: Int,
        words: Map<String, WordLookupEntry>,
        characters: Map<String, CharLookupEntry> = emptyMap(),
    ): HanziLookupResult? {
        if (index !in text.indices) return null
        val ch = text[index]
        if (!isCjkCharacter(ch)) return null

        val clicked = ch.toString()
        val singleWord = words[clicked]
        val singleChar = characters[clicked]

        // Look for the longest multi-character dictionary word spanning `index`.
        val maxLen = minOf(MAX_WORD_LENGTH, text.length)
        var compoundMatch: Triple<WordLookupEntry, Int, Int>? = null
        for (len in maxLen downTo 2) {
            val minStart = maxOf(0, index - len + 1)
            val maxStart = minOf(index, text.length - len)
            for (start in minStart..maxStart) {
                val end = start + len - 1
                val slice = text.substring(start, end + 1)
                if (!slice.all { isCjkCharacter(it) }) continue
                val entry = words[slice]
                if (entry != null && entry.meaning.isNotBlank()) {
                    compoundMatch = Triple(entry, start, end)
                    break
                }
            }
            if (compoundMatch != null) break
        }

        if (compoundMatch != null) {
            val (entry, start, end) = compoundMatch
            val charMeaning = singleWord?.meaning?.takeIf {
                it.isNotBlank() && !it.equals(entry.meaning, ignoreCase = true)
            } ?: singleChar?.definition?.let { GlossText.english(it) }?.takeIf {
                it.isNotBlank() && !it.equals(entry.meaning, ignoreCase = true)
            }
            val charPinyin = singleWord?.pinyin?.takeIf { it.isNotBlank() }
            return HanziLookupResult(
                clickedChar = clicked,
                clickedIndex = index,
                matchedHanzi = entry.hanzi,
                startIndex = start,
                endIndex = end,
                pinyin = entry.pinyin,
                meaning = entry.meaning,
                audio = entry.audio,
                charPinyin = charPinyin,
                charMeaning = charMeaning,
            )
        }

        if (singleWord != null && singleWord.meaning.isNotBlank()) {
            return HanziLookupResult(
                clickedChar = clicked,
                clickedIndex = index,
                matchedHanzi = singleWord.hanzi,
                startIndex = index,
                endIndex = index,
                pinyin = singleWord.pinyin,
                meaning = singleWord.meaning,
                audio = singleWord.audio,
            )
        }

        if (singleChar != null && singleChar.definition.isNotBlank()) {
            return HanziLookupResult(
                clickedChar = clicked,
                clickedIndex = index,
                matchedHanzi = clicked,
                startIndex = index,
                endIndex = index,
                pinyin = singleWord?.pinyin.orEmpty(),
                meaning = GlossText.english(singleChar.definition),
                audio = singleWord?.audio,
            )
        }

        return null
    }
}
