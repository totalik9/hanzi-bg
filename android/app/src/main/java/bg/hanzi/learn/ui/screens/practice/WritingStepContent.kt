package bg.hanzi.learn.ui.screens.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import bg.hanzi.learn.R
import bg.hanzi.learn.data.content.CharacterEntry
import bg.hanzi.learn.data.content.HanziLookupResult
import bg.hanzi.learn.ui.components.InteractiveHanziText
import bg.hanzi.learn.ui.theme.HanziDimens
import bg.hanzi.learn.ui.theme.HanziTheme
import bg.hanzi.learn.ui.theme.LangType

/**
 * The writing step of a lesson.
 *
 * Uses a HelloChinese / Skritter layout: a compact tappable replayable
 * stroke-order preview beside the word header, and a large centered Tianzige
 * trace canvas below so the learner has plenty of finger-drawing space.
 */
@Composable
fun WritingStepContent(
    hanzi: String,
    pinyin: String,
    characters: List<CharacterEntry>,
    gloss: String = "",
    answered: Boolean = false,
    onDone: (writtenCorrectly: Int) -> Unit,
    onNext: () -> Unit = { onDone(0) },
    onLookup: ((String, Int) -> HanziLookupResult?)? = null,
    onPlayAudio: ((String) -> Unit)? = null,
) {
    var charIndex by remember(hanzi) { mutableStateOf(0) }
    var clearToken by remember(hanzi) { mutableStateOf(0) }
    val tracedByChar = remember(hanzi) { mutableStateMapOf<Int, Pair<Int, Int>>() }
    val traced = tracedByChar[charIndex]?.first ?: 0
    val tracedTotal = tracedByChar[charIndex]?.second ?: 0
    var writtenCorrectly by remember(hanzi) { mutableStateOf(0) }
    val counted = remember(hanzi) { mutableStateMapOf<Int, Boolean>() }

    val current = characters.getOrNull(charIndex)
    val semantic = HanziTheme.semanticColors

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (current == null) {
                Text(
                    text = stringResource(R.string.lesson_step_write),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = hanzi,
                    style = LangType.target(MaterialTheme.typography.displayMedium, hanzi.length),
                    textAlign = TextAlign.Center,
                )
                if (gloss.isNotBlank()) {
                    Text(
                        text = gloss,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = { onDone(0) },
                    shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(HanziDimens.PrimaryButtonHeight),
                ) {
                    Text(stringResource(R.string.lesson_continue))
                }
                return@Column
            }

            // Header card: word info on the left, replayable stroke-order preview on the right.
            Surface(
                shape = RoundedCornerShape(HanziDimens.CardCorner),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.lesson_step_write) +
                                if (characters.size > 1) " · ${charIndex + 1}/${characters.size}" else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        if (onLookup != null) {
                            InteractiveHanziText(
                                text = hanzi,
                                style = LangType.target(
                                    MaterialTheme.typography.headlineSmall,
                                    hanzi.length,
                                ),
                                horizontalArrangement = Arrangement.Start,
                                onLookup = onLookup,
                                onPlayAudio = onPlayAudio,
                            )
                        } else {
                            Text(
                                text = hanzi,
                                style = LangType.target(
                                    MaterialTheme.typography.headlineSmall,
                                    hanzi.length,
                                ),
                            )
                        }
                        if (pinyin.isNotBlank()) {
                            Text(
                                text = pinyin,
                                style = LangType.scaled(
                                    MaterialTheme.typography.bodyLarge,
                                    LangType.Kind.TRANSLITERATION,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (gloss.isNotBlank()) {
                            Text(
                                text = gloss,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Text(
                            text = stringResource(R.string.lesson_stroke_order, current.strokes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    StrokeOrderView(
                        character = current,
                        strokes = current.strokes,
                        modifier = Modifier.size(HanziDimens.StrokePreviewSize),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Generous centered calligraphy trace pad.
            StrokeTraceView(
                character = current,
                modifier = Modifier
                    .widthIn(max = HanziDimens.TraceCanvasMax)
                    .fillMaxWidth(),
                clearToken = clearToken,
                onProgress = { drawn, total ->
                    tracedByChar[charIndex] = drawn to total
                },
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Progress & Clear bar.
            Row(
                modifier = Modifier
                    .widthIn(max = HanziDimens.TraceCanvasMax)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    val isComplete = tracedTotal > 0 && traced == tracedTotal
                    if (isComplete) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = semantic.success,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = if (tracedTotal > 0) {
                            stringResource(R.string.lesson_strokes_ok, traced, tracedTotal)
                        } else {
                            stringResource(R.string.lesson_trace_start)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isComplete) {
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
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.lesson_trace_clear))
                }
            }
        }

        // Pinned bottom navigation bar.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (charIndex > 0 && !answered) {
                OutlinedButton(
                    onClick = { charIndex-- },
                    shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                    modifier = Modifier.height(HanziDimens.PrimaryButtonHeight),
                ) {
                    Text(stringResource(R.string.lesson_previous_character))
                }
            }
            Button(
                onClick = {
                    if (answered) {
                        onNext()
                    } else if (charIndex < characters.lastIndex) {
                        val correct = tracedTotal > 0 && traced == tracedTotal
                        if (correct && counted[charIndex] != true) {
                            counted[charIndex] = true
                            writtenCorrectly++
                        }
                        charIndex++
                    } else {
                        val lastCorrect = tracedTotal > 0 && traced == tracedTotal
                        val already = counted[charIndex] == true
                        if (lastCorrect && !already) {
                            counted[charIndex] = true
                            onDone(writtenCorrectly + 1)
                        } else {
                            onDone(writtenCorrectly)
                        }
                    }
                },
                shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                modifier = Modifier
                    .weight(1f)
                    .height(HanziDimens.PrimaryButtonHeight),
            ) {
                Text(
                    text = when {
                        answered -> stringResource(R.string.lesson_continue)
                        charIndex < characters.lastIndex ->
                            stringResource(R.string.lesson_next_character)
                        else -> stringResource(R.string.lesson_finish_writing)
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
