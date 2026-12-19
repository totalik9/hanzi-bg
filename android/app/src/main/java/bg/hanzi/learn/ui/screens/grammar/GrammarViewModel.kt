package bg.hanzi.learn.ui.screens.grammar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bg.hanzi.learn.audio.AudioPlayer
import bg.hanzi.learn.data.content.BgSentenceParse
import bg.hanzi.learn.data.content.ContentRepository
import bg.hanzi.learn.data.content.GrammarEntry
import bg.hanzi.learn.data.content.HanziLookupResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject

data class GrammarPointExample(
    val zh: String,
    val pinyin: String,
    val bg: String,
    val en: String,
    val parse: BgSentenceParse? = null,
)

data class GrammarUiState(
    val loading: Boolean = true,
    val entries: List<GrammarEntry> = emptyList(),
    val selectedEntry: GrammarEntry? = null,
    val selectedExamples: List<GrammarPointExample> = emptyList(),
)

@HiltViewModel
class GrammarViewModel @Inject constructor(
    private val content: ContentRepository,
    private val audioPlayer: AudioPlayer,
) : ViewModel() {

    private val _uiState = MutableStateFlow(GrammarUiState())
    val uiState: StateFlow<GrammarUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val entries = withContext(Dispatchers.IO) { content.grammar() }
            _uiState.value = GrammarUiState(loading = false, entries = entries)
        }
    }

    fun selectEntry(entry: GrammarEntry?) {
        if (entry == null) {
            _uiState.value = _uiState.value.copy(
                selectedEntry = null,
                selectedExamples = emptyList(),
            )
            return
        }
        _uiState.value = _uiState.value.copy(
            selectedEntry = entry,
            selectedExamples = emptyList(),
        )
        viewModelScope.launch {
            val examples = withContext(Dispatchers.IO) {
                content.preloadLookupCache()
                val raw = parseExamplesJson(entry.examples)
                val parses = content.sentenceParsesFor(raw.map { it.bg })
                raw.map { ex ->
                    ex.copy(parse = parses[ex.bg.trim()])
                }
            }
            if (_uiState.value.selectedEntry?.id == entry.id) {
                _uiState.value = _uiState.value.copy(selectedExamples = examples)
            }
        }
    }

    fun lookupCharacter(text: String, index: Int): HanziLookupResult? =
        content.lookupCharacterInText(text, index)

    fun playAudioFile(file: String?) {
        if (!file.isNullOrBlank()) {
            audioPlayer.play(file)
        }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parseExamplesJson(raw: String): List<GrammarPointExample> {
            if (raw.isBlank()) return emptyList()
            val arr = runCatching { json.parseToJsonElement(raw).jsonArray }.getOrNull()
                ?: return emptyList()
            return arr.mapNotNull { elem ->
                val obj = runCatching { elem.jsonObject }.getOrNull() ?: return@mapNotNull null
                val zh = obj["zh"]?.jsonPrimitive?.content.orEmpty().trim()
                if (zh.isBlank()) return@mapNotNull null
                GrammarPointExample(
                    zh = zh,
                    pinyin = obj["pinyin"]?.jsonPrimitive?.content.orEmpty().trim(),
                    bg = obj["bg"]?.jsonPrimitive?.content.orEmpty().trim(),
                    en = obj["en"]?.jsonPrimitive?.content.orEmpty().trim(),
                )
            }
        }
    }
}
