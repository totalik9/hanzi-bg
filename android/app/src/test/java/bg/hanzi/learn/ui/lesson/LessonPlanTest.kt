package bg.hanzi.learn.ui.lesson

import bg.hanzi.learn.data.content.WordEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * How a lesson is put together.
 *
 * The order of the steps is the teaching, and the distractors are what
 * the learner is actually being asked to tell apart. Both are worth a
 * test that needs no device.
 */
class LessonPlanTest {

    private fun word(hanzi: String, gloss: String) = WordEntry(
        hanzi = hanzi,
        pinyin = "p",
        pinyinTones = "p",
        pos = "",
        glossEn = gloss,
        glossBg = gloss,
        hskLevel = "1",
        isVerb = false,
        freq = 1,
        audio = "",
        glossSource = "human",
    )

    private fun character(char: String) = bg.hanzi.learn.data.content.CharacterEntry(
        char = char,
        strokes = 1,
        radical = "",
        definition = "",
        medians = "[[[0,0],[100,100]]]",
    )

    private fun example(hanzi: String, sentence: String) =
        bg.hanzi.learn.data.content.ExampleEntry(
            hanzi = hanzi,
            sentence = sentence,
            pinyin = "p",
            translationBg = "превод",
        )

    private val words = listOf(
        word("一", "едно"),
        word("二", "две"),
        word("三", "три"),
        word("四", "четири"),
        word("五", "пет"),
    )

    // -- the teaching and the test are apart --------------------------
    //
    // The owner of the app asked for it:
    //
    //   "teach a batch, test the batch next day or next time the app
    //   is started"
    //
    // So a lesson TEACHES the words of its own batch and TESTS the
    // words of the batch before it. A word is never taught and asked
    // about in the same breath: a learner who hears a word for the
    // first time cannot recognise it five seconds later.

    @Test
    fun aVocabularyLessonTeachesItsWordsAndDoesNotTestThem() {
        val cards = LessonPlan.cards(
            words = words,
            testWords = emptyList(),
            writingEnabled = false,
        )

        // Five words, one unified listen-and-say step each (no duplicate tap)
        // and no question about any of them.
        assertEquals(5, cards.size)
        assertEquals(5, cards.count { it.step == LessonStep.LISTEN })
        assertEquals(0, cards.count { it.step == LessonStep.SAY })
        assertEquals(0, cards.count { it.step == LessonStep.RECOGNISE })
    }

    @Test
    fun theStepsComeInTheTaughtOrder() {
        val cards = LessonPlan.cards(
            words = words.take(1),
            testWords = emptyList(),
            writingEnabled = false,
        )

        assertEquals(1, cards.size)
        assertEquals(LessonStep.LISTEN, cards[0].step)
    }

    @Test
    fun thePreviousBatchIsTestedWithOneQuestionPerWord() {
        val batch = listOf(word("书", "книга"), word("人", "човек"), word("吃", "ям"))

        val cards = LessonPlan.cards(
            words = words.take(2),
            testWords = batch,
            writingEnabled = false,
        )

        // Two new words taught (one step each) and three old words tested.
        assertEquals(2 + 3, cards.size)
        val questions = cards.filter { it.step == LessonStep.RECOGNISE }
        assertEquals(3, questions.size)
        assertEquals(batch.map { it.hanzi }, questions.map { it.word.hanzi })
    }

    @Test
    fun aLessonWithNoPreviousBatchHasNoQuestion() {
        // The first vocabulary lesson of the path: there is no batch
        // before it, so it only teaches.
        val cards = LessonPlan.cards(
            words = words.take(2),
            testWords = emptyList(),
            writingEnabled = false,
        )

        assertEquals(0, cards.count { it.step == LessonStep.RECOGNISE })
        assertFalse(LessonPlan.hasTestCards(cards))
    }

    @Test
    fun aLessonWithAQuestionIsTested() {
        val cards = LessonPlan.cards(
            words = words.take(2),
            testWords = listOf(word("书", "книга")),
            writingEnabled = false,
        )

        assertTrue(LessonPlan.hasTestCards(cards))
    }

