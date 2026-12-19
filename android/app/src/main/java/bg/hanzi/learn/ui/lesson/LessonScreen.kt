package bg.hanzi.learn.ui.lesson

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.hanzi.learn.R
import bg.hanzi.learn.data.content.BgSentenceParse
import bg.hanzi.learn.data.content.ExampleEntry
import bg.hanzi.learn.data.content.HanziLookupResult
import bg.hanzi.learn.ui.components.BgSentenceBreakdown
import bg.hanzi.learn.ui.components.InteractiveHanziText
import bg.hanzi.learn.ui.theme.HanziDimens
import bg.hanzi.learn.ui.theme.HanziTheme
import bg.hanzi.learn.ui.theme.LangType
import kotlinx.coroutines.delay

@Composable
fun LessonScreen(
    lessonKey: String,
    onFinished: (Boolean) -> Unit,
    onOpenNextLesson: (String) -> Unit = { onFinished(true) },
    onBack: () -> Unit = { onFinished(false) },
    viewModel: LessonViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(lessonKey) {
        viewModel.start(lessonKey)
    }

    if (state.loading) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("lesson_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.nav_back),
                    )
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        return
    }

    if (state.finished) {
        LessonResult(
            state = state,
            onContinue = { onFinished(state.passed) },
            onOpenNextLesson = onOpenNextLesson,
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LessonHeader(
            title = state.lessonTitle,
            unitTitle = state.unitTitle,
            position = state.position,
            cardCount = state.cardCount,
            progress = state.progress,
            onBack = onBack,
        )

        val card = state.card
        if (card == null) {
            ReadingLesson(
                cards = viewModel.teachCards,
                audio = state.teachAudio,
                onPlay = viewModel::playTeachAudio,
                onPlayAudioFile = viewModel::playAudioFile,
                onLookup = viewModel::lookupCharacter,
                onProgress = { index -> viewModel.setReadingPosition(index + 1) },
                onFinish = viewModel::finishReading,
            )
            return
        }

        val gloss = card.word.displayMeaning

        when (card.step) {
            LessonStep.LISTEN -> ListenStep(
                hanzi = card.word.hanzi,
                pinyin = card.word.pinyin,
                gloss = gloss,
                posBg = card.word.displayPosBg,
                hasAudio = !card.word.audio.isNullOrBlank(),
                hasMachineGloss = card.word.displayHasMachineGloss,
                onPlay = { viewModel.playAudio(card.word) },
                onPlayAudioFile = viewModel::playAudioFile,
                onLookup = viewModel::lookupCharacter,
                onNext = viewModel::next,
            )

            LessonStep.RECOGNISE -> RecogniseStep(
                hanzi = card.word.hanzi,
                pinyin = card.word.pinyin,
                gloss = gloss,
                options = card.options,
                correctIndex = card.correctIndex,
                answered = state.answered,
                correct = state.correct,
                chosenIndex = state.chosenIndex,
                example = card.example,
                exampleParse = card.exampleParse,
                onLookup = viewModel::lookupCharacter,
                onPlayAudioFile = viewModel::playAudioFile,
                onAnswer = viewModel::answer,
                onNext = viewModel::next,
            )

            LessonStep.SAY -> SayStep(
                hanzi = card.word.hanzi,
                pinyin = card.word.pinyin,
                gloss = gloss,
                posBg = card.word.displayPosBg,
                hasAudio = !card.word.audio.isNullOrBlank(),
                hasMachineGloss = card.word.displayHasMachineGloss,
                onPlay = { viewModel.playAudio(card.word) },
                onPlayAudioFile = viewModel::playAudioFile,
                onLookup = viewModel::lookupCharacter,
                onNext = viewModel::next,
            )

            LessonStep.WRITE -> WriteStep(
                hanzi = card.word.hanzi,
                pinyin = card.word.pinyin,
                gloss = gloss,
                characters = card.characters,
                answered = state.answered,
                onDone = viewModel::onWritingDone,
                onNext = viewModel::next,
                onLookup = viewModel::lookupCharacter,
                onPlayAudioFile = viewModel::playAudioFile,
            )

            LessonStep.REVIEW -> ReviewStep(
                position = state.position,
                cardCount = state.cardCount,
            )
        }
    }
}

