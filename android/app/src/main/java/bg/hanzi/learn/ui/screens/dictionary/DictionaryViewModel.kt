package bg.hanzi.learn.ui.screens.dictionary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bg.hanzi.learn.audio.AudioPlayer
import bg.hanzi.learn.data.content.BgSentenceParse
import bg.hanzi.learn.data.content.CharacterEntry
import bg.hanzi.learn.data.content.ContentRepository
import bg.hanzi.learn.data.content.DictionaryPosFilter
import bg.hanzi.learn.data.content.ExampleEntry
import bg.hanzi.learn.data.content.HanziLookupResult
import bg.hanzi.learn.data.content.WordEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class DictionaryUiState(
    val loading: Boolean = false,
    val results: List<WordEntry> = emptyList(),
    /**
     * When true, only the words whose Bulgarian gloss was written by a
     * person are shown.
     */
    val humanGlossesOnly: Boolean = false,
    /** Active Bulgarian part-of-speech filter. */
    val posFilter: DictionaryPosFilter = DictionaryPosFilter.ALL,
    /** BulTreeBank lemma(s) resolved from an inflected Bulgarian search query. */
    val resolvedLemmas: List<String> = emptyList(),
    /**
     * True when the learner has typed nothing and the list is the
     * browse list rather than the result of a search.
     */
    val browsing: Boolean = true,
    /**
     * True when there are more words to show.
     */
    val hasMore: Boolean = false,
    /** Currently opened word detail sheet, if any. */
    val selectedWord: WordEntry? = null,
    /** Stroke-order character data for [selectedWord]. */
    val selectedCharacters: List<CharacterEntry> = emptyList(),
    /** Example sentences for [selectedWord]. */
    val selectedExamples: List<ExampleEntry> = emptyList(),
    /** BulTreeBank full-sentence parses keyed by example Bulgarian text. */
    val selectedExampleParses: Map<String, BgSentenceParse> = emptyMap(),
)

@OptIn(FlowPreview::class)
@HiltViewModel
class DictionaryViewModel @Inject constructor(
    private val content: ContentRepository,
    private val audioPlayer: AudioPlayer,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DictionaryUiState())
    val uiState: StateFlow<DictionaryUiState> = _uiState.asStateFlow()

    private val queries = MutableStateFlow("")
    private var humanGlossesOnly = false
    private var posFilter = DictionaryPosFilter.ALL
    private var pageSize = PAGE_SIZE

    init {
        queries
            .debounce(250)
            .distinctUntilChanged()
            .onEach { q -> runSearch(q) }
            .launchIn(viewModelScope)
        viewModelScope.launch { runSearch("") }
    }

    fun search(query: String) {
        pageSize = PAGE_SIZE
        queries.value = query
    }

    fun setHumanGlossesOnly(enabled: Boolean) {
        humanGlossesOnly = enabled
        val q = queries.value
        viewModelScope.launch { runSearch(q) }
    }

    fun setPosFilter(filter: DictionaryPosFilter) {
        if (posFilter == filter) return
        posFilter = filter
        pageSize = PAGE_SIZE
        val q = queries.value
        viewModelScope.launch { runSearch(q) }
    }

    fun loadMore() {
        pageSize += PAGE_SIZE
        val q = queries.value
        viewModelScope.launch { runSearch(q) }
    }

    fun selectWord(word: WordEntry?) {
        if (word == null) {
            _uiState.value = _uiState.value.copy(
                selectedWord = null,
                selectedCharacters = emptyList(),
                selectedExamples = emptyList(),
                selectedExampleParses = emptyMap(),
            )
            return
        }
        _uiState.value = _uiState.value.copy(
            selectedWord = word,
            selectedCharacters = emptyList(),
            selectedExamples = emptyList(),
            selectedExampleParses = emptyMap(),
        )
        viewModelScope.launch {
            val detail = withContext(Dispatchers.IO) {
                content.preloadLookupCache()
                val chars = word.hanzi
                    .map { it.toString() }
                    .distinct()
                    .mapNotNull { ch -> content.character(ch) }
                val examples = content.examplesFor(word.hanzi)
                val parses = content.sentenceParsesFor(examples.map { it.translationBg })
                Triple(chars, examples, parses)
            }
            if (_uiState.value.selectedWord?.hanzi == word.hanzi) {
                _uiState.value = _uiState.value.copy(
                    selectedCharacters = detail.first,
                    selectedExamples = detail.second,
                    selectedExampleParses = detail.third,
                )
            }
        }
    }

    fun playAudio(audio: String?) {
        if (audio.isNullOrBlank()) return
        audioPlayer.play("audio/$audio")
    }

    fun playAudioFile(file: String?) {
        if (file.isNullOrBlank()) return
        audioPlayer.play(file)
    }

    fun lookupCharacter(text: String, index: Int): HanziLookupResult? =
        content.lookupCharacterInText(text, index)

    private suspend fun runSearch(query: String) {
        if (query.isBlank()) {
            val words = withContext(Dispatchers.IO) {
                content.browseWords(
                    limit = pageSize + 1,
                    humanGlossesOnly = humanGlossesOnly,
                    posFilter = posFilter,
                )
            }
            val more = words.size > pageSize
            _uiState.value = _uiState.value.copy(
                loading = false,
                results = words.take(pageSize),
                humanGlossesOnly = humanGlossesOnly,
                posFilter = posFilter,
                resolvedLemmas = emptyList(),
                browsing = true,
                hasMore = more,
            )
            return
        }
        _uiState.value = _uiState.value.copy(loading = true)
        val searchResult = withContext(Dispatchers.IO) {
            content.searchWithLemmaInfo(
                query = query,
                limit = pageSize + 1,
                humanGlossesOnly = humanGlossesOnly,
                posFilter = posFilter,
            )
        }
        val results = searchResult.words
        val more = results.size > pageSize
        _uiState.value = _uiState.value.copy(
            loading = false,
            results = results.take(pageSize),
            humanGlossesOnly = humanGlossesOnly,
            posFilter = posFilter,
            resolvedLemmas = searchResult.resolvedLemmas,
            browsing = false,
            hasMore = more,
        )
    }

    private companion object {
        const val PAGE_SIZE = 50
    }
}
