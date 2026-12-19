package bg.hanzi.learn.ui.screens.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bg.hanzi.learn.audio.AudioPlayer
import bg.hanzi.learn.data.content.BgSentenceParse
import bg.hanzi.learn.data.content.CharacterEntry
import bg.hanzi.learn.data.content.ContentRepository
import bg.hanzi.learn.data.content.HanziLookupResult
import bg.hanzi.learn.data.content.ImeIndex
import bg.hanzi.learn.data.content.LevelSelection
import bg.hanzi.learn.data.content.SentenceEntry
import bg.hanzi.learn.data.content.WordEntry
import bg.hanzi.learn.data.ime.PinyinIme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import kotlin.random.Random

/**
 * The five exercises the A2 simulation says are missing.
 *
 * Each mode carries a DESCRIPTION and a HELP text, in Bulgarian,
 * because the learner meets the modes before they meet the words: a
 * row that says only "Производство" asks the learner to guess what
 * the mode is for.
 *
 * The description is one line and is always visible. The help is
 * longer and is shown when the learner asks for it, so that the list
 * of the five modes still fits on a phone screen.
 */
enum class PracticeMode(
    val label: String,
    val description: String,
    val help: String,
) {
    PRODUCTION(
        "Производство",
        "Напиши думата на китайски и намери я сред предложените.",
        "Приложението ти дава смисъла на една дума. Ти пишеш как се\n" +
            "произнася с латински букви (пиньин) и натискаш бутона. Ако\n" +
            "не си сигурен, можеш да натиснеш предложения знак от долу.",
    ),
    LISTENING(
        "Слушане",
        "Чуй думата и избери правилния знак.",
        "Натисни бутона с говорителя и изслушай думата. После\n" +
            "избери знака, който чу, и натисни „Това е думата“ под него.",
    ),
    WORD_ORDER(
        "Подреждане",
        "Подреди думите в правилния ред и получи изречение.",
        "От долу има отделни думи. Натисни ги в реда, в който\n" +
            "искаш да стоят, и натисни „Провери“. Ако сбъркаш, можеш\n" +
            "да натиснеш думата отгоре, за да я махнеш.",
    ),
    WRITING(
        "Писане",
        "Проследи знака с пръст, щрих по щрих.",
        "Сивият контур е знакът. Пусни пръст по него — щрих по щрих,\n" +
            "в реда, в който се пише. Бутонът „Изчисти“ изтрива\n" +
            "всичко, ако сбъркаш.",
    ),
    GRAMMAR_QUIZ(
        "Граматика",
        "Прочети изречението и разбери какво означава.",
        "Тук са примери от граматичните правила на китайския.\n" +
            "Избери правилния превод на изречението.",
    ),
}

/**
 * How many sentences the word-order pool holds.
 *
 * It used to be 60, and the pool was the 60 SHORTEST sentences with a
 * Bulgarian translation, so the learner met the same six words over
 * and over and then hit "Няма повече изречения". The pool is now
 * shuffled over the whole set, so the same sentence does not come back
 * immediately, and the limit is large enough to last.
 */
private const val SENTENCE_POOL = 2000

/** A listening exercise: hear the word, pick the right one. */
data class ListeningExercise(
    val word: WordEntry,
    val options: List<WordEntry>,
    val answered: Boolean = false,
    val correct: Boolean = false,
    val pickedHanzi: String? = null,
)

/** One example that came with a grammar point. */
data class GrammarExample(
    val pointTitle: String,
    val level: String,
    val zh: String,
    val pinyin: String,
    val en: String,
    /**
     * The Bulgarian gloss of the example.
     *
     * The grammar quiz asks the learner to match a Chinese sentence to
     * its meaning, and the answer has to be in Bulgarian: the app is
     * for Bulgarian learners of Chinese, and asking them to pick an
     * English meaning is asking them to read English to learn Chinese.
     *
     * The English gloss is kept as the fallback for the examples that
     * have not been translated yet.
     */
    val bg: String = "",
) {
    /** The gloss the quiz shows: Bulgarian when there is one. */
    val meaning: String get() = bg.ifBlank { en }
}

/**
 * A grammar quiz: the learner sees a Chinese example and has to pick its
 * meaning.
 *
 * The simulation found that the grammar is REACHED by every student but
 * only as reference text -- nothing tests it. The 3 286 examples that
 * came with the grammar points are the material for that test.
 */
