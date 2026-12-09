package bg.hanzi.learn.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test

class LangTypeScaleTest {

    @Test
    fun hanziIsIncreasedByThirtyPercentWhilePinyinStaysUnchanged() {
        val base = TextStyle(fontSize = 20.sp, lineHeight = 28.sp)

        val hanzi = LangType.scaled(base, LangType.Kind.TARGET)
        val pinyin = LangType.scaled(base, LangType.Kind.TRANSLITERATION)

        // 1.8 * 1.3 = 2.34 -> 20 * 2.34 = 46.8sp
        assertEquals(2.34f, LangType.TARGET_SCALE, 0.001f)
        assertEquals(46.8f, hanzi.fontSize.value, 0.01f)
        assertEquals(65.52f, hanzi.lineHeight.value, 0.01f)

        // Pinyin remains strictly unchanged at 0.85x.
        assertEquals(0.85f, LangType.TRANSLITERATION_SCALE, 0.001f)
        assertEquals(17.0f, pinyin.fontSize.value, 0.01f)
    }

    @Test
    fun targetHelperScalesEveryLengthTierByThirtyPercent() {
        val base = TextStyle(fontSize = 20.sp, lineHeight = 28.sp)

        assertEquals(20f * 2.34f, LangType.target(base, 1).fontSize.value, 0.01f)
        assertEquals(20f * 2.34f, LangType.target(base, 2).fontSize.value, 0.01f)
        assertEquals(20f * 1.95f, LangType.target(base, 3).fontSize.value, 0.01f)
        assertEquals(20f * 1.50f, LangType.target(base, 4).fontSize.value, 0.01f)
        assertEquals(20f * 1.17f, LangType.target(base, 8).fontSize.value, 0.01f)
    }
}