    @Test
    fun aLessonWithNoWordsHasNoCardsAtAll() {
        // A reading lesson teaches the sound system with cards, not
        // with words, and it is not tested either.
        val cards = LessonPlan.cards(
            words = emptyList(),
            testWords = listOf(word("书", "книга")),
            writingEnabled = false,
        )

        assertTrue(cards.isEmpty())
        assertFalse(LessonPlan.hasTestCards(cards))
    }

    @Test
    fun theWritingStepComesOnlyWhenItIsEnabled() {
        val cards = LessonPlan.cards(
            words = words.take(1),
            testWords = emptyList(),
            writingEnabled = true,
            characters = mapOf("一" to listOf(character("一"))),
        )

        assertEquals(2, cards.size)
        assertEquals(LessonStep.LISTEN, cards[0].step)
        assertEquals(LessonStep.WRITE, cards[1].step)
    }

    @Test
    fun theWritingStepIsSkippedWhenThereIsNoStrokeData() {
        // The app cannot draw what it does not have data for, so the
        // step is skipped rather than shown as an empty canvas.
        val cards = LessonPlan.cards(
            words = words.take(1),
            testWords = emptyList(),
            writingEnabled = true,
            characters = emptyMap(),
        )

        assertEquals(1, cards.size)
        assertEquals(0, cards.count { it.step == LessonStep.WRITE })
    }

    @Test
    fun everyQuestionHasFourOptionsAndOneOfThemIsTheRightAnswer() {
        val batch = (1..5).map { word("旧$it", "старо $it") }
        val cards = LessonPlan.cards(
            words = words,
            testWords = batch,
            writingEnabled = false,
        )

        val questions = cards.filter { it.step == LessonStep.RECOGNISE }
        assertTrue(questions.isNotEmpty())
        for (question in questions) {
            assertEquals(LessonPlan.OPTION_COUNT, question.options.size)
            assertTrue(question.correctIndex in question.options.indices)
            assertEquals(
                question.word.glossBg,
                question.options[question.correctIndex],
            )
        }
    }

    @Test
    fun theDistractorsAreOtherRealMeanings() {
        val batch = (1..5).map { word("旧$it", "старо $it") }
        val cards = LessonPlan.cards(
            words = words,
            testWords = batch,
            writingEnabled = false,
        )

        val meanings = (words + batch).map { it.glossBg }
        for (question in cards.filter { it.step == LessonStep.RECOGNISE }) {
            for (option in question.options) {
                assertTrue(
                    "the option '$option' is not a meaning of any word of the lesson",
                    meanings.contains(option),
                )
            }
        }
    }

    @Test
    fun theOptionsAreNotAlwaysInTheSameOrder() {
        // A fixed order would let a learner answer from the position of
        // the button instead of from the meaning.
        val batch = listOf(word("书", "книга"), word("人", "човек"), word("吃", "ям"))
        val first = LessonPlan.cards(
            words = words,
            testWords = batch,
            writingEnabled = false,
            random = Random(1),
        )
        val second = LessonPlan.cards(
            words = words,
            testWords = batch,
            writingEnabled = false,
            random = Random(2),
        )

        val firstOptions = first.first { it.step == LessonStep.RECOGNISE }.options
        val secondOptions = second.first { it.step == LessonStep.RECOGNISE }.options
        assertFalse(firstOptions == secondOptions)
    }

    @Test
    fun theKnownWordsAreThePoolOfTheDistractorsAndNotCards() {
        // The words the learner already knows are the pool the wrong
        // meanings come from. They are not questions: the test of the
        // lesson is the previous batch and nothing else.
        val known = listOf(word("书", "книга"), word("人", "човек"), word("吃", "ям"))

        val cards = LessonPlan.cards(
            words = words.take(2),
            testWords = emptyList(),
            writingEnabled = false,
            knownWords = known,
        )

        assertEquals(2, cards.size)
        assertEquals(0, cards.count { it.step == LessonStep.RECOGNISE })
    }

    @Test
    fun anEmptyLessonHasNoCards() {
        assertTrue(
            LessonPlan.cards(
                words = emptyList(),
                testWords = emptyList(),
                writingEnabled = false,
            ).isEmpty(),
        )
    }

