package bg.hanzi.learn.ui.screens.dictionary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bg.hanzi.learn.audio.AudioPlayer
import bg.hanzi.learn.data.content.CharacterEntry
import bg.hanzi.learn.data.content.ContentRepository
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
            )
            return
        }
        _uiState.value = _uiState.value.copy(
            selectedWord = word,
            selectedCharacters = emptyList(),
        )
        viewModelScope.launch {
            val chars = withContext(Dispatchers.IO) {
                word.hanzi
                    .map { it.toString() }
                    .distinct()
                    .mapNotNull { ch -> content.character(ch) }
            }
            if (_uiState.value.selectedWord?.hanzi == word.hanzi) {
                _uiState.value = _uiState.value.copy(selectedCharacters = chars)
            }
        }
    }

    fun playAudio(audio: String?) {
        if (audio.isNullOrBlank()) return
        audioPlayer.play("audio/$audio")
    }

    private suspend fun runSearch(query: String) {
        if (query.isBlank()) {
            val words = withContext(Dispatchers.IO) {
                content.browseWords(
                    limit = pageSize + 1,
                    humanGlossesOnly = humanGlossesOnly,
                )
            }
            val more = words.size > pageSize
            _uiState.value = _uiState.value.copy(
                loading = false,
                results = words.take(pageSize),
                humanGlossesOnly = humanGlossesOnly,
                browsing = true,
                hasMore = more,
            )
            return
        }
        _uiState.value = _uiState.value.copy(loading = true)
        val results = withContext(Dispatchers.IO) {
            content.search(
                query = query,
                limit = pageSize + 1,
                humanGlossesOnly = humanGlossesOnly,
            )
        }
        val more = results.size > pageSize
        _uiState.value = _uiState.value.copy(
            loading = false,
            results = results.take(pageSize),
            humanGlossesOnly = humanGlossesOnly,
            browsing = false,
            hasMore = more,
        )
    }

    private companion object {
        const val PAGE_SIZE = 50
    }
}
