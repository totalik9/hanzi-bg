package bg.hanzi.learn.ui.screens.practice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.hanzi.learn.R
import bg.hanzi.learn.ui.theme.LangType

/**
 * The practice modes.
 *
 * These exist because of a concrete finding: the A2 simulation reported
 * that 20 out of 20 students reach the vocabulary and the grammar, but
 * 0 out of 20 can PRODUCE Chinese, because the app never asks the learner
 * to produce any. The three modes below close that gap.
 */
@Composable
fun PracticeScreen(
    level: String? = null,
    viewModel: PracticeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // The mode whose help is open. The help is the long text of one
    // mode; only one is open at a time, so the list stays readable.
    var helpFor by remember { mutableStateOf<PracticeMode?>(null) }

    // The screen is one long column: the list of the modes and the
    // exercise under it. When the learner picks a mode, the exercise
    // has to come INTO VIEW -- otherwise the list of five modes stands
    // between the choice and the thing that was chosen, and the
    // buttons of the exercise ("Провери", "Следваща дума") are below
    // the fold.
    val scroll = rememberScrollState()
    var exerciseTop by remember { mutableStateOf(0) }
    var chosen by remember { mutableStateOf<PracticeMode?>(null) }
    LaunchedEffect(chosen) {
        val mode = chosen ?: return@LaunchedEffect
        // The list of the modes is taller than the space left, so the
        // exercise sits further down. Scroll to it.
        scroll.animateScrollTo(exerciseTop.coerceAtLeast(0))
        chosen = null
    }

    // The level arrives with the navigation. It is applied here rather
    // than in the ViewModel's init block so that the pool is loaded for
    // the level the learner actually chose.
    LaunchedEffect(level) {
        viewModel.setLevel(level)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            // ONE scroll for the whole screen.
            //
            // The list of the modes and the exercise were two
            // separate scrolling regions: the list had its own, and
            // the exercise had another one. On a small phone the
            // buttons of the exercise ("Провери", "Следваща дума")
            // were below the fold of the exercise region and could
            // not be reached, and the list pushed them further down.
            //
            // Now the screen is one long column that scrolls as one:
            // the learner scrolls down past the modes to the
            // exercise, and every button is reachable.
            .verticalScroll(scroll)
            .padding(bottom = 24.dp),
    ) {
        if (state.levelLabel.isNotBlank()) {
            Text(
                text = stringResource(R.string.practice_level, state.levelLabel),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        ModeSelector(
            current = state.mode,
            helpFor = helpFor,
            onSelect = { mode ->
                viewModel.setMode(mode)
                // Tapping the mode that is already open closes its
                // help, so the button is a toggle and not a dead end.
                helpFor = if (helpFor == mode) null else mode
                // The exercise scrolls into view.
                chosen = mode
            },
            onToggleHelp = { mode ->
                helpFor = if (helpFor == mode) null else mode
            },
        )

        // Where the exercise starts, so the screen can scroll to it.
        Box(
            modifier = Modifier.onGloballyPositioned { coordinates ->
                exerciseTop = coordinates.positionInParent().y.toInt()
            },
        ) {
            when (state.mode) {
                PracticeMode.PRODUCTION -> ProductionPanel(state, viewModel)
                PracticeMode.LISTENING -> ListeningPanel(state, viewModel)
                PracticeMode.WORD_ORDER -> WordOrderPanel(state, viewModel)
                PracticeMode.WRITING -> WritingPanel(state, viewModel)
                PracticeMode.GRAMMAR_QUIZ -> GrammarQuizPanel(state, viewModel)
            }
        }
    }
}

/**
 * The list of the five modes.
 *
 * It was a row of chips, and only two or three of the five fit on the
 * screen: the learner had to scroll sideways to find a mode, and a
 * chip said nothing about what the mode did. The list is vertical now,
 * every row says what the mode is for, and the longer help opens
 * under the row that was tapped.
 *
 * The rows are compact so that ALL FIVE fit on a small phone without
 * scrolling: the list is the menu, and a menu the learner has to
 * scroll to find the last item of is a menu with a hidden item.
 */
@Composable
private fun ModeSelector(
    current: PracticeMode,
    helpFor: PracticeMode?,
    onSelect: (PracticeMode) -> Unit,
    onToggleHelp: (PracticeMode) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mode_selector"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PracticeMode.entries.forEach { mode ->
            val open = helpFor == mode
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (mode == current) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(mode) }
                    .testTag("mode_${mode.name}"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = mode.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(
                        onClick = { onToggleHelp(mode) },
                        modifier = Modifier.testTag("mode_help_${mode.name}"),
                    ) {
                        Text(stringResource(R.string.practice_mode_help_button))
                    }
                }
                if (open) {
                    Text(
                        text = mode.help,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(
                            start = 12.dp,
                            end = 12.dp,
                            bottom = 8.dp,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductionPanel(state: PracticeUiState, viewModel: PracticeViewModel) {
    val exercise = state.production
    if (exercise == null) {
        Text("Няма повече думи за упражнение.", modifier = Modifier.padding(16.dp))
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "Произнеси думата:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = exercise.word.displayMeaning,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
                // The machine translation can be wrong, and a learner
                // who does not know that will trust it. The note was
                // shown in the dictionary and in the review, but not
                // here -- and this is the screen where the learner
                // writes the meaning down.
                if (exercise.word.displayHasMachineGloss) {
                    Text(
                        text = stringResource(R.string.gloss_machine_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "${exercise.word.hskLevel} · ${exercise.word.pos}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // The button that ends the word is HERE, under the card with
        // the word -- not at the bottom of the panel, under the field
        // and the candidates. There the learner had to scroll past
        // everything to find it, and on a small phone it was not
        // reachable at all.
        if (exercise.answered) {
            Text(
                text = if (exercise.correct) "Правилно!" else "Неправилно. Отговорът е ${exercise.word.hanzi}",
                style = MaterialTheme.typography.titleMedium,
                color = if (exercise.correct) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
            Text(
                text = "Правилен отговор: ${exercise.word.hanzi} (${exercise.word.pinyin})",
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = viewModel::nextProduction) {
                Text("Следваща дума")
            }
        }

        OutlinedTextField(
            value = exercise.typed,
            onValueChange = viewModel::onTyped,
            label = { Text("Пиньин") },
            singleLine = true,
            enabled = !exercise.answered,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth(),
        )

        if (exercise.candidates.isNotEmpty()) {
            Text("Възможни думи:", style = MaterialTheme.typography.labelMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(exercise.candidates) { candidate ->
                    AssistChip(
                        onClick = { viewModel.onCandidatePicked(candidate) },
                        label = {
                            Column {
                                Text(
                                    text = candidate.hanzi,
                                    style = LangType.scaled(
                                        MaterialTheme.typography.titleMedium,
                                        LangType.Kind.TARGET,
                                    ),
                                )
                                // The PINYIN is not shown.
                                //
                                // The exercise asks the learner to
                                // write the pinyin of the word, and
                                // the chip showed the pinyin of every
                                // candidate next to the character: the
                                // answer was written on the screen.
                                //
                                // The character alone is the answer
                                // to "which word is this", so the chip
                                // is a choice and not a giveaway.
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

        // The check.
        //
        // The answer used to be given by pressing a chip, and the chip
        // filled the field labelled "Пиньин" with Chinese characters:
        // the learner was never asked for the pinyin at all. Now the
        // learner types the pinyin and presses "Провери", and the
        // answer is what they typed.
        if (!exercise.answered) {
            FilledTonalButton(
                onClick = viewModel::onProductionSubmit,
                enabled = exercise.typed.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Провери")
            }
        }

        // The score of the session.
        //
        // It used to read "Правилни: 0 / 0" at the start, and a
        // learner who had not answered anything yet read it as a
        // broken counter. It says what the session is FOR now.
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
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ListeningPanel(state: PracticeUiState, viewModel: PracticeViewModel) {
    val exercise = state.listening
    if (exercise == null) {
        // Two different situations, two different messages. The old
        // text was "Няма думи с аудио. Стартирай 06_build_audio.py." --
        // which names a build script to a learner who has never heard of
        // one, and it also appeared when the session was simply over.
        Text(
            text = when (state.listeningEmptyReason) {
                ListeningEmptyReason.NO_AUDIO ->
                    stringResource(R.string.practice_listening_no_audio)
                ListeningEmptyReason.EXHAUSTED ->
                    stringResource(R.string.practice_listening_exhausted)
                null -> stringResource(R.string.practice_listening_no_audio)
            },
            modifier = Modifier.padding(16.dp),
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Чуй думата и избери правилната:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(
                    onClick = { viewModel.playAudio(exercise.word.audio.orEmpty()) },
                    modifier = Modifier.padding(top = 12.dp),
                ) {
                    Text("🔊 " + stringResource(R.string.card_play_audio))
                }
            }
        }

        // The verdict and the button that ends the word are HERE, under
        // the card with the speaker -- not at the bottom of the four
        // options.
        //
        // They used to be at the bottom, so after the learner answered,
        // the button was below the fold on a small phone and the
        // exercise could not be left. The button is always here now,
        // so the learner can also skip a word they cannot place.
        if (exercise.answered) {
            Text(
                text = if (exercise.correct) {
                    "Правилно!"
                } else {
                    "Правилният отговор е ${exercise.word.hanzi} (${exercise.word.pinyin})"
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (exercise.correct) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        }
        TextButton(onClick = viewModel::nextListening) {
            Text("Следваща дума")
        }

        exercise.options.forEach { option ->
            val isRight = option.hanzi == exercise.word.hanzi
            val highlighted = exercise.answered && isRight
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        highlighted -> MaterialTheme.colorScheme.primaryContainer
                        exercise.answered && option.hanzi == state.listening?.word?.hanzi -> {
                            MaterialTheme.colorScheme.errorContainer
                        }
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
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
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!exercise.answered) {
                    TextButton(
                        onClick = { viewModel.onListeningAnswer(option) },
                        modifier = Modifier.padding(horizontal = 8.dp),
                    ) {
                        Text("Това е думата")
                    }
                }
            }
        }

    }
}

@Composable
private fun GrammarQuizPanel(state: PracticeUiState, viewModel: PracticeViewModel) {
    val exercise = state.grammarQuiz
    if (exercise == null) {
        Text("Няма примери за тест.", modifier = Modifier.padding(16.dp))
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = exercise.pointTitle,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = exercise.level,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = exercise.exampleZh,
                    style = LangType.scaled(
                        MaterialTheme.typography.headlineSmall,
                        LangType.Kind.TARGET,
                    ),
                )
                if (exercise.examplePinyin.isNotBlank()) {
                    Text(
                        text = exercise.examplePinyin,
                        style = LangType.scaled(
                            MaterialTheme.typography.bodyMedium,
                            LangType.Kind.TRANSLITERATION,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // As in the production panel: the verdict and the button that
        // ends the question are here, not at the bottom of the options.
        if (exercise.answered) {
            Text(
                text = if (exercise.correct) "Правилно!" else "Правилният отговор е: ${exercise.correctAnswer}",
                style = MaterialTheme.typography.titleMedium,
                color = if (exercise.correct) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
            TextButton(onClick = viewModel::nextGrammarQuiz) {
                Text("Следващ въпрос")
            }
        }

        Text("Какво означава?", style = MaterialTheme.typography.labelMedium)

        exercise.options.forEach { option ->
            val isRight = option == exercise.correctAnswer
            val wasPicked = exercise.answered && isRight
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        // The right answer stays highlighted after the
                        // answer, so the learner can see which one it was.
                        wasPicked -> MaterialTheme.colorScheme.primaryContainer
                        exercise.answered -> MaterialTheme.colorScheme.surfaceVariant
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(
                    onClick = { viewModel.onGrammarAnswer(option) },
                    enabled = !exercise.answered,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

    }
}

@Composable
private fun WordOrderPanel(state: PracticeUiState, viewModel: PracticeViewModel) {
    val exercise = state.wordOrder
    if (exercise == null) {
        Text("Няма повече изречения.", modifier = Modifier.padding(16.dp))
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "Подреди правилно:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = exercise.sentence.translationBg,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        // The answer the learner is building. Tapping a token removes it.
        Text("Твоят отговор:", style = MaterialTheme.typography.labelMedium)
        if (exercise.picked.isEmpty()) {
            Text(
                text = "Натисни токените долу в правилния ред.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(exercise.picked.size) { index ->
                    val token = exercise.picked[index]
                    val isWrong = exercise.answered && token != exercise.tokens.getOrNull(index)
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = when {
                                isWrong -> MaterialTheme.colorScheme.errorContainer
                                exercise.answered -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.secondaryContainer
                            },
                        ),
                    ) {
                        TextButton(onClick = { viewModel.onWordOrderRemove(index) }) {
                            Text(
                                text = token,
                                style = LangType.scaled(
                                    MaterialTheme.typography.titleLarge,
                                    LangType.Kind.TARGET,
                                ),
                            )
                        }
                    }
                }
            }
        }

        // The tray of tokens to pick from.
        Text("Токени:", style = MaterialTheme.typography.labelMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(exercise.shuffled) { token ->
                val used = exercise.picked.count { it == token } >=
                    exercise.shuffled.count { it == token }
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (used) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                    ),
                ) {
                    TextButton(
                        onClick = { viewModel.onWordOrderPick(token) },
                        enabled = !used && !exercise.answered,
                    ) {
                        Text(
                            text = token,
                            style = LangType.scaled(
                                MaterialTheme.typography.titleLarge,
                                LangType.Kind.TARGET,
                            ),
                        )
                    }
                }
            }
        }

        if (exercise.answered) {
            Text(
                text = if (exercise.correct) {
                    "Правилно!"
                } else {
                    "Правилният ред е: ${exercise.tokens.joinToString("")}"
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (exercise.correct) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
            TextButton(onClick = viewModel::nextWordOrder) {
                Text("Следващо изречение")
            }
        } else {
            TextButton(
                onClick = viewModel::onWordOrderSubmit,
                enabled = exercise.picked.isNotEmpty(),
            ) {
                Text("Провери")
            }
        }
    }
}

@Composable
private fun WritingPanel(state: PracticeUiState, viewModel: PracticeViewModel) {
    val exercise = state.writing
    if (exercise == null) {
        Text("Няма повече знаци.", modifier = Modifier.padding(16.dp))
        return
    }

    var traced by remember(exercise.word.hanzi) { mutableStateOf(0) }
    var tracedTotal by remember(exercise.word.hanzi) { mutableStateOf(0) }

    // A plain Column, not a LazyColumn: the screen scrolls as one and
    // a lazy list inside a scrolling column cannot be measured.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "Напиши знака:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = exercise.word.displayMeaning,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    text = "${exercise.word.pinyin} · ${exercise.word.hskLevel} ниво",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (exercise.character != null) {
            Column {
                Text(
                    text = "Ред на щрихите (${exercise.character.strokes}):",
                    style = MaterialTheme.typography.labelMedium,
                )
                StrokeOrderView(
                    character = exercise.character,
                    strokes = exercise.character.strokes,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Column {
                Text(
                    text = "Проследи знака с пръст:",
                    style = MaterialTheme.typography.labelMedium,
                )
                StrokeTraceView(
                    character = exercise.character,
                    modifier = Modifier.fillMaxWidth(),
                    onProgress = { drawn, total ->
                        traced = drawn
                        tracedTotal = total
                    },
                )
                Text(
                    text = if (tracedTotal > 0) {
                        "Правилни щрихи: $traced / $tracedTotal"
                    } else {
                        "Пусни пръст по контура на знака."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Проследи знака с пръст. Ще се броят само правите щрихи.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = viewModel::nextWriting) {
                Text("Следващ знак")
            }
        }
    }
}