    // -- the score ----------------------------------------------------

    @Test
    fun theScoreIsThePercentageOfRightAnswers() {
        // The score is the RECOGNITION: the questions the learner was
        // asked, and nothing else.
        assertEquals(100, LessonPlan.recognitionScore(8, 8))
        assertEquals(50, LessonPlan.recognitionScore(4, 8))
        assertEquals(0, LessonPlan.recognitionScore(0, 8))
        assertEquals(0, LessonPlan.recognitionScore(3, 0))
    }

    @Test
    fun theScoreOfALessonWithQuestionsIsUnchangedByTheReshuffle() {
        // The score is computed from the same numbers as before: the
        // questions that were answered. Moving the questions from the
        // middle of the lesson to the end of it does not move the
        // score.
        assertEquals(100, LessonPlan.recognitionScore(8, 8))
        assertEquals(50, LessonPlan.recognitionScore(4, 8))
    }

    // -- the writing is scored separately ------------------------------
    //
    // The writing used to be a full point that the learner could not
    // lose: pressing "Готово" awarded it whether a single stroke had
    // been traced or not. A learner who skipped every write step still
    // scored 100 % on those cards.
    //
    // And it used to be HALF of the lesson's score, so a learner who
    // knew every word and traced nothing was told the lesson was not
    // passed. That was measured in the session of 2026-11-23, and it
    // is what the two numbers of the result screen are for.

    @Test
    fun writingIsWorthHalfAPointEach() {
        // Eight questions and eight characters to write: the lesson is
        // worth sixteen half-points of recognition and eight of writing.
        //
        // Every question right and nothing traced: 16 of 24 = 66 %.
        assertEquals(66, LessonPlan.scoreWithWriting(8, 8, 0, 8))
        // Every question right and every character traced: 24 of 24.
        assertEquals(100, LessonPlan.scoreWithWriting(8, 8, 8, 8))
    }

    @Test
    fun writingCanOnlyLowerTheCombinedScore() {
        // The COMBINED score -- the old one -- still counts the
        // writing. It is kept so the two can be compared; it is not
        // what the app shows and not what the pass mark is on.
        assertEquals(33, LessonPlan.scoreWithWriting(4, 8, 0, 8))
        assertEquals(66, LessonPlan.scoreWithWriting(4, 8, 8, 8))
    }

    @Test
    fun theCombinedScoreIsNeverAboveOneHundred() {
        // The bug: the writing points were added to the numerator but
        // not to the denominator, so a learner who answered everything
        // right AND traced everything scored 150 %.
        assertEquals(100, LessonPlan.scoreWithWriting(10, 10, 10, 10))
        assertEquals(100, LessonPlan.scoreWithWriting(10, 10, 20, 10))
    }

    @Test
    fun aLessonWithoutQuestionsHasNoScore() {
        assertEquals(0, LessonPlan.scoreWithWriting(0, 0, 0, 0))
        assertEquals(0, LessonPlan.scoreWithWriting(0, 0, 5, 0))
    }

    @Test
    fun theHandwritingDoesNotFailALessonTheLearnerPassed() {
        // THE MEASURED DEFECT.
        //
        // The session of 2026-11-23: the learner answered eight of
        // eight questions right and traced nothing of the twenty
        // characters. The old score was
        //
        //     (8 x 2 + 0) / (8 x 2 + 20) = 16/36 = 44 %
        //
        // and the lesson was FAILED -- so the next lesson stayed
        // locked for a learner who knew every word.
        //
        // The recognition is the score and the pass mark now, so the
        // handwriting cannot take the path away.
        assertEquals(100, LessonPlan.recognitionScore(8, 8))
        assertTrue(LessonPlan.passed(8, 8))
    }

    @Test
    fun theHandwritingIsStillReported() {
        // It is worth points and the learner sees them: the writing
        // did not stop counting, it stopped GATING.
        assertTrue(LessonPlan.scoreWithWriting(8, 8, 0, 20) < 100)
        assertEquals(100, LessonPlan.scoreWithWriting(8, 8, 20, 20))
    }

