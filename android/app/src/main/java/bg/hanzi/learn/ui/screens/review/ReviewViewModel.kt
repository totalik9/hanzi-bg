package bg.hanzi.learn.ui.screens.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bg.hanzi.learn.audio.AudioPlayer
import bg.hanzi.learn.data.content.BgSentenceParse
import bg.hanzi.learn.data.content.ContentRepository
import bg.hanzi.learn.data.content.ExampleEntry
import bg.hanzi.learn.data.content.HanziLookupResult
import bg.hanzi.learn.data.content.LevelSelection
import bg.hanzi.learn.data.content.WordEntry
import bg.hanzi.learn.data.db.DailyStats
import bg.hanzi.learn.data.db.DailyStatsDao
import bg.hanzi.learn.data.db.SrsCardDao
import bg.hanzi.learn.data.db.SrsCardEntity
import bg.hanzi.learn.data.srs.Rating
import bg.hanzi.learn.data.srs.SrsScheduler
import bg.hanzi.learn.data.srs.SrsState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class ReviewUiState(
    val loading: Boolean = true,
    val revealed: Boolean = false,
    val current: WordEntry? = null,
    /** The levels this session is drawn from, for the screen's title. */
    val levelLabel: String = "",
    /**
     * How many cards the learner has been through, and how many the
     * session holds.
     *
     * The session is twenty cards long and the screen said nothing
     * about it: the learner had no idea how far they were, and no
     * idea when the session would end. The number is the card the
     * learner is on, and the total is the size of the deck.
     */
    val position: Int = 0,
    val total: Int = 0,
    /**
     * The example sentence of the word being reviewed.
     *
     * It is set only when the word is one the learner has NOT met
     * yet -- a word the session injects to move them through the
     * level. A word they know does not need a context.
     */
    val example: ExampleEntry? = null,
    /** BulTreeBank grammatical parse of [example.translationBg], if available. */
    val exampleParse: BgSentenceParse? = null,
)

