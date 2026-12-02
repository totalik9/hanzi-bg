package bg.hanzi.learn.data.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * How much of a gloss the app shows.
 *
 * The corpus carries DICTIONARY ROWS, not definitions, and the app
 * shows the first sense of them. These are the rows that are actually
 * in the shipped database, measured out of it -- so a rule that looks
 * right on a made-up example and cuts a real gloss in the wrong place
 * is caught here.
 */
class GlossTextTest {

    @Test
    fun theEnglishGlossIsCutAtItsFirstSense() {
        // A real row: the first sense is "of".
        assertEquals(
            "of",
            GlossText.english(
                "of; ~'s (possessive particle)/(used after an attribute " +
                    "when it modifies a noun)/(used at the end of a " +
                    "declarative sentence for emphasis)",
            ),
        )
    }

    @Test
    fun theEnglishGlossIsCutAtTheSlashToo() {
        // A real row: the first sense is "side".
        assertEquals(
            "side",
            GlossText.english("side/edge/margin/border/boundary/simultaneously"),
        )
    }

    @Test
    fun theShortestEnglishSensesAreLeftAlone() {
        assertEquals("good", GlossText.english("good"))
        assertEquals("to eat", GlossText.english("to eat"))
    }

    @Test
    fun anEnglishGlossThatStartsWithASeparatorIsKeptWhole() {
        // The row has no first sense of its own, so nothing is cut.
        val slashRow = "/...right?/...OK?/...I presume."
        assertEquals(slashRow, GlossText.english(slashRow))
        val semicolonRow = "; only sense"
        assertEquals(semicolonRow, GlossText.english(semicolonRow))
    }

    @Test
    fun theOwnersGlossIsShownWhole() {
        // A ";" in a hand-written gloss means "or" -- both ways of
        // saying the thing are wanted, so nothing is cut.
        assertEquals(
            "страна; край",
            GlossText.bulgarian("страна; край", "human"),
        )
        assertEquals(
            "не е проблем; няма защо",
            GlossText.bulgarian("не е проблем; няма защо", "human"),
        )
    }

    @Test
    fun theCombinedGlossKeepsTheHumanPart() {
        // A real row: the owner wrote "кувертюра" and the machine
        // added "Стъпка" after the " / ".
        assertEquals(
            "кувертюра",
            GlossText.bulgarian("кувертюра / Стъпка", "human+machine"),
        )
    }

    @Test
    fun aMachineGlossIsCutAtItsFirstSense() {
        // A real row: the first sense is "знак".
        assertEquals(
            "знак",
            GlossText.bulgarian("знак; символ; лого / да се обозначава; да се", "machine"),
        )
        assertEquals(
            "Пълно",
            GlossText.bulgarian("Пълно / Неформално / Подходящ", "machine"),
        )
    }

    @Test
    fun aGlossWithNothingToCutIsLeftAlone() {
        assertEquals("вода", GlossText.bulgarian("вода", "machine"))
        assertEquals("", GlossText.bulgarian("", "machine"))
    }

    @Test
    fun everyShownGlossIsShorterThanTheRowItCameFrom() {
        // The point of the rule: what the learner reads is shorter than
        // what the dictionary holds. Measured over real rows.
        val rows = listOf(
            "side/edge/margin/border/boundary/simultaneously",
            "to bore through; to pierce; to perforate/to go through; to cross",
            "car/vehicle/machine/to shape with a lathe/Kangxi radical 159",
            "to eat; to consume/to eat at (a cafeteria etc)/to eradicate",
        )
        for (row in rows) {
            val shown = GlossText.english(row)
            assertTrue(
                "\"$shown\" must be shorter than \"$row\"",
                shown.length < row.length,
            )
        }
    }
}