data class GrammarQuizExercise(
    val pointTitle: String,
    val level: String,
    val exampleZh: String,
    val examplePinyin: String,
    val options: List<String>,
    val correctAnswer: String,
    val answered: Boolean = false,
    val correct: Boolean = false,
    val pickedOption: String? = null,
)

/** A word-order exercise: the tokens to arrange and the right answer. */
data class WordOrderExercise(
    val sentence: SentenceEntry,
    val tokens: List<String>,
    val shuffled: List<String>,
    /** The tokens the learner has placed so far, in the order they placed them. */
    val picked: List<String> = emptyList(),
    val answered: Boolean = false,
    val correct: Boolean = false,
    /** BulTreeBank dependency parse of [sentence.translationBg], when available. */
    val bgParse: BgSentenceParse? = null,
)

/** A production exercise: show the meaning, the learner types the pinyin. */
data class ProductionExercise(
    val word: WordEntry,
    val typed: String = "",
    val candidates: List<PinyinIme.Candidate> = emptyList(),
    val answered: Boolean = false,
    val correct: Boolean = false,
)

/** A writing exercise: a character and its stroke order. */
data class WritingExercise(
    val word: WordEntry,
    val character: CharacterEntry?,
)

/**
 * Why the listening mode has nothing to show.
 *
 * The two cases look identical from the outside -- the panel is empty
 * either way -- but they are not the same thing to the learner:
 *
 *   NO_AUDIO   the level has no pronunciation clips at all. Every level
 *              has clips now -- the audio for HSK 7 to 9 was built in
 *              November 2026 -- but a level can lose them, and then the
 *              mode cannot work there.
 *
 *   EXHAUSTED  every word that has a clip has already been used in
 *              this session. The mode works; the session is over.
 *
 * Telling them apart matters, because the level selector lets the
 * learner pick HSK 7-9, and "Няма повече думи за упражнение" there
 * reads like a broken app rather than like missing audio.
 */
enum class ListeningEmptyReason {
    NO_AUDIO,
    EXHAUSTED,
}

data class PracticeUiState(
    val loading: Boolean = true,
    val mode: PracticeMode = PracticeMode.PRODUCTION,
    val production: ProductionExercise? = null,
    val listening: ListeningExercise? = null,
    val wordOrder: WordOrderExercise? = null,
    val writing: WritingExercise? = null,
    val grammarQuiz: GrammarQuizExercise? = null,
    val finished: Boolean = false,
    val correctCount: Int = 0,
    val totalCount: Int = 0,
    /** The levels the pool is drawn from, for the screen's title. */
    val levelLabel: String = "",
    /**
     * Why the listening mode is empty, when it is.
     *
     * Null while the mode has something to show.
     */
    val listeningEmptyReason: ListeningEmptyReason? = null,
)

/**
 * The practice modes the A2 simulation says the app is missing.
 *
 * The simulation is blunt about this: the vocabulary can be reached and
 * the grammar can be read, but PRODUCTION is 0/20 because nothing in the
 * app ever asks the learner to produce Chinese. These four modes are
 * the answer to that finding.
 */