@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val content: ContentRepository,
    private val srsDao: SrsCardDao,
    private val dailyStatsDao: DailyStatsDao,
    private val audioPlayer: AudioPlayer,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewUiState())
    val uiState: StateFlow<ReviewUiState> = _uiState.asStateFlow()

    private var queue: List<WordEntry> = emptyList()
    private var index = 0

    /**
     * How many cards the session holds.
     *
     * The queue is emptied when the session ends, so the size is kept
     * apart from it: the screen shows "3 от 20" while the session
     * runs and "20 от 20" when it is over.
     */
    private var sessionSize = 0

    /**
     * The words the learner has already met, in every level.
     *
     * The words that are NOT in this set are the ones the session
     * injects: the new words the learner has to meet. A word that has
     * an SRS card has been met, whatever level it is on -- and a card
     * that is due for review is always a word the learner knows.
     */
    private var metWords: Set<String> = emptySet()

    /**
     * The characters the learner already knows.
     *
     * They are what says whether an example sentence can be read by
     * this learner: a sentence built of these characters is one they
     * can work the new word out of.
     */
    private var knownCharacters: Set<String> = emptySet()

    /**
     * The levels this session draws from.
     *
     * It used to be the first level in the database, whichever that
     * was, so the learner could never study anything but the easiest
     * 300 words. The level now comes from the navigation.
     */
    var levelSelection: String = LevelSelection.DEFAULT
        private set

    /** Plays the pronunciation clip for a word, if one was bundled. */
    fun playAudio(filename: String) {
        if (filename.isNotBlank()) {
            audioPlayer.play("audio/$filename")
        }
    }

    /** Instant offline lookup for the tap-to-circle meaning balloon. */
    fun lookupCharacter(text: String, index: Int): HanziLookupResult? =
        content.lookupCharacterInText(text, index)

    init {
        loadNext()
    }

    /**
     * Point the session at a set of levels and reload it.
     */
    fun setLevel(selection: String?) {
        val levels = LevelSelection.levelsOf(selection)
        if (levels == LevelSelection.levelsOf(levelSelection)) return
        levelSelection = LevelSelection.argumentFor(levels)
        loadNext()
    }

    fun reveal() {
        _uiState.value = _uiState.value.copy(revealed = true)
    }

    fun grade(rating: Rating) {
        val word = _uiState.value.current ?: return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val existing = srsDao.findById(word.hanzi)?.let { card ->
                SrsState(
                    dueAt = card.dueAt,
                    stability = card.stability,
                    difficulty = card.difficulty,
                    reps = card.reps,
                    lapses = card.lapses,
                    state = card.state,
                    lastReviewAt = card.lastReviewAt,
                )
            }

            val next = SrsScheduler.schedule(existing, rating, now)
            srsDao.upsert(
                SrsCardEntity(
                    itemId = word.hanzi,
                    level = word.hskLevel,
                    dueAt = next.dueAt,
                    stability = next.stability,
                    difficulty = next.difficulty,
                    reps = next.reps,
                    lapses = next.lapses,
                    state = next.state,
                    lastReviewAt = next.lastReviewAt,
                ),
            )

            // The daily statistics. The table existed and nothing ever
            // wrote to it, so the Home screen had nothing to show.
            val isNew = existing == null
            dailyStatsDao.recordReview(
                day = DailyStats.todayKey(now),
                reviews = 1,
                correct = if (rating == Rating.AGAIN) 0 else 1,
                newWords = if (isNew) 1 else 0,
            )

            advance()
        }
    }

    private fun advance() {
        index++
        if (index >= queue.size) {
            queue = emptyList()
            index = 0
            _uiState.value = ReviewUiState(
                loading = false,
                revealed = false,
                current = null,
                levelLabel = LevelSelection.labelOf(levelSelection),
                // The session is over: the counter shows the whole
                // deck, so the learner sees that the session ended
                // rather than that it never started.
                position = sessionSize,
                total = sessionSize,
            )
        } else {
            _uiState.value = ReviewUiState(
                loading = false,
                revealed = false,
                current = queue[index],
                levelLabel = LevelSelection.labelOf(levelSelection),
                position = index + 1,
                total = sessionSize,
            )
            loadExample(queue[index])
        }
    }

    /**
     * The example sentence of a word the learner has not met yet.
     *
     * A new word cannot be guessed from its meaning alone: the learner
     * has never seen it, so the meaning tells them nothing they can
     * use. The sentence is what helps -- it is built of words they know,
     * and the new word sits in the middle of it.
     *
     * A word the learner HAS met gets no example: they know it, and a
     * sentence around it would only be noise.
     *
     * The example is picked by how much of the sentence the learner can
     * already read, so the sentence is as close as possible to the
     * words they know.
     */
    private fun loadExample(word: WordEntry) {
        if (word.hanzi in metWords) {
            _uiState.value = _uiState.value.copy(example = null, exampleParse = null)
            return
        }
        viewModelScope.launch {
            val pair = withContext(Dispatchers.IO) {
                val candidates = content.examplesFor(word.hanzi)
                val picked = ReviewDeck.pickExample(candidates, knownCharacters)
                val parse = picked?.let { content.sentenceParse(it.translationBg) }
                picked to parse
            }
            // The learner may have moved on while the sentence was
            // read: the example belongs to the word that is on the
            // screen now, not to the one that was.
            if (_uiState.value.current?.hanzi == word.hanzi) {
                _uiState.value = _uiState.value.copy(
                    example = pair.first,
                    exampleParse = pair.second,
                )
            }
        }
    }

    private fun loadNext() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val levels = LevelSelection.levelsOf(levelSelection)

            val loaded = withContext(Dispatchers.IO) {
                content.preloadLookupCache()
                val due = srsDao.dueCards(now, ReviewDeck.SESSION_SIZE)
                val dueMap = content.wordsByHanzi(due.map { it.itemId })
                val dueWords = due.mapNotNull { dueMap[it.itemId] }

                val learned = srsDao.learnedItemIds(levels).toSet()
                val allLearned = srsDao.allLearnedItemIds().toSet()
                val known = content.knownCharacters()

                val candidates = ReviewDeck.SESSION_SIZE + learned.size
                val levelWords = content.wordsForLevels(levels, limit = candidates)

                val words = ReviewDeck.session(
                    due = dueWords,
                    levelWords = levelWords,
                    learned = learned,
                )
                Triple(words, allLearned, known)
            }
            val words = loaded.first
            metWords = loaded.second
            knownCharacters = loaded.third
            queue = words
            index = 0
            sessionSize = words.size
            _uiState.value = ReviewUiState(
                loading = false,
                revealed = false,
                current = words.firstOrNull(),
                levelLabel = LevelSelection.labelOf(levelSelection),
                position = if (words.isEmpty()) 0 else 1,
                total = sessionSize,
            )
            words.firstOrNull()?.let { loadExample(it) }
        }
    }
}
