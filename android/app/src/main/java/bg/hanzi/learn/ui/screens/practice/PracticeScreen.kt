package bg.hanzi.learn.ui.screens.practice

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.hanzi.learn.R
import bg.hanzi.learn.ui.components.BgSentenceBreakdown
import bg.hanzi.learn.ui.components.InteractiveHanziText
import bg.hanzi.learn.ui.theme.HanziDimens
import bg.hanzi.learn.ui.theme.HanziTheme
import bg.hanzi.learn.ui.theme.LangType

@Composable
fun PracticeScreen(
    level: String? = null,
    viewModel: PracticeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var helpOpen by remember { mutableStateOf(false) }

    LaunchedEffect(level) {
        viewModel.setLevel(level)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp),
    ) {
        // Compact header strip: HSK level pill + Help toggle.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (state.levelLabel.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = stringResource(R.string.practice_level, state.levelLabel),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }
            TextButton(
                onClick = { helpOpen = !helpOpen },
                modifier = Modifier.testTag("mode_help_${state.mode.name}"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.practice_mode_help_button))
            }
        }

        // Scrollable horizontal mode strip (keeps the active exercise above the fold
        // and supports performScrollToNode in PracticeModesTest).
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mode_selector"),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(PracticeMode.entries) { mode ->
                val selected = mode == state.mode
                FilterChip(
                    selected = selected,
                    onClick = {
                        viewModel.setMode(mode)
                        helpOpen = false
                    },
                    label = {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("mode_${mode.name}"),
                )
            }
        }

        AnimatedVisibility(visible = helpOpen) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, HanziTheme.semanticColors.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = state.mode.description,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = state.mode.help,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        when (state.mode) {
            PracticeMode.PRODUCTION -> ProductionPanel(state, viewModel)
            PracticeMode.LISTENING -> ListeningPanel(state, viewModel)
            PracticeMode.WORD_ORDER -> WordOrderPanel(state, viewModel)
            PracticeMode.WRITING -> WritingPanel(state, viewModel)
            PracticeMode.GRAMMAR_QUIZ -> GrammarQuizPanel(state, viewModel)
        }
    }
}

