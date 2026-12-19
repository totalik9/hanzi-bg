package bg.hanzi.learn.ui.screens.grammar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.hanzi.learn.R
import bg.hanzi.learn.data.content.BulgarianMorphology
import bg.hanzi.learn.data.content.GrammarEntry
import bg.hanzi.learn.data.content.HanziLookupResult
import bg.hanzi.learn.ui.components.BgSentenceBreakdown
import bg.hanzi.learn.ui.components.InteractiveHanziText
import bg.hanzi.learn.ui.theme.HanziDimens
import bg.hanzi.learn.ui.theme.HanziTheme
import bg.hanzi.learn.ui.theme.LangType

@Composable
fun GrammarScreen(
    viewModel: GrammarViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedLevel by remember { mutableStateOf<String?>(null) }

    if (state.loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val opened = state.selectedEntry
    if (opened != null) {
        BackHandler { viewModel.selectEntry(null) }
        GrammarDetailView(
            entry = opened,
            examples = state.selectedExamples,
            onLookup = viewModel::lookupCharacter,
            onPlayAudio = viewModel::playAudioFile,
            onBack = { viewModel.selectEntry(null) },
        )
        return
    }

    if (state.entries.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.grammar_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp),
            )
        }
        return
    }

    val levels = remember(state.entries) {
        state.entries.map { it.level }.filter { it.isNotBlank() }.distinct()
    }
    val visibleEntries = remember(state.entries, selectedLevel) {
        if (selectedLevel == null) state.entries else state.entries.filter { it.level == selectedLevel }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (levels.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(
                        selected = selectedLevel == null,
                        onClick = { selectedLevel = null },
                        label = { Text(stringResource(R.string.grammar_all_levels)) },
                    )
                }
                items(levels) { level ->
                    FilterChip(
                        selected = selectedLevel == level,
                        onClick = { selectedLevel = if (selectedLevel == level) null else level },
                        label = { Text(level) },
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(visibleEntries, key = { it.id }) { entry ->
                GrammarCard(
                    entry = entry,
                    onClick = { viewModel.selectEntry(entry) },
                )
            }

            item {
                Text(
                    text = stringResource(R.string.grammar_attribution),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun GrammarCard(
    entry: GrammarEntry,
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
                Text(
                    text = entry.titleBg.ifBlank { entry.title },
                    style = MaterialTheme.typography.titleMedium,
                )
                val meta = listOfNotNull(
                    entry.level.takeIf { it.isNotBlank() },
                    BulgarianMorphology.grammarCategoryBg(entry.category).takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                val summary = entry.summaryBg.ifBlank { entry.summary }
                if (summary.isNotBlank()) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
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

@Composable
private fun GrammarDetailView(
    entry: GrammarEntry,
    examples: List<GrammarPointExample>,
    onLookup: (String, Int) -> HanziLookupResult?,
    onPlayAudio: (String?) -> Unit,
    onBack: () -> Unit,
) {
    val semantic = HanziTheme.semanticColors
    Column(modifier = Modifier.fillMaxSize()) {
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
                        .testTag("grammar_detail_back")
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
                        text = stringResource(R.string.grammar_back_to_list),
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = entry.titleBg.ifBlank { entry.title },
                style = MaterialTheme.typography.headlineSmall,
            )
            val meta = listOfNotNull(
                entry.level.takeIf { it.isNotBlank() },
                BulgarianMorphology.grammarCategoryBg(entry.category).takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (meta.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (entry.summaryBg.isNotBlank() || entry.summary.isNotBlank()) {
                        Text(
                            text = entry.summaryBg.ifBlank { entry.summary },
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    if (entry.summaryBg.isNotBlank() && entry.summary.isNotBlank()) {
                        Text(
                            text = entry.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (entry.body.isNotBlank()) {
                        HorizontalDivider(color = semantic.cardBorder)
                        Text(
                            text = entry.body,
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
                            text = stringResource(R.string.grammar_examples_label),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        examples.forEachIndexed { idx, ex ->
                            if (idx > 0) {
                                HorizontalDivider(color = semantic.cardBorder)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                InteractiveHanziText(
                                    text = ex.zh,
                                    style = LangType.scaled(
                                        MaterialTheme.typography.titleLarge,
                                        LangType.Kind.TARGET,
                                    ),
                                    horizontalArrangement = Arrangement.Start,
                                    onLookup = onLookup,
                                    onPlayAudio = onPlayAudio,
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
                                val translation = ex.bg.ifBlank { ex.en }
                                if (translation.isNotBlank()) {
                                    Text(
                                        text = translation,
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                }
                                if (ex.parse != null) {
                                    BgSentenceBreakdown(parse = ex.parse)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.grammar_attribution),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
