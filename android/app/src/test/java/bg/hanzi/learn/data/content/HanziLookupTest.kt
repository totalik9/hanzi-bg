package bg.hanzi.learn.data.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HanziLookupTest {

    private val words = mapOf(
        "我" to WordLookupEntry("我", "wǒ", "аз", "wo.ogg"),
        "要" to WordLookupEntry("要", "yào", "искам", "yao.ogg"),
        "三" to WordLookupEntry("三", "sān", "три", "san.ogg"),
        "个" to WordLookupEntry("个", "gè", "броителна дума", "ge.ogg"),
        "苹果" to WordLookupEntry("苹果", "píngguǒ", "ябълка", "pingguo.ogg"),
        "果" to WordLookupEntry("果", "guǒ", "плод", "guo.ogg"),
    )

    private val chars = mapOf(
        "苹" to CharLookupEntry("苹", "apple; duckweed", "艹", 8),
        "茶" to CharLookupEntry("茶", "tea", "艹", 9),
    )

    @Test
    fun tappingSingleWordInSentenceReturnsItsMeaning() {
        val sentence = "我要三个苹果。"
        val result = HanziLookup.resolve(sentence, 1, words, chars)

        assertNotNull(result)
        assertEquals("要", result!!.clickedChar)
        assertEquals("要", result.matchedHanzi)
        assertEquals("yào", result.pinyin)
        assertEquals("искам", result.meaning)
        assertEquals("yao.ogg", result.audio)
        assertFalse(result.isCompoundMatch)
        assertEquals(1, result.startIndex)
        assertEquals(1, result.endIndex)
    }

    @Test
    fun tappingCharInsideCompoundWordResolvesFullCompoundAndCharHint() {
        val sentence = "我要三个苹果。"
        val result = HanziLookup.resolve(sentence, 5, words, chars) // '果' in '苹果'

        assertNotNull(result)
        assertEquals("果", result!!.clickedChar)
        assertEquals("苹果", result.matchedHanzi)
        assertEquals("píngguǒ", result.pinyin)
        assertEquals("ябълка", result.meaning)
        assertTrue(result.isCompoundMatch)
        assertEquals(4, result.startIndex)
        assertEquals(5, result.endIndex)
        assertEquals("guǒ", result.charPinyin)
        assertEquals("плод", result.charMeaning)
    }

    @Test
    fun tappingCharNotInWordsFallsBackToCharactersTable() {
        val result = HanziLookup.resolve("喝茶。", 1, words, chars)

        assertNotNull(result)
        assertEquals("茶", result!!.matchedHanzi)
        assertEquals("tea", result.meaning)
        assertFalse(result.isCompoundMatch)
    }

    @Test
    fun punctuationAndOutOfBoundsReturnNull() {
        val sentence = "我要三个苹果。"
        assertNull(HanziLookup.resolve(sentence, sentence.lastIndex, words, chars))
        assertNull(HanziLookup.resolve(sentence, -1, words, chars))
        assertNull(HanziLookup.resolve(sentence, 99, words, chars))
        assertNull(HanziLookup.resolve("abc", 0, words, chars))
    }
}