    @Test
    fun aLessonIsPassedAtEightyPercent() {
        // Eight of ten is 80 %: the lesson is passed.
        assertTrue(LessonPlan.passed(8, 10))
        // Seven of ten is 70 %: it is not.
        assertFalse(LessonPlan.passed(7, 10))
        // A lesson with no questions is not passed on the recognition:
        // there was nothing to recognise.
        assertFalse(LessonPlan.passed(0, 0))
    }

    // -- the clone of the answer ----------------------------------------
    //
    // The hand-written gloss patch writes "малко" and the machine
    // translation of another word writes "Малко". They are different
    // strings, so an exact comparison keeps both -- and the learner is
    // shown two options that read the same, one of which is marked
    // wrong. Fifteen cards of the learning path were in this state.

    @Test
    fun theAnswerIsNotAlsoOfferedAsADistractor() {
        val pool = listOf("малко", "Малко", "много", " голем", "малко")

        val options = LessonPlan.chooseOptions("малко", pool, Random(7))

        // "Малко" reads the same as the answer, so it is not a
        // distractor.
        assertFalse(options.contains("Малко"))
        // And the answer itself is there exactly once.
        assertEquals(1, options.count { it == "малко" })
    }

    @Test
    fun noOptionReadsTheSameAsTheAnswer() {
        val pool = listOf("малко", "Малко", "МАЛКО", "  малко  ", "много")

        val options = LessonPlan.chooseOptions("малко", pool, Random(7))

        // The answer is in the list -- that is the point of it. What
        // must not be there is a SECOND option that reads the same, or
        // the learner is shown two identical buttons and one of them
        // is marked wrong.
        val clones = options.filter { it.trim().lowercase() == "малко" }
        assertEquals(
            "the answer must appear exactly once, with no clone beside it",
            1,
            clones.size,
        )
    }

    @Test
    fun aPoolWithTooFewMeaningsGivesFewerOptions() {
        // The answer and one distractor: the card asks a question with
        // two options rather than padding the list with a meaning that
        // is not in the pool.
        val options = LessonPlan.chooseOptions("малко", listOf("малко", "много"), Random(7))

        assertEquals(2, options.size)
        assertTrue(options.contains("малко"))
        assertTrue(options.contains("много"))
    }

    // -- the twin of the answer ----------------------------------------
    //
    // Two DIFFERENT words can have the same everyday Bulgarian meaning,
    // and then the card asks a question that has two right answers. It
    // happened for real on 2026-11-23: the review card of 二 offered
    // "два" and "две", and the everyday word "два" was marked wrong.

    @Test
    fun aTwinOfTheAnswerIsNotOffered() {
        // 二 is "два", 两 is "два, когато броим предмети". The second
        // one must not sit next to the first one as a "wrong" answer.
        val options = LessonPlan.chooseOptions(
            "два",
            listOf("два", "два, когато броим предмети", "десет", "осем"),
            Random(7),
        )

        assertTrue(options.contains("два"))
        assertFalse(
            "a twin of the answer must not be offered",
            options.contains("два, когато броим предмети"),
        )
    }

    @Test
    fun twoOptionsThatReadTheSameAreNotOffered() {
        // "малко" and "малък" are the same word in two sizes, and a
        // card with them asks the learner to choose between buttons
        // that read the same.
        val options = LessonPlan.chooseOptions(
            "много",
            listOf("много", "много; изключително", "малко", "малък", "няколко"),
            Random(7),
        )

        assertTrue(options.contains("много"))
        assertFalse(options.contains("много; изключително"))
        assertEquals(
            "only one of the two ways of writing 'small' may be offered",
            1,
            options.count { it == "малко" || it == "малък" },
        )
    }

    @Test
    fun theAnswerIsAlwaysInTheOptions() {
        val pool = listOf("два", "два, когато броим предмети", "десет", "осем", "пет")
        val options = LessonPlan.chooseOptions("два", pool, Random(11))

        assertEquals(1, options.count { it == "два" })
        assertTrue(options.size >= 2)
    }