@HiltViewModel
class PracticeViewModel @Inject constructor(
    private val content: ContentRepository,
    private val audioPlayer: AudioPlayer,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PracticeUiState())
    val uiState: StateFlow<PracticeUiState> = _uiState.asStateFlow()

    private var imeIndex: ImeIndex = ImeIndex(emptyMap(), emptyMap(), emptyMap())
    private var wordPool: List<WordEntry> = emptyList()

    /**
     * The words the PRODUCTION exercise draws from: the ones with a
     * Bulgarian gloss.
     *
     * A word without a gloss cannot be produced -- there is nothing to
     * produce -- but it can be heard, so it stays in [wordPool] for
     * the listening exercise. It used to be dropped from the pool
     * altogether, and 69 words with a pronunciation clip were never
     * heard.
     */
    private var produciblePool: List<WordEntry> = emptyList()
    private var sentencePool: List<SentenceEntry> = emptyList()
    // (point title, level, chinese, pinyin, english) for every example
    // that came with a grammar point.
    private var grammarExamples: List<GrammarExample> = emptyList()
    private var usedWords = mutableSetOf<String>()
    private var usedSentences = mutableSetOf<Long>()

    /**
     * The source of the shuffle.
     *
     * It used to be `Random(42)`, a fixed seed. That made every
     * exercise of every learner identical, in the same order, for ever:
     * the learner who failed word #1 met it again in the identical
     * position on the next run, and the app never varied between two
     * people using it. A fixed seed is a fine thing for a test and a
     * terrible thing for a shuffle.
     *
     * The seed is now random for each process, so two learners get two
     * different orders and two runs of the same learner differ. The
     * order within a session is still stable, because the pool is
     * drawn in order from this one generator.
     */
    private val random = Random(Random.nextInt().toLong())

    /**
     * The levels the pool is drawn from.
     *
     * It used to be hardcoded to levels 1 and 2, which left 95 % of the
     * vocabulary in the database but out of reach of every exercise.
     * The level now comes from the navigation.
     */
    var levelSelection: String = LevelSelection.DEFAULT
        private set

    /** Plays the pronunciation of a word. */
    fun playAudio(fileName: String) {
        if (fileName.isNotBlank()) {
            audioPlayer.play("audio/$fileName")
        }
    }

    /** Instant offline lookup for the tap-to-circle meaning balloon. */
    fun lookupCharacter(text: String, index: Int): HanziLookupResult? =
        content.lookupCharacterInText(text, index)

    init {
        viewModelScope.launch { load() }
    }

    /**
     * Point the pool at a set of levels and reload it.
     */
    fun setLevel(selection: String?) {
        val levels = LevelSelection.levelsOf(selection)
        if (levels == LevelSelection.levelsOf(levelSelection)) return
        levelSelection = LevelSelection.argumentFor(levels)
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val loaded = withContext(Dispatchers.IO) {
            content.preloadLookupCache()
            val index = content.imeIndex()
            val levels = LevelSelection.levelsOf(levelSelection)
            val words = content.wordsForLevels(levels)
            // Sentences and grammar examples do not depend on level selection,
            // so reuse them across level changes instead of re-scanning SQLite.
            val sentences = sentencePool.ifEmpty {
                content.sentencesWithBulgarian(limit = SENTENCE_POOL)
            }
            val examples = grammarExamples.ifEmpty {
                parseGrammarExamples(content.grammar())
            }
            Triple(index, words, sentences) to examples
        }
        imeIndex = loaded.first.first
        // The words the exercises can use.
        //
        // A word with no Bulgarian gloss cannot be PRODUCED -- there is
        // nothing to produce -- but it can still be LISTENED to, and
        // 69 words have a pronunciation clip and no gloss. They were
        // dropped from the pool entirely, so the listening exercise
        // never heard them.
        //
        // So the pool keeps every word, and the production exercise
        // picks from the ones that have a gloss. The listening
        // exercise picks from the ones that have a clip.
        wordPool = loaded.first.second
        // The test is the DISPLAYED gloss: a word whose gloss the app
        // shows as empty cannot be produced either -- the exercise
        // would ask for a meaning that is not on the screen.
        produciblePool = loaded.first.second.filter { it.displayMeaning.isNotBlank() }
        sentencePool = loaded.first.third
        grammarExamples = loaded.second
        usedWords = mutableSetOf()
        usedSentences = mutableSetOf()
        _uiState.value = _uiState.value.copy(
            loading = false,
            levelLabel = LevelSelection.labelOf(levelSelection),
            // The reason the listening mode was empty belongs to the
            // old pool. The new level may have audio where the old one
            // had none, and the panel is redrawn below.
            listeningEmptyReason = null,
        )
        // The learner may have switched to another mode while the pool
        // was still loading. Without this, that mode would be left
        // empty: nextWordOrder() and its siblings run against the pool
        // as it was when they were called, and they never run again.
        nextForCurrentMode()
    }

    /**
     * Draw the next exercise for the mode that is showing.
     *
     * The modes all draw from the pool, so the mode has to be redrawn
     * whenever the pool changes -- when the level changes and when the
     * pool finishes loading.
     */
    private fun nextForCurrentMode() {
        when (_uiState.value.mode) {
            PracticeMode.PRODUCTION -> nextProduction()
            PracticeMode.LISTENING -> nextListening()
            PracticeMode.WORD_ORDER -> nextWordOrder()
            PracticeMode.WRITING -> nextWriting()
            PracticeMode.GRAMMAR_QUIZ -> nextGrammarQuiz()
        }
    }

    /**
     * Flatten the grammar points into a list of examples.
     *
     * The examples come from the wiki as JSON inside the grammar table.
     * They are the material for the grammar quiz: the simulation found
     * that the grammar is reached by every student but never tested.
     */
    private fun parseGrammarExamples(
        points: List<bg.hanzi.learn.data.content.GrammarEntry>,
    ): List<GrammarExample> {
        val out = mutableListOf<GrammarExample>()
        for (point in points) {
            if (point.examples.isBlank()) continue
            val parsed = runCatching {
                kotlinx.serialization.json.Json.parseToJsonElement(point.examples).jsonArray
            }.getOrNull() ?: continue
            for (element in parsed) {
                val obj = element.jsonObject
                val zh = obj["zh"]?.jsonPrimitive?.content.orEmpty()
                val pinyin = obj["pinyin"]?.jsonPrimitive?.content.orEmpty()
                val en = obj["en"]?.jsonPrimitive?.content.orEmpty()
                val bg = obj["bg"]?.jsonPrimitive?.content.orEmpty()
                if (zh.isNotBlank() && (bg.isNotBlank() || en.isNotBlank())) {
                    out.add(
                        GrammarExample(
                            // The Bulgarian title of the grammar point.
                            // The quiz shows the point the example
                            // belongs to, so that hint has to be in the
                            // learner's language too.
                            pointTitle = point.titleBg.ifBlank { point.title },
                            level = point.level,
                            zh = zh,
                            pinyin = pinyin,
                            en = en,
                            bg = bg,
                        ),
                    )
                }
            }
        }
        return out
    }

    fun setMode(mode: PracticeMode) {
        _uiState.value = _uiState.value.copy(mode = mode, finished = false)
        when (mode) {
            PracticeMode.PRODUCTION -> nextProduction()
            PracticeMode.LISTENING -> nextListening()
            PracticeMode.WORD_ORDER -> nextWordOrder()
            PracticeMode.WRITING -> nextWriting()
            PracticeMode.GRAMMAR_QUIZ -> nextGrammarQuiz()
        }
    }

    /**
     * The next grammar question.
     *
     * The learner sees a Chinese example and picks its meaning. The
     * distractors are other examples' translations, so they are about the
     * same length and equally plausible -- a distractor that is obviously
     * wrong teaches nothing.
     *
     * The options are the BULGARIAN meanings. The quiz used to ask the
     * learner to match Chinese to English in an app whose whole premise
     * is learning Chinese from Bulgarian. A learner who does not read
     * English was stuck at this screen.
     */
    fun nextGrammarQuiz() {
        // Only the examples that have a Bulgarian meaning can be used
        // for a Bulgarian quiz: mixing Bulgarian and English options
        // would let the learner pick the language instead of the
        // meaning.
        val pool = grammarExamples.filter { it.bg.isNotBlank() }
        if (pool.isEmpty()) {
            _uiState.value = _uiState.value.copy(finished = true, grammarQuiz = null)
            return
        }
        val index = random.nextInt(pool.size)
        val example = pool[index]

        val answerKey = example.bg.trim().lowercase()
        val sameLevel = pool.filterIndexed { i, e ->
            i != index && e.level == example.level && e.bg.trim().lowercase() != answerKey
        }
        val otherLevels = pool.filterIndexed { i, e ->
            i != index && e.level != example.level && e.bg.trim().lowercase() != answerKey
        }
        val candidates = (sameLevel.shuffled(random) + otherLevels.shuffled(random))
            .distinctBy { it.bg.trim().lowercase() }
        val distractors = candidates.take(3).map { it.bg }
        val options = (distractors + example.bg).shuffled(random)

        _uiState.value = _uiState.value.copy(
            grammarQuiz = GrammarQuizExercise(
                pointTitle = example.pointTitle,
                level = example.level,
                exampleZh = example.zh,
                examplePinyin = example.pinyin,
                options = options,
                correctAnswer = example.bg,
            ),
            finished = false,
        )
    }

    /** The learner picked an answer in the grammar quiz. */
    fun onGrammarAnswer(picked: String) {
        val current = _uiState.value.grammarQuiz ?: return
        if (current.answered) return
        val correct = picked == current.correctAnswer
        _uiState.value = _uiState.value.copy(
            grammarQuiz = current.copy(answered = true, correct = correct, pickedOption = picked),
            correctCount = _uiState.value.correctCount + if (correct) 1 else 0,
            totalCount = _uiState.value.totalCount + 1,
        )
    }

    /**
     * The next listening exercise.
     *
     * Only words that HAVE a pronunciation clip can be used, otherwise
     * the exercise would ask the learner to listen to silence. The three
     * distractors are drawn from the same pool, so they are equally
     * likely to be familiar.
     */
    fun nextListening() {
        // The clip has to EXIST, not merely be non-null: the column can
        // hold an empty string for a word that has no clip yet, and
        // such a word would put the learner in front of a button that
        // plays nothing.
        //
        // The two empty cases are told apart. A level with no clips at
        // all -- HSK 7-9 has 5 562 words and no audio -- is a content
        // gap, and the learner is told so. A level whose clips have all
        // been used in this session is simply over, and says so.
        val reason = ListeningPool.emptyReason(wordPool, usedWords)
        if (reason != null) {
            _uiState.value = _uiState.value.copy(
                finished = true,
                listening = null,
                listeningEmptyReason = reason,
            )
            return
        }
        val withAudio = wordPool.filter { !it.audio.isNullOrBlank() }
        val pool = withAudio.filter { it.hanzi !in usedWords }
        val word = pool[random.nextInt(pool.size)]
        usedWords += word.hanzi

        val distractors = withAudio
            .filter { it.hanzi != word.hanzi && it.hanzi !in usedWords }
            .shuffled(random)
            .take(3)
        val options = (distractors + word).shuffled(random)

        _uiState.value = _uiState.value.copy(
            listening = ListeningExercise(word = word, options = options),
            finished = false,
            listeningEmptyReason = null,
        )
    }

    /** The learner picked an option in the listening exercise. */
    fun onListeningAnswer(picked: WordEntry) {
        val current = _uiState.value.listening ?: return
        if (current.answered) return
        val correct = picked.hanzi == current.word.hanzi
        _uiState.value = _uiState.value.copy(
            listening = current.copy(answered = true, correct = correct, pickedHanzi = picked.hanzi),
            correctCount = _uiState.value.correctCount + if (correct) 1 else 0,
            totalCount = _uiState.value.totalCount + 1,
        )
    }

    /** The learner typed pinyin; refresh the candidates. */
    fun onTyped(text: String) {
        val current = _uiState.value.production ?: return
        val candidates = PinyinIme.candidates(
            typed = text,
            syllableToWords = imeIndex.syllableToWords,
            wordToPinyin = imeIndex.wordToPinyin,
            wordToGloss = imeIndex.wordToGloss,
            wordToFreq = imeIndex.wordToFreq,
        )
        _uiState.value = _uiState.value.copy(
            production = current.copy(typed = text, candidates = candidates),
        )
    }

    /**
     * The learner pressed "Провери": judge what they TYPED.
     *
     * The exercise used to be answered by pressing a chip: the chips
     * filled the field labelled "Пиньин" with Chinese characters and
     * the answer was judged on the chip that was pressed. So the
     * learner was asked for the character and never for the pinyin,
     * and the field held something that was not pinyin at all.
     *
     * Now the field holds the pinyin the learner typed, and the
     * answer is judged on it: it is compared with the pinyin of the
     * word, without the tones and without the spaces, because a
     * phone keyboard cannot type a tone mark.
     *
     * The chips are still there -- they are how the learner finds the
     * word at all -- but pressing one FILLS THE FIELD with the pinyin
     * of that word instead of answering, so the learner always
     * answers by typing and the check is always the same.
     */
    fun onProductionSubmit() {
        val current = _uiState.value.production ?: return
        if (current.answered) return
        if (current.typed.isBlank()) return
        val correct = PinyinIme.matchesTyped(current.typed, current.word.pinyinTones)
        _uiState.value = _uiState.value.copy(
            production = current.copy(
                // The right answer is shown with its tones: the
                // learner typed the letters, and the tone is what
                // the field cannot hold.
                typed = current.word.pinyin,
                candidates = emptyList(),
                answered = true,
                correct = correct,
            ),
            correctCount = _uiState.value.correctCount + if (correct) 1 else 0,
            totalCount = _uiState.value.totalCount + 1,
        )
    }

    /**
     * The learner picked a candidate.
     *
     * It fills the field with the PINYIN of that candidate, the way an
     * input method does, and it does not answer: the answer is what
     * the learner typed, and the check is [onProductionSubmit].
     */
    fun onCandidatePicked(candidate: PinyinIme.Candidate) {
        val current = _uiState.value.production ?: return
        if (current.answered) return
        _uiState.value = _uiState.value.copy(
            production = current.copy(
                typed = candidate.pinyin,
                candidates = emptyList(),
            ),
        )
    }

    fun nextProduction() {
        // The words that have a Bulgarian gloss: the production
        // exercise asks the learner to write the meaning, and a word
        // without a meaning to write is not a question.
        val pool = produciblePool.filter { it.hanzi !in usedWords }
        if (pool.isEmpty()) {
            _uiState.value = _uiState.value.copy(finished = true, production = null)
            return
        }
        val word = pool[random.nextInt(pool.size)]
        usedWords += word.hanzi
        _uiState.value = _uiState.value.copy(
            production = ProductionExercise(word = word),
            finished = false,
        )
    }

    /**
     * The learner picked a token for the word-order answer.
     *
     * Tapping a token in the tray appends it to the answer; tapping a
     * token in the answer removes it again. The exercise is SCORED: the
     * simulation named "word order must be scored, not just displayed"
     * as a gap.
     */
    fun onWordOrderPick(token: String) {
        val current = _uiState.value.wordOrder ?: return
        if (current.answered) return
        if (current.picked.count { it == token } >= current.shuffled.count { it == token }) {
            // That token is already used up.
            return
        }
        _uiState.value = _uiState.value.copy(
            wordOrder = current.copy(picked = current.picked + token),
        )
    }

    /** The learner removed a token from the answer. */
    fun onWordOrderRemove(index: Int) {
        val current = _uiState.value.wordOrder ?: return
        if (current.answered) return
        _uiState.value = _uiState.value.copy(
            wordOrder = current.copy(picked = current.picked.filterIndexed { i, _ -> i != index }),
        )
    }

    /** Clears all tokens placed so far in the word-order answer. */
    fun onWordOrderClear() {
        val current = _uiState.value.wordOrder ?: return
        if (current.answered) return
        _uiState.value = _uiState.value.copy(
            wordOrder = current.copy(picked = emptyList()),
        )
    }

    /** The learner submitted the word-order answer. */
    fun onWordOrderSubmit() {
        val current = _uiState.value.wordOrder ?: return
        if (current.answered || current.picked.isEmpty()) return
        val correct = scoreWordOrder(current.picked, current.tokens)
        _uiState.value = _uiState.value.copy(
            wordOrder = current.copy(answered = true, correct = correct),
            correctCount = _uiState.value.correctCount + if (correct) 1 else 0,
            totalCount = _uiState.value.totalCount + 1,
        )
    }

    fun nextWordOrder() {
        val pool = sentencePool.filter { it.id !in usedSentences }
        if (pool.isEmpty()) {
            _uiState.value = _uiState.value.copy(finished = true, wordOrder = null)
            return
        }
        val sentence = pool[random.nextInt(pool.size)]
        usedSentences += sentence.id

        // Split the Chinese sentence into its words. The Tatoeba corpus
        // does not segment, so the sentence is split on the characters
        // that CC-CEDICT knows as words -- a single character is a word
        // too often in Chinese for this to be simple.
        val tokens = segmentForWordOrder(sentence.hanzi)
        val initial = WordOrderExercise(
            sentence = sentence,
            tokens = tokens,
            shuffled = tokens.shuffled(random),
        )
        _uiState.value = _uiState.value.copy(
            wordOrder = initial,
            finished = false,
        )
        viewModelScope.launch {
            val parse = withContext(Dispatchers.IO) {
                content.sentenceParse(sentence.translationBg)
            }
            val cur = _uiState.value.wordOrder
            if (parse != null && cur != null && cur.sentence.id == sentence.id) {
                _uiState.value = _uiState.value.copy(
                    wordOrder = cur.copy(bgParse = parse),
                )
            }
        }
    }

    fun nextWriting() {
        val pool = wordPool.filter {
            it.hanzi.length == 1 && it.hanzi !in usedWords
        }
        if (pool.isEmpty()) {
            _uiState.value = _uiState.value.copy(finished = true, writing = null)
            return
        }
        val word = pool[random.nextInt(pool.size)]
        usedWords += word.hanzi
        viewModelScope.launch {
            val character = withContext(Dispatchers.IO) { content.character(word.hanzi) }
            _uiState.value = _uiState.value.copy(
                writing = WritingExercise(word = word, character = character),
                finished = false,
            )
        }
    }

    /**
     * Split a Chinese sentence into words.
     *
     * The corpus carries no word boundaries. Each CJK character is its own
     * token, which is the safest split: the learner rearranges characters
     * and the answer is the character order. Word-level segmentation would
     * need a dictionary the app does not carry.
     */
}
