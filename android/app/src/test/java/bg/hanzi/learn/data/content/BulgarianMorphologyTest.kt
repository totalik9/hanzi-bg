package bg.hanzi.learn.data.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BulgarianMorphologyTest {

    @Test
    fun posLabelsTranslateBothUposAndLegacyCodesToBulgarian() {
        assertEquals("съществително име", BulgarianMorphology.posLabelBg("NOUN"))
        assertEquals("глагол", BulgarianMorphology.posLabelBg("VERB"))
        assertEquals("прилагателно име", BulgarianMorphology.posLabelBg("ADJ"))
        assertEquals("бройна дума", BulgarianMorphology.posLabelBg("", "cl."))
        assertEquals("глагол / съществително име", BulgarianMorphology.posLabelBg("", "v.,n."))
    }

    @Test
    fun grammarCategoriesTranslateToBulgarian() {
        assertEquals("Наречие", BulgarianMorphology.grammarCategoryBg("Adverb"))
        assertEquals("Глагол", BulgarianMorphology.grammarCategoryBg("Verb"))
        assertEquals("Бройна дума", BulgarianMorphology.grammarCategoryBg("Measure word"))
        assertEquals("Граматика", BulgarianMorphology.grammarCategoryBg("Grammar"))
    }

    @Test
    fun compactFeatsDecodeAndFormatInBulgarian() {
        val feats = BulgarianMorphology.decodeCompactFeats("T=Pres|P=1|N=Sing|A=Imp")
        assertEquals("Pres", feats["T"])
        assertEquals("1", feats["P"])
        val formatted = BulgarianMorphology.formatFeatsBg(feats)
        assertTrue(formatted.contains("сегашно време"))
        assertTrue(formatted.contains("1 л."))
        assertTrue(formatted.contains("ед. ч."))
        assertTrue(formatted.contains("несв. вид"))
    }

    @Test
    fun parseSentenceJsonDecodesTokensAndExtractsSvoSyntax() {
        val json = """
            [
              ["Аз","аз","PRON",2,"nsubj","P=1|N=Sing"],
              ["чета","чета","VERB",0,"root","T=Pres|P=1|N=Sing|A=Imp"],
              ["книга","книга","NOUN",2,"obj","G=Fem|N=Sing|D=Ind"],
              [".",".","PUNCT",2,"punct",""]
            ]
        """.trimIndent()
        val parsed = BulgarianMorphology.parseSentenceJson("Аз чета книга.", 100, json)
        assertNotNull(parsed)
        assertEquals(4, parsed!!.tokens.size)
        assertEquals("чета", parsed.tokens[1].lemma)
        assertEquals("Сказуемо", parsed.tokens[1].deprelBg)

        val summary = BulgarianMorphology.analyzeSyntaxForChinese(parsed)
        assertEquals("Аз", summary.subject)
        assertEquals("чета", summary.predicate)
        assertEquals("книга", summary.directObject)
        assertTrue(summary.chineseTips.any { it.contains("Подлог → Глагол → Допълнение") })
    }

    @Test
    fun proDropAndNegationProduceTargetedChineseTips() {
        val json = """
            [
              ["Не","не","PART",2,"advmod","Pol=Neg"],
              ["пия","пия","VERB",0,"root","T=Pres|P=1|N=Sing|A=Imp"],
              ["вода","вода","NOUN",2,"obj","G=Fem|N=Sing|D=Ind"],
              [".",".","PUNCT",2,"punct",""]
            ]
        """.trimIndent()
        val parsed = BulgarianMorphology.parseSentenceJson("Не пия вода.", 100, json)!!
        val summary = BulgarianMorphology.analyzeSyntaxForChinese(parsed)
        assertNull(summary.subject)
        assertTrue(summary.chineseTips.any { it.contains("我") })
        assertTrue(summary.chineseTips.any { it.contains("不") })
    }

    @Test
    fun pastTenseAndQuestionProduceChineseGrammarTips() {
        val pastJson = """
            [
              ["Той","той","PRON",2,"nsubj","P=3|N=Sing"],
              ["купи","купя","VERB",0,"root","T=Past|P=3|N=Sing|A=Perf"],
              ["книга","книга","NOUN",2,"obj","G=Fem|N=Sing"],
              ["?","?","PUNCT",2,"punct",""]
            ]
        """.trimIndent()
        val parsed = BulgarianMorphology.parseSentenceJson("Той купи книга?", 100, pastJson)!!
        val summary = BulgarianMorphology.analyzeSyntaxForChinese(parsed)
        assertTrue(summary.chineseTips.any { it.contains("了") })
        assertTrue(summary.chineseTips.any { it.contains("吗") })
    }

    @Test
    fun fallbackLemmaCandidatesHandleDefiniteArticlesPluralsAndSuperlatives() {
        assertTrue("книга" in BulgarianMorphology.fallbackLemmaCandidates("книгите"))
        assertTrue("човек" in BulgarianMorphology.fallbackLemmaCandidates("човекът"))
        assertTrue("град" in BulgarianMorphology.fallbackLemmaCandidates("градове"))
        assertTrue("голям" in BulgarianMorphology.fallbackLemmaCandidates("най-голям"))
    }

    @Test
    fun futureTenseComparativeAndWhQuestionGenerateSpecificChineseTips() {
        val futureJson = """
            [
              ["Ще","ще","AUX",2,"aux",""],
              ["отида","отида","VERB",0,"root","T=Pres|P=1|N=Sing|A=Perf"],
              ["утре","утре","ADV",2,"advmod",""]
            ]
        """.trimIndent()
        val futureSummary = BulgarianMorphology.analyzeSyntaxForChinese(
            BulgarianMorphology.parseSentenceJson("Ще отида утре.", 100, futureJson)!!,
        )
        assertTrue(futureSummary.chineseTips.any { it.contains("会 / 要") })

        val cmpJson = """
            [
              ["Той","той","PRON",3,"nsubj","P=3|N=Sing"],
              ["е","съм","AUX",3,"cop","T=Pres|P=3|N=Sing"],
              ["по-висок","висок","ADJ",0,"root","Deg=Cmp|G=Masc|N=Sing"]
            ]
        """.trimIndent()
        val cmpSummary = BulgarianMorphology.analyzeSyntaxForChinese(
            BulgarianMorphology.parseSentenceJson("Той е по-висок.", 100, cmpJson)!!,
        )
        assertTrue(cmpSummary.chineseTips.any { it.contains("比") })

        val whJson = """
            [
              ["Какво","какъв","DET",2,"obj",""],
              ["правиш","правя","VERB",0,"root","T=Pres|P=2|N=Sing|A=Imp"],
              ["?","?","PUNCT",2,"punct",""]
            ]
        """.trimIndent()
        val whSummary = BulgarianMorphology.analyzeSyntaxForChinese(
            BulgarianMorphology.parseSentenceJson("Какво правиш?", 100, whJson)!!,
        )
        assertTrue(whSummary.chineseTips.any { it.contains("въпросителна дума") })
    }
}
