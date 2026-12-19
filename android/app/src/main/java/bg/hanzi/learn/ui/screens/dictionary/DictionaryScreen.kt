package bg.hanzi.learn.ui.screens.dictionary

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.hanzi.learn.R
import bg.hanzi.learn.data.content.BgSentenceParse
import bg.hanzi.learn.data.content.CharacterEntry
import bg.hanzi.learn.data.content.DictionaryPosFilter
import bg.hanzi.learn.data.content.ExampleEntry
import bg.hanzi.learn.data.content.HanziLookupResult
import bg.hanzi.learn.data.content.WordEntry
import bg.hanzi.learn.ui.components.BgSentenceBreakdown
import bg.hanzi.learn.ui.components.InteractiveHanziText
import bg.hanzi.learn.ui.screens.practice.StrokeOrderView
import bg.hanzi.learn.ui.theme.HanziDimens
import bg.hanzi.learn.ui.theme.HanziTheme
import bg.hanzi.learn.ui.theme.LangType

@Composable
fun DictionaryScreen(
    viewModel: DictionaryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    // If a word is opened, show its dedicated detail view with explicit Back + BackHandler.
    val selected = state.selectedWord
    if (selected != null) {
        BackHandler { viewModel.selectWord(null) }
        WordDetailView(
            word = selected,
            characters = state.selectedCharacters,
            examples = state.selectedExamples,
            exampleParses = state.selectedExampleParses,
            onPlayAudio = { viewModel.playAudio(selected.audio) },
            onPlayAudioFile = viewModel::playAudioFile,
            onLookup = viewModel::lookupCharacter,
            onBack = { viewModel.selectWord(null) },
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                viewModel.search(it)
            },
            label = { Text(stringResource(R.string.dict_search_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            query = ""
                            viewModel.search("")
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = stringResource(R.string.dict_clear_search),
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(HanziDimens.ButtonCorner),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(DictionaryPosFilter.entries) { filter ->
                FilterChip(
                    selected = state.posFilter == filter,
                    onClick = { viewModel.setPosFilter(filter) },
                    label = { Text(filter.labelBg) },
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = HanziDimens.MinTouchTarget)
                .clickable { viewModel.setHumanGlossesOnly(!state.humanGlossesOnly) }
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.dict_human_only),
                style = MaterialTheme.typography.bodyMedium,
            )
            Switch(
                checked = state.humanGlossesOnly,
                onCheckedChange = { viewModel.setHumanGlossesOnly(it) },
            )
        }

        if (state.resolvedLemmas.isNotEmpty() && !state.browsing) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(
                        R.string.dict_lemma_search_hint,
                        state.resolvedLemmas.joinToString(", "),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        if (query.isNotBlank() && state.results.isEmpty() && !state.loading) {
            Text(
                text = stringResource(R.string.dict_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.browsing) {
                item {
                    Text(
                        text = stringResource(R.string.dict_browse_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
            }
            items(state.results, key = { it.hanzi }) { word ->
                WordRow(
                    word = word,
                    onClick = { viewModel.selectWord(word) },
                )
            }
            if (state.hasMore) {
                item {
                    FilledTonalButton(
                        onClick = viewModel::loadMore,
                        shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HanziDimens.SecondaryButtonHeight),
                    ) {
                        Text(stringResource(R.string.dict_load_more))
                    }
                }
            }
        }
    }
}

@Composable
private fun WordRow(
    word: WordEntry,
    onClick: () -> Unit,
) {
    val semantic = HanziTheme.semanticColors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = word.hanzi,
                        style = LangType.scaled(
                            MaterialTheme.typography.headlineSmall,
                            LangType.Kind.TARGET,
                        ),
                    )
                    if (word.pinyin.isNotBlank()) {
                        Text(
                            text = word.pinyin,
                            style = LangType.scaled(
                                MaterialTheme.typography.bodyLarge,
                                LangType.Kind.TRANSLITERATION,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                }
                if (word.glossBg.isNotBlank()) {
                    Text(
                        text = word.displayGlossBg,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    if (word.displayHasMachineGloss) {
                        Text(
                            text = stringResource(R.string.gloss_machine_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.warning,
                        )
                    }
                }
                if (word.glossEn.isNotBlank()) {
                    Text(
                        text = word.displayGlossEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                val meta = listOfNotNull(
                    word.displayPosBg.takeIf { it.isNotBlank() },
                    word.hskLevel.takeIf { it.isNotBlank() }?.let { "HSK $it" },
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordDetailView(
    word: WordEntry,
    characters: List<CharacterEntry>,
    examples: List<ExampleEntry>,
    exampleParses: Map<String, BgSentenceParse>,
    onPlayAudio: () -> Unit,
    onPlayAudioFile: (String?) -> Unit,
    onLookup: (String, Int) -> HanziLookupResult?,
    onBack: () -> Unit,
) {
    val semantic = HanziTheme.semanticColors
    Column(modifier = Modifier.fillMaxSize()) {
        // Explicit back strip so the user can always return cleanly to the list.
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = HanziDimens.MinTouchTarget)
                        .clickable(onClick = onBack)
                        .testTag("dict_detail_back")
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.nav_back),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.nav_back),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                HorizontalDivider(color = semantic.cardBorder)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = word.hanzi,
                        style = LangType.target(
                            MaterialTheme.typography.displayLarge,
                            word.hanzi.length,
                        ),
                        textAlign = TextAlign.Center,
                    )
                    if (word.pinyin.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = word.pinyin,
                            style = LangType.scaled(
                                MaterialTheme.typography.headlineSmall,
                                LangType.Kind.TRANSLITERATION,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    val badges = listOfNotNull(
                        word.hskLevel.takeIf { it.isNotBlank() }?.let { "HSK $it" },
                        word.displayPosBg.takeIf { it.isNotBlank() },
                        word.bgMorph.takeIf { it.isNotBlank() },
                    )
                    if (badges.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            badges.forEach { badge ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                    if (!word.audio.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = onPlayAudio,
                            shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                            modifier = Modifier.height(HanziDimens.SecondaryButtonHeight),
                        ) {
                            Text("🔊  " + stringResource(R.string.card_play_audio))
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(HanziDimens.CardCorner),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (word.glossBg.isNotBlank()) {
                        Text(
                            text = word.displayGlossBg,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        if (word.bgLemma.isNotBlank() &&
                            word.bgLemma.lowercase() != word.displayGlossBg.trim().lowercase()
                        ) {
                            Text(
                                text = stringResource(R.string.dict_word_lemma_label, word.bgLemma),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (word.displayHasMachineGloss) {
                            Text(
                                text = stringResource(R.string.gloss_machine_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.warning,
                            )
                        }
                        if (word.glossBg != word.displayGlossBg) {
                            Text(
                                text = stringResource(R.string.dict_full_gloss_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                            Text(
                                text = word.glossBg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (word.glossEn.isNotBlank()) {
                        HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = word.glossEn,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (examples.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(HanziDimens.CardCorner),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.dict_examples_label),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        examples.forEachIndexed { idx, ex ->
                            if (idx > 0) {
                                HorizontalDivider(color = semantic.cardBorder)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                InteractiveHanziText(
                                    text = ex.sentence,
                                    style = LangType.scaled(
                                        MaterialTheme.typography.titleLarge,
                                        LangType.Kind.TARGET,
                                    ),
                                    horizontalArrangement = Arrangement.Start,
                                    onLookup = onLookup,
                                    onPlayAudio = onPlayAudioFile,
                                )
                                if (ex.pinyin.isNotBlank()) {
                                    Text(
                                        text = ex.pinyin,
                                        style = LangType.scaled(
                                            MaterialTheme.typography.bodyMedium,
                                            LangType.Kind.TRANSLITERATION,
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                if (ex.translationBg.isNotBlank()) {
                                    Text(
                                        text = ex.translationBg,
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                    val parse = exampleParses[ex.translationBg.trim()]
                                    if (parse != null) {
                                        BgSentenceBreakdown(parse = parse)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (characters.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(HanziDimens.CardCorner),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.dict_stroke_order_label),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(characters, key = { it.char }) { entry ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    StrokeOrderView(
                                        character = entry,
                                        strokes = entry.strokes,
                                        modifier = Modifier.size(136.dp),
                                    )
                                    Text(
                                        text = "${entry.char} · ${entry.strokes}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
