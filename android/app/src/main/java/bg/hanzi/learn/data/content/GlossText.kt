package bg.hanzi.learn.data.content

/**
 * How much of a gloss the app shows.
 *
 * A gloss in the corpus is a DICTIONARY ROW, not a definition. The
 * English one comes from CC-CEDICT and carries every sense the
 * dictionary has, separated by ";" and "/":
 *
 *     of; ~'s (possessive particle)/(used after an attribute when it
 *     modifies a noun)/(used at the end of a declarative sentence for
 *     emphasis)
 *
 * The Bulgarian one is a translation of that row, so it carries the
 * same dump:
 *
 *     знак; символ; лого / да се обозначава; да се
 *
 * Measured on the shipped corpus: 2691 of 4000 sampled words have a
 * "/" in the English gloss and 1102 have a ";", and the median English
 * gloss is 35 characters long. The FIRST sense alone is 22 characters
 * -- the dump is two thirds of the text.
 *
 * A beginner does not read a dump. The first sense is the one the word
 * is taught with -- it is the sense of the taught reading -- and the
 * rest is a reference the learner can consult in a real dictionary.
 *
 * So the app shows the first sense. This is a DISPLAY rule and not a
 * data rule: the full gloss stays in the database and in the
 * dictionary's search index, so a learner who searches for the second
 * sense still finds the word.
 *
 * The Bulgarian gloss is trimmed by a different rule, because it does
 * not come from one place:
 *
 *   "human"         the owner wrote it. It is short by construction
 *                   (median 12 characters) and a ";" in it means "or"
 *                   -- "страна; край" is two ways to say the same
 *                   thing, and both are wanted. It is shown whole.
 *
 *   "human+machine" the human gloss, then the machine senses the
 *                   human gloss does not cover, separated by " / ".
 *                   The human part is what the owner wrote, so it is
 *                   what the app shows.
 *
 *   "machine"       the translation of a dictionary row. It is trimmed
 *                   at the first ";" or "/", whichever comes first.
 *
 * The functions are plain and pure so they can be tested without a
 * device -- a card that shows a different meaning from the one the
 * word is taught with is a card that teaches the wrong thing.
 */
object GlossText {

    /**
     * The first sense of an English gloss.
     *
     * The row is cut at the first ";" and at the first "/", whichever
     * comes first: both separate senses in CC-CEDICT.
     *
     * A row that STARTS with a separator has no first sense of its
     * own, so the whole row is returned -- an empty gloss is worse
     * than a long one.
     *
     * @param text the English gloss as the database holds it
     */
    fun english(text: String): String = firstSense(text)

    /**
     * The Bulgarian gloss as the app shows it.
     *
     * @param text the Bulgarian gloss
     * @param source where the gloss came from: "human", "human+machine"
     *   or "machine"
     */
    fun bulgarian(text: String, source: String): String {
        if (text.isBlank()) return ""
        return when {
            // The owner's own gloss: shown whole.
            source == "human" -> text.trim()
            // The human gloss leads and the machine senses follow it,
            // separated by " / ". The human part is the one that was
            // written to be taught, so the cut is at the " / ".
            source == "human+machine" -> {
                val cut = text.indexOf('/')
                if (cut <= 0) text.trim() else text.substring(0, cut).trim()
            }
            // A machine translation of a dictionary row: the first
            // sense is the one worth showing.
            else -> firstSense(text)
        }
    }

    /**
     * The first sense of a gloss.
     *
     * The row is cut at the first ";" and at the first "/", whichever
     * comes first.
     *
     * @param text the gloss as the database holds it
     */
    fun firstSense(text: String): String {
        if (text.isBlank()) return ""
        val semicolon = text.indexOf(';')
        val slash = text.indexOf('/')
        val cut = when {
            semicolon < 0 -> slash
            slash < 0 -> semicolon
            else -> minOf(semicolon, slash)
        }
        // A separator at the very start means the row does not begin
        // with a sense: the whole row is the meaning.
        if (cut <= 0) return text.trim()
        val head = text.substring(0, cut).trim()
        return if (head.isBlank()) text.trim() else head
    }
}