    // -- the example sentence -----------------------------------------
    //
    // The owner of the app asked for it:
    //
    //   "add example sentence with translation below it"
    //
    // The sentence belongs to the card that ASKS about the word, and it
    // is the sentence of that word -- not of another word of the
    // lesson.

    @Test
    fun theTestCardCarriesTheExampleSentenceOfItsWord() {
        val cards = LessonPlan.cards(
            words = words.take(1),
            testWords = listOf(word("二", "две")),
            writingEnabled = false,
            examples = mapOf("二" to example("二", "我有两个。 ")),
        )

        val question = cards.first { it.step == LessonStep.RECOGNISE }
        assertEquals("我有两个。 ", question.example?.sentence)
        assertEquals("二", question.example?.hanzi)
    }

    @Test
    fun aWordWithoutAnExampleHasNoSentence() {
        // The corpus has no translated sentence for every word. The
        // card must work without one -- an empty box is not a crash.
        val cards = LessonPlan.cards(
            words = words.take(1),
            testWords = listOf(word("二", "две")),
            writingEnabled = false,
            examples = emptyMap(),
        )

        val question = cards.first { it.step == LessonStep.RECOGNISE }
        assertEquals(null, question.example)
    }

    @Test
    fun theTaughtCardsDoNotCarryAnExample() {
        // The teaching card shows the word, its meaning and its sound.
        // The sentence is the context of a QUESTION, and a card that
        // shows the answer before it is asked is not a question.
        val cards = LessonPlan.cards(
            words = words.take(1),
            testWords = emptyList(),
            writingEnabled = false,
            examples = mapOf("一" to example("一", "一个。 ")),
        )

        assertTrue(cards.all { it.example == null })
    }

    // -- BulTreeBank lemma-aware & POS-matched distractors ------------

    private fun richWord(
        hanzi: String,
        gloss: String,
        bgLemma: String,
        bgUpos: String,
    ) = WordEntry(
        hanzi = hanzi,
        pinyin = "p",
        pinyinTones = "p",
        pos = "",
        glossEn = gloss,
        glossBg = gloss,
        hskLevel = "1",
        isVerb = bgUpos == "VERB",
        freq = 1,
        audio = "",
        glossSource = "human",
        bgLemma = bgLemma,
        bgUpos = bgUpos,
    )

    @Test
    fun lemmaTwinsWithDifferentStemsAreNeverOfferedTogether() {
        // "човек" and "хора" share zero prefix letters, yet share the Bulgarian
        // BulTreeBank lemma "човек". They must never appear as answer + distractor.
        val target = richWord("人", "човек", "човек", "NOUN")
        val pool = listOf(
            target,
            richWord("人们", "хора", "човек", "NOUN"),
            richWord("书", "книга", "книга", "NOUN"),
            richWord("水", "вода", "вода", "NOUN"),
            richWord("茶", "чай", "чай", "NOUN"),
        )
        val options = LessonPlan.chooseOptionsForWord(target, pool, Random(42))
        assertTrue(options.contains("човек"))
        assertFalse("lemma twin 'хора' must not be offered with 'човек'", options.contains("хора"))
        assertEquals(4, options.size)
    }

    @Test
    fun distractorsPreferMatchingBulgarianPartOfSpeech() {
        val target = richWord("吃", "ям", "ям", "VERB")
        val verbs = listOf(
            target,
            richWord("喝", "пия", "пия", "VERB"),
            richWord("看", "гледам", "гледам", "VERB"),
            richWord("写", "пиша", "пиша", "VERB"),
        )
        val nouns = listOf(
            richWord("书", "книга", "книга", "NOUN"),
            richWord("水", "вода", "вода", "NOUN"),
            richWord("茶", "чай", "чай", "NOUN"),
            richWord("猫", "котка", "котка", "NOUN"),
        )
        val options = LessonPlan.chooseOptionsForWord(target, verbs + nouns, Random(7))
        val verbMeanings = verbs.map { it.displayMeaning }.toSet()
        assertEquals(4, options.size)
        assertTrue(
            "all options for a VERB should come from VERBs when 3+ are available: $options",
            options.all { it in verbMeanings },
        )
    }
}