@Composable
private fun LessonHeader(
    title: String,
    unitTitle: String,
    position: Int,
    cardCount: Int,
    progress: Float,
    onBack: () -> Unit,
) {
    val semantic = HanziTheme.semanticColors
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("lesson_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.nav_back),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    if (unitTitle.isNotBlank()) {
                        Text(
                            text = unitTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                    )
                }
                if (cardCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "$position / $cardCount",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 10.dp)
                    .height(HanziDimens.ProgressBarHeight)
                    .clip(RoundedCornerShape(999.dp)),
                strokeCap = StrokeCap.Round,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
            HorizontalDivider(color = semantic.cardBorder, thickness = 1.dp)
        }
    }
}

@Composable
private fun StepBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ListenStep(
    hanzi: String,
    pinyin: String,
    gloss: String,
    posBg: String = "",
    hasAudio: Boolean,
    hasMachineGloss: Boolean = false,
    onPlay: () -> Unit,
    onPlayAudioFile: (String) -> Unit,
    onLookup: (String, Int) -> HanziLookupResult?,
    onNext: () -> Unit,
) {
    val semantic = HanziTheme.semanticColors
    LaunchedEffect(hanzi, hasAudio) {
        if (hasAudio) onPlay()
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                StepBadge(stringResource(R.string.lesson_step_teach))
                Spacer(modifier = Modifier.height(20.dp))
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        InteractiveHanziText(
                            text = hanzi,
                            style = LangType.target(
                                MaterialTheme.typography.displayLarge,
                                hanzi.length,
                            ),
                            onLookup = onLookup,
                            onPlayAudio = onPlayAudioFile,
                        )
                        if (pinyin.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = pinyin,
                                style = LangType.scaled(
                                    MaterialTheme.typography.headlineSmall,
                                    LangType.Kind.TRANSLITERATION,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                            )
                        }
                        if (gloss.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = gloss,
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center,
                            )
                            if (posBg.isNotBlank()) {
                                Text(
                                    text = posBg,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            if (hasMachineGloss) {
                                Text(
                                    text = stringResource(R.string.gloss_machine_note),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.warning,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(22.dp))
                        FilledTonalButton(
                            onClick = onPlay,
                            enabled = hasAudio,
                            shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.height(HanziDimens.SecondaryButtonHeight),
                        ) {
                            Text(
                                text = "🔊  " + stringResource(R.string.lesson_listen),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        Text(
                            text = stringResource(R.string.lesson_say_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                }
            }
        }
        Button(
            onClick = onNext,
            shape = RoundedCornerShape(HanziDimens.ButtonCorner),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .height(HanziDimens.PrimaryButtonHeight),
        ) {
            Text(
                text = stringResource(R.string.lesson_next_word),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun RecogniseStep(
    hanzi: String,
    pinyin: String,
    gloss: String,
    options: List<String>,
    correctIndex: Int,
    answered: Boolean,
    correct: Boolean,
    chosenIndex: Int,
    example: ExampleEntry? = null,
    exampleParse: BgSentenceParse? = null,
    onLookup: (String, Int) -> HanziLookupResult?,
    onPlayAudioFile: (String) -> Unit,
    onAnswer: (Int) -> Unit,
    onNext: () -> Unit,
) {
    val semantic = HanziTheme.semanticColors

    // Single-tap progression on correct answers: brief visual confirmation,
    // then advance automatically without needing a second "Continue" click.
    LaunchedEffect(hanzi, answered, correct) {
        if (answered && correct) {
            delay(650L)
            onNext()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    InteractiveHanziText(
                        text = hanzi,
                        style = LangType.target(
                            MaterialTheme.typography.displayMedium,
                            hanzi.length,
                        ),
                        enabled = answered,
                        onLookup = onLookup,
                        onPlayAudio = onPlayAudioFile,
                    )
                    if (pinyin.isNotBlank()) {
                        Text(
                            text = pinyin,
                            style = LangType.scaled(
                                MaterialTheme.typography.headlineSmall,
                                LangType.Kind.TRANSLITERATION,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.lesson_what_means),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            options.forEachIndexed { index, option ->
                val isRight = index == correctIndex
                AnswerOption(
                    text = option,
                    state = optionState(
                        answered = answered,
                        isRight = isRight,
                        isChosen = index == chosenIndex,
                    ),
                    enabled = !answered,
                    onClick = { onAnswer(index) },
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (example != null) {
                Spacer(modifier = Modifier.height(6.dp))
                ExampleSentence(
                    example = example,
                    exampleParse = exampleParse,
                    showTranslation = answered,
                    onLookup = onLookup,
                    onPlayAudio = onPlayAudioFile,
                )
            }
        }

        if (answered && correct) {
            Surface(
                color = semantic.successContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onNext),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = semantic.success,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.lesson_right),
                        style = MaterialTheme.typography.titleLarge,
                        color = semantic.onSuccessContainer,
                    )
                }
            }
        } else if (answered) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onNext),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = stringResource(R.string.lesson_wrong),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                    if (gloss.isNotBlank()) {
                        Text(
                            text = gloss,
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onNext,
                        shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HanziDimens.PrimaryButtonHeight),
                    ) {
                        Text(
                            text = stringResource(R.string.lesson_continue),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExampleSentence(
    example: ExampleEntry,
    exampleParse: BgSentenceParse? = null,
    showTranslation: Boolean,
    onLookup: (String, Int) -> HanziLookupResult?,
    onPlayAudio: (String) -> Unit,
) {
    val semantic = HanziTheme.semanticColors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.lesson_example_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = stringResource(R.string.lesson_tap_char_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            InteractiveHanziText(
                text = example.sentence,
                style = LangType.target(
                    MaterialTheme.typography.headlineMedium,
                    example.sentence.length,
                ),
                onLookup = onLookup,
                onPlayAudio = onPlayAudio,
            )
            if (example.pinyin.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = example.pinyin,
                    style = LangType.scaled(
                        MaterialTheme.typography.bodyMedium,
                        LangType.Kind.TRANSLITERATION,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (showTranslation && example.translationBg.isNotBlank()) {
                Text(
                    text = example.translationBg,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 6.dp),
                )
                if (exampleParse != null) {
                    BgSentenceBreakdown(parse = exampleParse)
                }
            }
        }
    }
}

@Composable
private fun AnswerOption(
    text: String,
    state: OptionState,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val semantic = HanziTheme.semanticColors
    val containerColor = when (state) {
        OptionState.RIGHT -> semantic.successContainer
        OptionState.WRONG -> MaterialTheme.colorScheme.errorContainer
        OptionState.NONE -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when (state) {
        OptionState.RIGHT -> semantic.success
        OptionState.WRONG -> MaterialTheme.colorScheme.error
        OptionState.NONE -> semantic.cardBorder
    }
    val textColor = when (state) {
        OptionState.RIGHT -> semantic.onSuccessContainer
        OptionState.WRONG -> MaterialTheme.colorScheme.onErrorContainer
        OptionState.NONE -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = RoundedCornerShape(HanziDimens.ButtonCorner),
        color = containerColor,
        border = BorderStroke(if (state == OptionState.NONE) 1.5.dp else 2.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = HanziDimens.OptionMinHeight)
            .clip(RoundedCornerShape(HanziDimens.ButtonCorner))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = textColor,
                modifier = Modifier.weight(1f),
            )
            when (state) {
                OptionState.RIGHT -> Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = semantic.success,
                )
                OptionState.WRONG -> Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
                OptionState.NONE -> Unit
            }
        }
    }
}

@Composable
private fun SayStep(
    hanzi: String,
    pinyin: String,
    gloss: String,
    posBg: String = "",
    hasAudio: Boolean,
    hasMachineGloss: Boolean = false,
    onPlay: () -> Unit,
    onPlayAudioFile: (String) -> Unit,
    onLookup: (String, Int) -> HanziLookupResult?,
    onNext: () -> Unit,
) {
    val semantic = HanziTheme.semanticColors
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                StepBadge("3. Произнеси")
                Spacer(modifier = Modifier.height(20.dp))
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        InteractiveHanziText(
                            text = hanzi,
                            style = LangType.target(
                                MaterialTheme.typography.displayLarge,
                                hanzi.length,
                            ),
                            onLookup = onLookup,
                            onPlayAudio = onPlayAudioFile,
                        )
                        if (pinyin.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = pinyin,
                                style = LangType.scaled(
                                    MaterialTheme.typography.headlineSmall,
                                    LangType.Kind.TRANSLITERATION,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                            )
                        }
                        if (gloss.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = gloss,
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center,
                            )
                            if (posBg.isNotBlank()) {
                                Text(
                                    text = posBg,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            if (hasMachineGloss) {
                                Text(
                                    text = stringResource(R.string.gloss_machine_note),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.warning,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        FilledTonalButton(
                            onClick = onPlay,
                            enabled = hasAudio,
                            shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.height(HanziDimens.SecondaryButtonHeight),
                        ) {
                            Text(
                                text = "🔊  " + stringResource(R.string.lesson_listen),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        Text(
                            text = stringResource(R.string.lesson_say_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
            }
        }
        Button(
            onClick = onNext,
            shape = RoundedCornerShape(HanziDimens.ButtonCorner),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .height(HanziDimens.PrimaryButtonHeight),
        ) {
            Text(
                text = stringResource(R.string.lesson_continue),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun WriteStep(
    hanzi: String,
    pinyin: String,
    gloss: String,
    characters: List<bg.hanzi.learn.data.content.CharacterEntry>,
    answered: Boolean,
    onDone: (writtenCorrectly: Int) -> Unit,
    onNext: () -> Unit,
    onLookup: (String, Int) -> HanziLookupResult?,
    onPlayAudioFile: (String) -> Unit,
) {
    bg.hanzi.learn.ui.screens.practice.WritingStepContent(
        hanzi = hanzi,
        pinyin = pinyin,
        gloss = gloss,
        characters = characters,
        answered = answered,
        onDone = onDone,
        onNext = onNext,
        onLookup = onLookup,
        onPlayAudio = onPlayAudioFile,
    )
}

@Composable
private fun ReviewStep(position: Int, cardCount: Int) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.lesson_review_progress, position, cardCount),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LessonResult(
    state: LessonUiState,
    onContinue: () -> Unit,
    onOpenNextLesson: (String) -> Unit,
) {
    val semantic = HanziTheme.semanticColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    if (state.passed) semantic.successContainer else MaterialTheme.colorScheme.errorContainer,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (state.passed) Icons.Filled.Check else Icons.Filled.Close,
                contentDescription = null,
                tint = if (state.passed) semantic.success else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(38.dp),
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (state.passed) {
                stringResource(R.string.lesson_result_passed)
            } else {
                stringResource(R.string.lesson_result_failed)
            },
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))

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
                if (state.taughtOnly && state.answeredCount == 0 && !state.isReadingLesson) {
                    Text(
                        text = stringResource(R.string.batch_lesson_taught_only),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.batch_lesson_taught_only_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                } else if (state.answeredCount == 0) {
                    Text(
                        text = stringResource(R.string.lesson_result_read),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Text(
                        text = "${state.score}%",
                        style = MaterialTheme.typography.displayLarge,
                        color = if (state.passed) semantic.success else MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = stringResource(R.string.lesson_result_recognition, state.score),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${state.correctCount} от ${state.answeredCount} верни",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (state.writableTotal > 0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Text(
                                text = pluralStringResource(
                                    R.plurals.lesson_result_writing,
                                    state.writableTotal,
                                    state.writtenCorrect,
                                    state.writableTotal,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        if (state.productionUnlocked) {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(HanziDimens.CardCorner),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.lesson_production_unlocked),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.lesson_production_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        val nextKey = state.nextLessonKey
        val nextTitle = state.nextLessonTitle
        if (state.passed && nextKey != null && !nextTitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(HanziDimens.CardCorner),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.lesson_next_lesson_preview),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val countLabel = if (state.nextLessonIsTeach) {
                        pluralStringResource(
                            R.plurals.path_cards_count,
                            state.nextLessonItemCount,
                            state.nextLessonItemCount,
                        )
                    } else {
                        pluralStringResource(
                            R.plurals.path_words_count,
                            state.nextLessonItemCount,
                            state.nextLessonItemCount,
                        )
                    }
                    Text(
                        text = "$nextTitle · $countLabel",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = { onOpenNextLesson(nextKey) },
                shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HanziDimens.PrimaryButtonHeight)
                    .testTag("lesson_next_button"),
            ) {
                Text(
                    text = stringResource(R.string.lesson_next_lesson) + " →",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onContinue,
                shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HanziDimens.SecondaryButtonHeight),
            ) {
                Text(
                    text = stringResource(R.string.lesson_back_to_path),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        } else {
            Spacer(modifier = Modifier.height(28.dp))
            Button(
                onClick = onContinue,
                shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HanziDimens.PrimaryButtonHeight),
            ) {
                Text(
                    text = stringResource(R.string.lesson_back_to_path),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun ReadingLesson(
    cards: List<String>,
    audio: Map<String, String>,
    onPlay: (String) -> Unit,
    onPlayAudioFile: (String) -> Unit,
    onLookup: (String, Int) -> HanziLookupResult?,
    onProgress: (Int) -> Unit,
    onFinish: () -> Unit,
) {
    var index by remember { mutableStateOf(0) }
    val payload = cards.getOrNull(index)

    LaunchedEffect(index) { onProgress(index) }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                ReadingCard(
                    payload = payload,
                    audio = audio,
                    onPlay = onPlay,
                    onPlayAudioFile = onPlayAudioFile,
                    onLookup = onLookup,
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (index > 0) {
                OutlinedButton(
                    onClick = { index-- },
                    shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                    modifier = Modifier.height(HanziDimens.PrimaryButtonHeight),
                ) {
                    Text(stringResource(R.string.lesson_previous_card))
                }
            }
            Button(
                onClick = {
                    if (index < cards.size - 1) index++ else onFinish()
                },
                shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                modifier = Modifier
                    .weight(1f)
                    .height(HanziDimens.PrimaryButtonHeight),
            ) {
                Text(
                    text = stringResource(
                        if (index < cards.size - 1) {
                            R.string.lesson_next_card
                        } else {
                            R.string.lesson_finish_reading
                        },
                    ),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun ReadingCard(
    payload: String?,
    audio: Map<String, String>,
    onPlay: (String) -> Unit,
    onPlayAudioFile: (String) -> Unit,
    onLookup: (String, Int) -> HanziLookupResult?,
) {
    val semantic = HanziTheme.semanticColors
    if (payload == null) {
        Text(
            text = stringResource(R.string.content_missing),
            style = MaterialTheme.typography.bodyMedium,
        )
        return
    }
    val card = remember(payload) { TeachingCardParser.parse(payload) }
    if (card == null) {
        Text(text = payload, style = MaterialTheme.typography.bodyMedium)
        return
    }

    if (card.kind == "reading") {
        ReadingPassage(
            card = card,
            onPlay = onPlay,
            onPlayAudioFile = onPlayAudioFile,
            onLookup = onLookup,
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (card.title.isNotBlank()) {
            Text(text = card.title, style = MaterialTheme.typography.headlineSmall)
        }
        if (card.body.isNotBlank()) {
            Text(
                text = card.body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        card.items.forEach { item ->
            val hasClip = audio.containsKey(item.hanzi)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = hasClip) { onPlay(item.hanzi) },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InteractiveHanziText(
                        text = item.hanzi,
                        style = LangType.target(
                            MaterialTheme.typography.headlineSmall,
                            item.hanzi.length,
                        ),
                        horizontalArrangement = Arrangement.Start,
                        onLookup = onLookup,
                        onPlayAudio = onPlayAudioFile,
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.pinyin,
                            style = LangType.scaled(
                                MaterialTheme.typography.bodyMedium,
                                LangType.Kind.TRANSLITERATION,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    if (hasClip) {
                        IconButton(onClick = { onPlay(item.hanzi) }) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.lesson_listen),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
        card.rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { cell ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = cell,
                            style = LangType.scaled(
                                MaterialTheme.typography.titleMedium,
                                LangType.Kind.TRANSLITERATION,
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingPassage(
    card: TeachingCard,
    onPlay: (String) -> Unit,
    onPlayAudioFile: (String) -> Unit,
    onLookup: (String, Int) -> HanziLookupResult?,
) {
    val semantic = HanziTheme.semanticColors
    var opened by remember(card) { mutableStateOf(setOf<Int>()) }
    var answered by remember(card) { mutableStateOf(false) }
    var correct by remember(card) { mutableStateOf(false) }
    var chosen by remember(card) { mutableStateOf(-1) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (card.title.isNotBlank()) {
            Text(text = card.title, style = MaterialTheme.typography.headlineSmall)
        }
        if (card.body.isNotBlank()) {
            Text(
                text = card.body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        card.lines.forEachIndexed { index, line ->
            val isTranslationOpen = index in opened
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    InteractiveHanziText(
                        text = line.hanzi,
                        style = LangType.target(
                            MaterialTheme.typography.headlineMedium,
                            line.hanzi.length,
                        ),
                        horizontalArrangement = Arrangement.Start,
                        onLookup = onLookup,
                        onPlayAudio = onPlayAudioFile,
                    )
                    if (line.pinyin.isNotBlank()) {
                        Text(
                            text = line.pinyin,
                            style = LangType.scaled(
                                MaterialTheme.typography.bodyMedium,
                                LangType.Kind.TRANSLITERATION,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    ) {
                        if (line.audio.isNotBlank()) {
                            FilledTonalButton(
                                onClick = { onPlay(line.audio) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(40.dp),
                            ) {
                                Text("🔊 " + stringResource(R.string.lesson_listen))
                            }
                        }
                        if (line.bg.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    opened = if (isTranslationOpen) opened - index else opened + index
                                },
                            ) {
                                Text(stringResource(R.string.lesson_translation_toggle))
                            }
                        }
                    }
                    if (isTranslationOpen && line.bg.isNotBlank()) {
                        HorizontalDivider(
                            color = semantic.cardBorder,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                        Text(
                            text = line.bg,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        val question = card.question
        if (question != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = question.text,
                style = MaterialTheme.typography.titleMedium,
            )
            question.options.forEachIndexed { index, option ->
                val isRight = index == question.answer
                AnswerOption(
                    text = option,
                    state = optionState(
                        answered = answered,
                        isRight = isRight,
                        isChosen = index == chosen,
                    ),
                    enabled = !answered,
                    onClick = {
                        chosen = index
                        correct = isRight
                        answered = true
                    },
                )
            }
            if (answered) {
                Text(
                    text = if (correct) {
                        stringResource(R.string.lesson_right)
                    } else {
                        stringResource(R.string.lesson_wrong)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = if (correct) semantic.success else MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
