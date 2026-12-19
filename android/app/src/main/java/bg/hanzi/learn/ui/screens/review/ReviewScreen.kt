package bg.hanzi.learn.ui.screens.review

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.hanzi.learn.R
import bg.hanzi.learn.data.content.BgSentenceParse
import bg.hanzi.learn.data.content.ExampleEntry
import bg.hanzi.learn.data.content.HanziLookupResult
import bg.hanzi.learn.data.srs.Rating
import bg.hanzi.learn.ui.components.BgSentenceBreakdown
import bg.hanzi.learn.ui.components.InteractiveHanziText
import bg.hanzi.learn.ui.theme.HanziDimens
import bg.hanzi.learn.ui.theme.HanziTheme
import bg.hanzi.learn.ui.theme.LangType

@Composable
fun ReviewScreen(
    level: String? = null,
    onBack: () -> Unit = {},
    viewModel: ReviewViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val word = state.current
    val semantic = HanziTheme.semanticColors

    LaunchedEffect(level) {
        viewModel.setLevel(level)
    }

    when {
        state.loading -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }

        word == null -> Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(HanziDimens.CardCorner),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (state.total > 0) {
                            stringResource(R.string.review_done)
                        } else {
                            stringResource(R.string.review_empty)
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                    )
                    if (state.total > 0) {
                        Text(
                            text = stringResource(R.string.review_progress, state.position, state.total),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onBack,
                shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HanziDimens.PrimaryButtonHeight),
            ) {
                Text(
                    text = stringResource(R.string.review_back),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        else -> Column(modifier = Modifier.fillMaxSize()) {
            // Scrollable card & answer region.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (state.total > 0 || state.levelLabel.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (state.total > 0) {
                            Text(
                                text = stringResource(
                                    R.string.review_progress,
                                    state.position,
                                    state.total,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LinearProgressIndicator(
                                progress = {
                                    (state.position.toFloat() / state.total).coerceIn(0f, 1f)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(HanziDimens.ProgressBarHeight)
                                    .clip(RoundedCornerShape(999.dp)),
                                strokeCap = StrokeCap.Round,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            )
                        }
                        if (state.levelLabel.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = state.levelLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                val example = state.example
                if (example != null) {
                    ExampleBlock(
                        example = example,
                        parse = if (state.revealed) state.exampleParse else null,
                        onLookup = viewModel::lookupCharacter,
                        onPlayAudio = viewModel::playAudio,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }

                // Tappable flashcard — tapping reveals the answer.
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(enabled = !state.revealed) { viewModel.reveal() },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        InteractiveHanziText(
                            text = word.hanzi,
                            style = LangType.target(
                                MaterialTheme.typography.displayMedium,
                                word.hanzi.length,
                            ),
                            enabled = state.revealed,
                            onLookup = viewModel::lookupCharacter,
                            onPlayAudio = viewModel::playAudio,
                        )
                        if (word.pinyin.isNotBlank()) {
                            Text(
                                text = word.pinyin,
                                style = LangType.scaled(
                                    MaterialTheme.typography.headlineSmall,
                                    LangType.Kind.TRANSLITERATION,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                            )
                        }
                        val posBg = word.displayPosBg
                        if (posBg.isNotBlank()) {
                            Text(
                                text = posBg,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        if (!word.audio.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            FilledTonalButton(
                                onClick = { viewModel.playAudio(word.audio) },
                                shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier.height(44.dp),
                            ) {
                                Text("🔊  " + stringResource(R.string.card_play_audio))
                            }
                        }

                        AnimatedVisibility(visible = state.revealed) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                HorizontalDivider(
                                    color = semantic.cardBorder,
                                    modifier = Modifier.padding(bottom = 12.dp),
                                )
                                if (word.glossBg.isNotBlank()) {
                                    Text(
                                        text = word.displayGlossBg,
                                        style = MaterialTheme.typography.titleLarge,
                                        textAlign = TextAlign.Center,
                                    )
                                    if (word.displayHasMachineGloss) {
                                        Text(
                                            text = stringResource(R.string.gloss_machine_note),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semantic.warning,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(top = 4.dp),
                                        )
                                    }
                                }
                                if (word.glossEn.isNotBlank()) {
                                    Text(
                                        text = word.displayGlossEn,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(top = 6.dp),
                                    )
                                }
                            }
                        }

                        if (!state.revealed) {
                            Text(
                                text = stringResource(R.string.review_tap_to_reveal),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 18.dp),
                            )
                        }
                    }
                }
            }

            // Pinned bottom action / rating bar.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                if (!state.revealed) {
                    Button(
                        onClick = { viewModel.reveal() },
                        shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HanziDimens.PrimaryButtonHeight),
                    ) {
                        Text(
                            text = "Покажи отговор",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else {
                    // Spacious 2x2 color-coded SRS rating buttons (no cramped 1-row truncation).
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RatingButton(
                                label = "Отново",
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                onClick = { viewModel.grade(Rating.AGAIN) },
                                modifier = Modifier.weight(1f),
                            )
                            RatingButton(
                                label = "Трудно",
                                containerColor = semantic.warningContainer,
                                contentColor = semantic.onWarningContainer,
                                onClick = { viewModel.grade(Rating.HARD) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RatingButton(
                                label = "Добре",
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                onClick = { viewModel.grade(Rating.GOOD) },
                                modifier = Modifier.weight(1f),
                            )
                            RatingButton(
                                label = "Лесно",
                                containerColor = semantic.infoContainer,
                                contentColor = semantic.onInfoContainer,
                                onClick = { viewModel.grade(Rating.EASY) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RatingButton(
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        modifier = modifier.height(48.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun ExampleBlock(
    example: ExampleEntry,
    parse: BgSentenceParse? = null,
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
            Text(
                text = stringResource(R.string.batch_example_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(6.dp))
            InteractiveHanziText(
                text = example.sentence,
                style = LangType.target(
                    MaterialTheme.typography.headlineSmall,
                    example.sentence.length,
                ),
                onLookup = onLookup,
                onPlayAudio = onPlayAudio,
            )
            if (example.translationBg.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = example.translationBg,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (parse != null) {
                    BgSentenceBreakdown(parse = parse)
                }
            }
        }
    }
}
