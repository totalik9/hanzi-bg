package bg.hanzi.learn.ui.lesson

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.hanzi.learn.R
import bg.hanzi.learn.data.content.ExampleEntry
import bg.hanzi.learn.ui.theme.LangType

/**
 * One lesson of the learning path.
 *
 * The screen shows one thing at a time and asks for one thing at a
 * time. A beginner who is shown the word, its pinyin, its meaning, its
 * audio and a question at the same time is looking at five things; a
 * beginner who is shown the word and asked "what does it mean" is
 * looking at one.
 */
@Composable
fun LessonScreen(
    lessonKey: String,
    onFinished: (Boolean) -> Unit,
    viewModel: LessonViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(lessonKey) {
        viewModel.start(lessonKey)
    }

    if (state.loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (state.finished) {
        LessonResult(
            state = state,
            onContinue = { onFinished(state.passed) },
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
        )

        val card = state.card
        if (card == null) {
            // A reading lesson: it has cards of its own.
            ReadingLesson(
                cards = viewModel.teachCards,
                audio = state.teachAudio,
                onPlay = viewModel::playTeachAudio,
                onProgress = { index ->
                    // The header counter follows the card, so the
                    // learner sees how far into the lesson they are.
                    viewModel.setReadingPosition(index + 1)
                },
                onFinish = viewModel::finishReading,
            )
            return
        }

        // The meaning of the word, in the language the learner reads.
        // Every card of the lesson shows it: a learner who is shown a
        // symbol and a sound without the word behind them does not know
        // what they are learning.
        //
        // It is the DISPLAYED meaning -- the one sense of the gloss
        // rather than the whole dictionary row -- and it is the same
        // string the RECOGNISE card offers as its answer, so the
        // answer the learner reads and the answer they pick are the
        // same text.
        val gloss = card.word.displayMeaning

        when (card.step) {
            LessonStep.LISTEN -> ListenStep(
                hanzi = card.word.hanzi,
                pinyin = card.word.pinyin,
                gloss = gloss,
                hasAudio = !card.word.audio.isNullOrBlank(),
                onPlay = { viewModel.playAudio(card.word) },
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
                onAnswer = viewModel::answer,
                onNext = viewModel::next,
            )

            LessonStep.SAY -> SayStep(
                hanzi = card.word.hanzi,
                pinyin = card.word.pinyin,
                gloss = gloss,
                hasAudio = !card.word.audio.isNullOrBlank(),
                hasMachineGloss = card.word.displayHasMachineGloss,
                onPlay = { viewModel.playAudio(card.word) },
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
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        if (unitTitle.isNotBlank()) {
            Text(
                text = unitTitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(text = title, style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (cardCount > 0) {
            Text(
                text = "$position от $cardCount",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun ListenStep(
    hanzi: String,
    pinyin: String,
    gloss: String,
    hasAudio: Boolean,
    onPlay: () -> Unit,
    onNext: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // The content scrolls; the button does not.
        //
        // The character was drawn at the full target size, so a word
        // of three characters was 308 sp wide on a 320 dp screen: it
        // wrapped to two lines, and the button that ends the card
        // fell below the bottom of the screen. The learner could not
        // leave the card -- the lesson stopped on the word -- and
        // nothing in the code said so.
        //
        // The character now gets a size that fits the word on one
        // line, and the button is outside the scrolling area, so it is
        // on the screen whatever the word is.
        Box(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "1. Чуй",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = hanzi,
                    style = LangType.target(
                        MaterialTheme.typography.displayLarge,
                        hanzi.length,
                    ),
                    textAlign = TextAlign.Center,
                )
                if (pinyin.isNotBlank()) {
                    Text(
                        text = pinyin,
                        style = LangType.scaled(
                            MaterialTheme.typography.headlineSmall,
                            LangType.Kind.TRANSLITERATION,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // The word behind the character. The first card of a
                // lesson is where the learner finds out what the symbol
                // means; without it the card is a symbol and a sound
                // with nothing to remember.
                if (gloss.isNotBlank()) {
                    Text(
                        text = gloss,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Spacer(modifier = Modifier.height(32.dp))
                FilledTonalButton(onClick = onPlay, enabled = hasAudio) {
                    Text("🔊 " + stringResource(R.string.lesson_listen))
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
        Button(
            onClick = onNext,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
        ) {
            // The button goes to the next STEP of the same word -- the
            // question about it -- so it does not move to the next
            // word. The label used to say "Следваща дума".
            Text(stringResource(R.string.lesson_continue))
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
    onAnswer: (Int) -> Unit,
    onNext: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // The question scrolls; the answer and the button do not.
        //
        // The card holds a character, a title and four options, and the
        // answer block adds two lines and a button on top of that. On a
        // 320x640 screen that does not fit, and a button that is pushed
        // off the bottom of the screen is a card the learner cannot
        // leave -- the lesson would stop on its first question.
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = hanzi,
                style = LangType.target(
                    MaterialTheme.typography.displayMedium,
                    hanzi.length,
                ),
                textAlign = TextAlign.Center,
            )
            if (pinyin.isNotBlank()) {
                Text(
                    text = pinyin,
                    style = LangType.scaled(
                        MaterialTheme.typography.headlineSmall,
                        LangType.Kind.TRANSLITERATION,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.lesson_what_means),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(16.dp))

            options.forEachIndexed { index, option ->
                // The right answer is the one the card says it is, not
                // the first option that happens to have the same text:
                // two words can share a meaning.
                val isRight = index == correctIndex
                AnswerOption(
                    text = option,
                    // The state of the option is decided by the plain
                    // function in OptionState.kt, because the version
                    // that lived here painted EVERY option red when
                    // the learner was wrong -- the right answer
                    // included. Four red buttons teach nothing.
                    state = optionState(
                        answered = answered,
                        isRight = isRight,
                        isChosen = index == chosenIndex,
                    ),
                    enabled = !answered,
                    onClick = { onAnswer(index) },
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            // The example sentence, under the question.
            //
            // The sentence is made of words the learner knows, and the
            // word they are being asked about sits in the middle of it.
            // That is the point of it: the learner works the word out of
            // the sentence, the way a person does.
            //
            // The TRANSLATION is held back until the learner has
            // answered. The sentence contains the word, so its
            // translation contains the meaning, and a card that shows
            // its own answer is not a question.
            if (example != null) {
                Spacer(modifier = Modifier.height(8.dp))
                ExampleSentence(example = example, showTranslation = answered)
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        if (answered) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = if (correct) {
                        stringResource(R.string.lesson_right)
                    } else {
                        stringResource(R.string.lesson_wrong)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = if (correct) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
                // The meaning is shown once the learner has answered, and
                // not before: the card is a question, and a question that
                // carries its own answer is not a question. After the
                // answer it is the thing the learner was looking for.
                if (gloss.isNotBlank()) {
                    Text(
                        text = gloss,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onNext, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.lesson_continue))
                }
            }
        }
    }
}

/**
 * An example sentence, with its Bulgarian translation below it.
 *
 * The sentence is the context: the learner reads it and finds the word
 * they know the meaning of. The translation is under it, so the eye
 * goes from the Chinese to the Bulgarian without the two being mixed
 * up.
 *
 * @param example the sentence and its translation
 * @param showTranslation whether the translation is shown yet. It is
 *   not, while the card is still a question.
 */
@Composable
private fun ExampleSentence(
    example: ExampleEntry,
    showTranslation: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.lesson_example_label),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = example.sentence,
            style = LangType.target(
                MaterialTheme.typography.headlineMedium,
                example.sentence.length,
            ),
            textAlign = TextAlign.Center,
        )
        if (example.pinyin.isNotBlank()) {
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
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/**
 * How an answer option is drawn after the learner has answered.
 *
 * The states live in OptionState.kt, with the plain function that
 * decides them, so they can be unit tested without a device.
 */
@Composable
private fun AnswerOption(
    text: String,
    state: OptionState,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = when (state) {
        OptionState.RIGHT -> CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        )
        OptionState.WRONG -> CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        )
        OptionState.NONE -> CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
    Card(
        colors = colors,
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun SayStep(
    hanzi: String,
    pinyin: String,
    gloss: String,
    hasAudio: Boolean,
    hasMachineGloss: Boolean = false,
    onPlay: () -> Unit,
    onNext: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // As on the LISTEN card: the content scrolls, the button does
        // not, and the character gets a size that fits the word on
        // one line. A three-character word at the full target size
        // pushed this button off the bottom of a 320 dp screen.
        Box(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "3. Произнеси",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = hanzi,
                    style = LangType.target(
                        MaterialTheme.typography.displayLarge,
                        hanzi.length,
                    ),
                    textAlign = TextAlign.Center,
                )
                if (pinyin.isNotBlank()) {
                    Text(
                        text = pinyin,
                        style = LangType.scaled(
                            MaterialTheme.typography.headlineSmall,
                            LangType.Kind.TRANSLITERATION,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (gloss.isNotBlank()) {
                    Text(
                        text = gloss,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    // The machine translation can be wrong, and a learner
                    // who does not know that will trust it. The note was
                    // shown in the dictionary and in the review, but not
                    // in the lesson.
                    if (hasMachineGloss) {
                        Text(
                            text = stringResource(R.string.gloss_machine_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(32.dp))
                FilledTonalButton(onClick = onPlay, enabled = hasAudio) {
                    Text("🔊 " + stringResource(R.string.lesson_listen))
                }
                Text(
                    text = stringResource(R.string.lesson_say_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
        Button(
            onClick = onNext,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
        ) {
            // The same as on the LISTEN card: the next step of the
            // same word, not the next word.
            Text(stringResource(R.string.lesson_continue))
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
) {
    // The writing step is a full-screen exercise with its own canvas;
    // it is rendered by the practice package, which already owns the
    // stroke-order drawing and the finger tracing.
    bg.hanzi.learn.ui.screens.practice.WritingStepContent(
        hanzi = hanzi,
        pinyin = pinyin,
        gloss = gloss,
        characters = characters,
        answered = answered,
        onDone = onDone,
        onNext = onNext,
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
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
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
        if (state.taughtOnly && state.answeredCount == 0 && !state.isReadingLesson) {
            // A vocabulary lesson that only TAUGHT. It has no question
            // in it, so there is no score to show -- but it is not a
            // reading lesson either, and "Прочетено до края" (read to
            // the end) is wrong for it: the learner was taught ten new
            // words, not a text.
            //
            // The learner is told what happens next, because a lesson
            // that ends without a question feels like a lesson that
            // did not happen.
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
            // A reading lesson has no questions: it was read to the end
            // and it is done. It used to show "100%" and "0 от 0
            // верни", which reads like a broken score.
            Text(
                text = stringResource(R.string.lesson_result_read),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
        } else {
            // The TWO numbers of the lesson, not one.
            //
            // They used to be one number, and it was the number of the
            // handwriting mixed into the recognition: a learner who
            // answered eight of eight questions right and traced
            // nothing read "44 %" and was told the lesson was not
            // passed -- and the next lesson stayed locked. The
            // handwriting is worth points and the learner can see
            // them, but the recognition is what the lesson tests and
            // what the pass mark is on.
            Text(
                text = "${state.score}%",
                style = MaterialTheme.typography.displayMedium,
                color = if (state.passed) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
            Text(
                text = stringResource(R.string.lesson_result_recognition, state.score),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${state.correctCount} от ${state.answeredCount} верни",
                style = MaterialTheme.typography.bodyLarge,
            )
            // The handwriting, when the lesson had a writing step.
            if (state.writableTotal > 0) {
                Text(
                    text = pluralStringResource(
                        R.plurals.lesson_result_writing,
                        state.writableTotal,
                        state.writtenCorrect,
                        state.writableTotal,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (state.productionUnlocked) {
            Spacer(modifier = Modifier.height(24.dp))
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.lesson_production_unlocked),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.lesson_production_hint),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.lesson_back_to_path))
        }
    }
}

/**
 * A reading lesson: the cards that teach the sound system.
 *
 * The card is shown one at a time, and the learner moves on when they
 * are ready. There is no right answer to give, so there is nothing to
 * score.
 */
@Composable
private fun ReadingLesson(
    cards: List<String>,
    audio: Map<String, String>,
    onPlay: (String) -> Unit,
    onProgress: (Int) -> Unit,
    onFinish: () -> Unit,
) {
    var index by remember { mutableStateOf(0) }
    val payload = cards.getOrNull(index)

    LaunchedEffect(index) { onProgress(index) }

    Column(modifier = Modifier.fillMaxSize()) {
        // The card scrolls; the button does not.
        //
        // They were one list, so the button was the LAST thing in it:
        // on a card with a table of tones the button was below the
        // fold, and a learner who had to hunt for "Следваща карта"
        // looked as if the lesson had stopped. The button is pinned
        // at the bottom of the screen now -- it is always there.
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // The counter of the lesson is in the header of the screen
            // ("3 от 7"). The card used to carry a second one ("Урок 3 от
            // 7"), and a learner saw two counters for the same thing.
            item {
                ReadingCard(payload = payload, audio = audio, onPlay = onPlay)
            }
        }
        Button(
            onClick = {
                if (index < cards.size - 1) index++ else onFinish()
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
        ) {
            Text(
                stringResource(
                    if (index < cards.size - 1) {
                        R.string.lesson_next_card
                    } else {
                        R.string.lesson_finish_reading
                    },
                ),
            )
        }
    }
}

/**
 * One card of a reading lesson.
 *
 * The card is JSON: its kind says how it is drawn -- a text, a list of
 * examples, a table of sounds, or a passage.
 */
@Composable
private fun ReadingCard(
    payload: String?,
    audio: Map<String, String>,
    onPlay: (String) -> Unit,
) {
    if (payload == null) {
        Text(
            text = stringResource(R.string.content_missing),
            style = MaterialTheme.typography.bodyMedium,
        )
        return
    }
    val card = TeachingCardParser.parse(payload)
    if (card == null) {
        Text(text = payload, style = MaterialTheme.typography.bodyMedium)
        return
    }

    if (card.kind == "reading") {
        ReadingPassage(card = card, onPlay = onPlay)
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (card.title.isNotBlank()) {
            Text(text = card.title, style = MaterialTheme.typography.titleLarge)
        }
        if (card.body.isNotBlank()) {
            Text(
                text = card.body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        card.items.forEach { item ->
            Card {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.hanzi,
                        style = LangType.scaled(
                            MaterialTheme.typography.headlineSmall,
                            LangType.Kind.TARGET,
                        ),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.pinyin,
                            style = LangType.scaled(
                                MaterialTheme.typography.bodyMedium,
                                LangType.Kind.TRANSLITERATION,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(text = item.text, style = MaterialTheme.typography.bodyMedium)
                    }
                    // Every example can be heard -- but only when there
                    // IS a clip. A button that plays nothing is worse
                    // than no button, so it is not drawn at all.
                    if (audio.containsKey(item.hanzi)) {
                        androidx.compose.material3.TextButton(
                            onClick = { onPlay(item.hanzi) },
                        ) {
                            Text("🔊")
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
                    Card {
                        Text(
                            text = cell,
                            style = LangType.scaled(
                                MaterialTheme.typography.titleMedium,
                                LangType.Kind.TRANSLITERATION,
                            ),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * A passage to read, listen to and understand.
 *
 * The passage is the test: the learner reads the Chinese and answers
 * the question about it. The Bulgarian translation of a line is the
 * joker -- it opens only when the learner asks for it, and it stays
 * open afterwards, because a learner who has opened it once is allowed
 * to look at it again.
 *
 * The question is answered here and not by the lesson, because a
 * passage is a card of a reading lesson and the lesson has no score for
 * it: the reading lesson is read to the end and it is done.
 */
@Composable
private fun ReadingPassage(
    card: TeachingCard,
    onPlay: (String) -> Unit,
) {
    var opened by remember(card) { mutableStateOf(setOf<Int>()) }
    var answered by remember(card) { mutableStateOf(false) }
    var correct by remember(card) { mutableStateOf(false) }
    var chosen by remember(card) { mutableStateOf(-1) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (card.title.isNotBlank()) {
            Text(text = card.title, style = MaterialTheme.typography.titleLarge)
        }
        if (card.body.isNotBlank()) {
            Text(
                text = card.body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        card.lines.forEachIndexed { index, line ->
            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    // The text takes the whole width and the buttons sit
                    // under it: a line of Chinese next to two buttons
                    // leaves the text a column so narrow that a
                    // sentence wraps one character per line.
                    Text(
                        text = line.hanzi,
                        style = LangType.scaled(
                            MaterialTheme.typography.headlineSmall,
                            LangType.Kind.TARGET,
                        ),
                    )
                    if (line.pinyin.isNotBlank()) {
                        Text(
                            text = line.pinyin,
                            style = LangType.scaled(
                                MaterialTheme.typography.bodyMedium,
                                LangType.Kind.TRANSLITERATION,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        if (line.audio.isNotBlank()) {
                            androidx.compose.material3.TextButton(
                                onClick = { onPlay(line.audio) },
                            ) {
                                Text("🔊")
                            }
                        }
                        // The joker: the meaning of the line, on demand.
                        androidx.compose.material3.TextButton(
                            onClick = { opened = opened + index },
                        ) {
                            Text("?")
                        }
                    }
                    if (index in opened && line.bg.isNotBlank()) {
                        Text(
                            text = line.bg,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }

        val question = card.question
        if (question != null) {
            Text(
                text = question.text,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp),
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
                Spacer(modifier = Modifier.height(8.dp))
            }
            if (answered) {
                Text(
                    text = if (correct) {
                        stringResource(R.string.lesson_right)
                    } else {
                        stringResource(R.string.lesson_wrong)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = if (correct) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
            }
        }
    }
}