@Composable
private fun ProductionPanel(state: PracticeUiState, viewModel: PracticeViewModel) {
    val exercise = state.production
    val semantic = HanziTheme.semanticColors
    if (exercise == null) {
        Text(
            text = "Няма повече думи за упражнение.",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(20.dp),
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(HanziDimens.CardCorner),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(HanziDimens.CardPadding)) {
                Text(
                    text = "Произнеси думата:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = exercise.word.displayMeaning,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(top = 6.dp),
                )
                if (exercise.word.displayHasMachineGloss) {
                    Text(
                        text = stringResource(R.string.gloss_machine_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.warning,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                val meta = listOfNotNull(
                    exercise.word.hskLevel.takeIf { it.isNotBlank() }?.let { "HSK $it" },
                    exercise.word.displayPosBg.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }

        if (exercise.answered) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (exercise.correct) semantic.successContainer else MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (exercise.correct) {
                            "Правилно!"
                        } else {
                            "Неправилно. Отговорът е ${exercise.word.hanzi}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (exercise.correct) {
                            semantic.onSuccessContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                    )
                    Text(
                        text = "Правилен отговор: ${exercise.word.hanzi} (${exercise.word.pinyin})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (exercise.correct) {
                            semantic.onSuccessContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = viewModel::nextProduction,
                        shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (exercise.correct) semantic.success else MaterialTheme.colorScheme.error,
                            contentColor = if (exercise.correct) semantic.onSuccess else MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HanziDimens.PrimaryButtonHeight),
                    ) {
                        Text("Следваща дума", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        OutlinedTextField(
            value = exercise.typed,
            onValueChange = viewModel::onTyped,
            label = { Text("Пиньин") },
            singleLine = true,
            enabled = !exercise.answered,
            shape = RoundedCornerShape(HanziDimens.ButtonCorner),
            trailingIcon = {
                if (exercise.typed.isNotEmpty() && !exercise.answered) {
                    IconButton(onClick = { viewModel.onTyped("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.dict_clear_search))
                    }
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth(),
        )

        if (exercise.candidates.isNotEmpty()) {
            Text("Възможни думи:", style = MaterialTheme.typography.labelMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(exercise.candidates) { candidate ->
                    AssistChip(
                        onClick = { viewModel.onCandidatePicked(candidate) },
                        shape = RoundedCornerShape(14.dp),
                        label = {
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Text(
                                    text = candidate.hanzi,
                                    style = LangType.scaled(
                                        MaterialTheme.typography.titleMedium,
                                        LangType.Kind.TARGET,
                                    ),
                                )
                                Text(
                                    text = candidate.gloss,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                )
                            }
                        },
                    )
                }
            }
        }

        if (!exercise.answered) {
            Button(
                onClick = viewModel::onProductionSubmit,
                enabled = exercise.typed.isNotBlank(),
                shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HanziDimens.PrimaryButtonHeight),
            ) {
                Text("Провери", style = MaterialTheme.typography.labelLarge)
            }
        }

        Text(
            text = if (state.totalCount > 0) {
                stringResource(
                    R.string.practice_score,
                    state.correctCount,
                    state.totalCount,
                )
            } else {
                stringResource(R.string.practice_score_empty)
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ListeningPanel(state: PracticeUiState, viewModel: PracticeViewModel) {
    val exercise = state.listening
    val semantic = HanziTheme.semanticColors
    if (exercise == null) {
        Text(
            text = when (state.listeningEmptyReason) {
                ListeningEmptyReason.NO_AUDIO ->
                    stringResource(R.string.practice_listening_no_audio)
                ListeningEmptyReason.EXHAUSTED ->
                    stringResource(R.string.practice_listening_exhausted)
                null -> stringResource(R.string.practice_listening_no_audio)
            },
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(20.dp),
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(HanziDimens.CardCorner),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Чуй думата и избери правилната:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(14.dp))
                FilledTonalButton(
                    onClick = { viewModel.playAudio(exercise.word.audio.orEmpty()) },
                    shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier.height(HanziDimens.PrimaryButtonHeight),
                ) {
                    Text(
                        text = "🔊  " + stringResource(R.string.card_play_audio),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        if (exercise.answered) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (exercise.correct) semantic.successContainer else MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (exercise.correct) {
                            "Правилно!"
                        } else {
                            "Правилният отговор е ${exercise.word.hanzi} (${exercise.word.pinyin})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (exercise.correct) {
                            semantic.onSuccessContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = viewModel::nextListening,
                        shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (exercise.correct) semantic.success else MaterialTheme.colorScheme.error,
                            contentColor = if (exercise.correct) semantic.onSuccess else MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HanziDimens.PrimaryButtonHeight),
                    ) {
                        Text("Следваща дума", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Entire card is directly clickable — no tiny secondary button required.
        exercise.options.forEach { option ->
            val isRight = option.hanzi == exercise.word.hanzi
            val isWrongPicked = exercise.answered && !isRight && option.hanzi == exercise.pickedHanzi
            val showRight = exercise.answered && isRight

            val bg = when {
                showRight -> semantic.successContainer
                isWrongPicked -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surface
            }
            val border = when {
                showRight -> semantic.success
                isWrongPicked -> MaterialTheme.colorScheme.error
                else -> semantic.cardBorder
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = bg,
                border = BorderStroke(if (showRight || isWrongPicked) 2.dp else 1.5.dp, border),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = !exercise.answered) {
                        viewModel.onListeningAnswer(option)
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = option.hanzi,
                        style = LangType.scaled(
                            MaterialTheme.typography.headlineSmall,
                            LangType.Kind.TARGET,
                        ),
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = option.pinyin,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (showRight) {
                        Spacer(Modifier.width(10.dp))
                        Icon(Icons.Filled.Check, contentDescription = null, tint = semantic.success)
                    } else if (isWrongPicked) {
                        Spacer(Modifier.width(10.dp))
                        Icon(Icons.Filled.Close, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (!exercise.answered) {
            OutlinedButton(
                onClick = viewModel::nextListening,
                shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HanziDimens.SecondaryButtonHeight),
            ) {
                Text("Следваща дума")
            }
        }
    }
}

@Composable
private fun GrammarQuizPanel(state: PracticeUiState, viewModel: PracticeViewModel) {
    val exercise = state.grammarQuiz
    val semantic = HanziTheme.semanticColors
    if (exercise == null) {
        Text("Няма примери за тест.", modifier = Modifier.padding(20.dp))
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = exercise.pointTitle,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (exercise.level.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = exercise.level,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(HanziDimens.CardCorner),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(HanziDimens.CardPadding)) {
                InteractiveHanziText(
                    text = exercise.exampleZh,
                    style = LangType.target(
                        MaterialTheme.typography.headlineSmall,
                        exercise.exampleZh.length,
                    ),
                    horizontalArrangement = Arrangement.Start,
                    onLookup = viewModel::lookupCharacter,
                    onPlayAudio = viewModel::playAudio,
                )
                if (exercise.examplePinyin.isNotBlank()) {
                    Text(
                        text = exercise.examplePinyin,
                        style = LangType.scaled(
                            MaterialTheme.typography.bodyLarge,
                            LangType.Kind.TRANSLITERATION,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }

        if (exercise.answered) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (exercise.correct) semantic.successContainer else MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (exercise.correct) {
                            "Правилно!"
                        } else {
                            "Правилният отговор е: ${exercise.correctAnswer}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (exercise.correct) {
                            semantic.onSuccessContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = viewModel::nextGrammarQuiz,
                        shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (exercise.correct) semantic.success else MaterialTheme.colorScheme.error,
                            contentColor = if (exercise.correct) semantic.onSuccess else MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HanziDimens.PrimaryButtonHeight),
                    ) {
                        Text("Следващ въпрос", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        Text("Какво означава?", style = MaterialTheme.typography.titleSmall)

        exercise.options.forEach { option ->
            val isRight = option == exercise.correctAnswer
            val showRight = exercise.answered && isRight
            val isWrongPicked = exercise.answered && !isRight && option == exercise.pickedOption

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = when {
                    showRight -> semantic.successContainer
                    isWrongPicked -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    width = if (showRight || isWrongPicked) 2.dp else 1.5.dp,
                    color = when {
                        showRight -> semantic.success
                        isWrongPicked -> MaterialTheme.colorScheme.error
                        else -> semantic.cardBorder
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = HanziDimens.OptionMinHeight)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = !exercise.answered) {
                        viewModel.onGrammarAnswer(option)
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    if (showRight) {
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Filled.Check, contentDescription = null, tint = semantic.success)
                    } else if (isWrongPicked) {
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Filled.Close, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordOrderPanel(state: PracticeUiState, viewModel: PracticeViewModel) {
    val exercise = state.wordOrder
    val semantic = HanziTheme.semanticColors
    if (exercise == null) {
        Text("Няма повече изречения.", modifier = Modifier.padding(20.dp))
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(HanziDimens.CardCorner),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(HanziDimens.CardPadding)) {
                Text(
                    text = "Подреди правилно:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = exercise.sentence.translationBg,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 6.dp),
                )
                val bgParse = exercise.bgParse
                if (bgParse != null) {
                    BgSentenceBreakdown(
                        parse = bgParse,
                        toggleLabel = stringResource(R.string.bg_parse_hint_toggle),
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }

        // Answer assembly zone with Clear button.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Твоят отговор:", style = MaterialTheme.typography.titleSmall)
            if (exercise.picked.isNotEmpty() && !exercise.answered) {
                TextButton(onClick = viewModel::onWordOrderClear) {
                    Text(stringResource(R.string.lesson_trace_clear))
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp),
        ) {
            if (exercise.picked.isEmpty()) {
                Text(
                    text = "Натисни токените долу в правилния ред.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                FlowRow(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    exercise.picked.forEachIndexed { index, token ->
                        val isWrong = exercise.answered && token != exercise.tokens.getOrNull(index)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                isWrong -> MaterialTheme.colorScheme.errorContainer
                                exercise.answered -> semantic.successContainer
                                else -> MaterialTheme.colorScheme.primaryContainer
                            },
                            border = BorderStroke(
                                width = 1.5.dp,
                                color = when {
                                    isWrong -> MaterialTheme.colorScheme.error
                                    exercise.answered -> semantic.success
                                    else -> MaterialTheme.colorScheme.primary
                                },
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !exercise.answered) {
                                    viewModel.onWordOrderRemove(index)
                                },
                        ) {
                            Text(
                                text = token,
                                style = LangType.scaled(
                                    MaterialTheme.typography.titleMedium,
                                    LangType.Kind.TARGET,
                                ),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }
        }

        // Duolingo-style wrapping FlowRow token bank.
        Text("Токени:", style = MaterialTheme.typography.titleSmall)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            exercise.shuffled.forEach { token ->
                val used = exercise.picked.count { it == token } >=
                    exercise.shuffled.count { it == token }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (used) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        width = 1.5.dp,
                        color = if (used) semantic.cardBorder else MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !used && !exercise.answered) {
                            viewModel.onWordOrderPick(token)
                        },
                ) {
                    Text(
                        text = token,
                        style = LangType.scaled(
                            MaterialTheme.typography.titleMedium,
                            LangType.Kind.TARGET,
                        ),
                        color = if (used) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }

        if (exercise.answered) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (exercise.correct) semantic.successContainer else MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (exercise.correct) {
                            "Правилно!"
                        } else {
                            "Правилният ред е: ${exercise.tokens.joinToString("")}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (exercise.correct) {
                            semantic.onSuccessContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = viewModel::nextWordOrder,
                        shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (exercise.correct) semantic.success else MaterialTheme.colorScheme.error,
                            contentColor = if (exercise.correct) semantic.onSuccess else MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HanziDimens.PrimaryButtonHeight),
                    ) {
                        Text("Следващо изречение", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        } else {
            Button(
                onClick = viewModel::onWordOrderSubmit,
                enabled = exercise.picked.isNotEmpty(),
                shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HanziDimens.PrimaryButtonHeight),
            ) {
                Text("Провери", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun WritingPanel(state: PracticeUiState, viewModel: PracticeViewModel) {
    val exercise = state.writing
    val semantic = HanziTheme.semanticColors
    if (exercise == null) {
        Text("Няма повече знаци.", modifier = Modifier.padding(20.dp))
        return
    }

    var traced by remember(exercise.word.hanzi) { mutableIntStateOf(0) }
    var tracedTotal by remember(exercise.word.hanzi) { mutableIntStateOf(0) }
    var clearToken by remember(exercise.word.hanzi) { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header card with compact replayable stroke-order preview beside word info.
        Surface(
            shape = RoundedCornerShape(HanziDimens.CardCorner),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Напиши знака:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = exercise.word.displayMeaning,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Text(
                        text = "${exercise.word.pinyin} · ${exercise.word.hskLevel} ниво",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    if (exercise.character != null) {
                        Text(
                            text = "Ред на щрихите (${exercise.character.strokes})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                if (exercise.character != null) {
                    StrokeOrderView(
                        character = exercise.character,
                        strokes = exercise.character.strokes,
                        modifier = Modifier.size(HanziDimens.StrokePreviewSize),
                    )
                }
            }
        }

        if (exercise.character != null) {
            StrokeTraceView(
                character = exercise.character,
                clearToken = clearToken,
                modifier = Modifier
                    .widthIn(max = HanziDimens.TraceCanvasMax)
                    .fillMaxWidth(),
                onProgress = { drawn, total ->
                    traced = drawn
                    tracedTotal = total
                },
            )

            Row(
                modifier = Modifier
                    .widthIn(max = HanziDimens.TraceCanvasMax)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val complete = tracedTotal > 0 && traced == tracedTotal
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (complete) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = semantic.success,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = if (tracedTotal > 0) {
                            "Правилни щрихи: $traced / $tracedTotal"
                        } else {
                            "Пусни пръст по контура на знака."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (complete) {
                            semantic.success
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                OutlinedButton(
                    onClick = { clearToken++ },
                    shape = RoundedCornerShape(HanziDimens.ChipCorner),
                    modifier = Modifier.height(HanziDimens.SecondaryButtonHeight),
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.lesson_trace_clear))
                }
            }
        }

        Button(
            onClick = viewModel::nextWriting,
            shape = RoundedCornerShape(HanziDimens.ButtonCorner),
            modifier = Modifier
                .fillMaxWidth()
                .height(HanziDimens.PrimaryButtonHeight),
        ) {
            Text("Следващ знак", style = MaterialTheme.typography.labelLarge)
        }
    }
}
