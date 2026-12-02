package bg.hanzi.learn.ui.path

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.hanzi.learn.R
import bg.hanzi.learn.ui.theme.HanziDimens
import bg.hanzi.learn.ui.theme.HanziTheme
import kotlinx.coroutines.launch

/**
 * The Path screen: where the learner is, and what comes next.
 */
@Composable
fun PathScreen(
    onOpenLesson: (String) -> Unit,
    onOpenReview: () -> Unit,
    onOpenLevels: () -> Unit = {},
    viewModel: PathViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val lockedMessage = stringResource(R.string.path_lesson_locked)

    // Explicit per-unit override so every unit header (including the
    // current unit!) responds reliably when tapped to expand/collapse.
    val expandedOverrides = remember { mutableStateMapOf<String, Boolean>() }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (state.loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (!state.contentAvailable) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.content_missing),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp),
            )
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("path_list"),
            contentPadding = PaddingValues(
                start = HanziDimens.ScreenPadding,
                end = HanziDimens.ScreenPadding,
                top = 12.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.path_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item {
                NextLessonCard(
                    state = state,
                    onOpenLesson = onOpenLesson,
                )
            }

            item {
                ProgressCard(
                    state = state,
                    onClick = onOpenLevels,
                )
            }

            item {
                TodayCard(
                    state = state,
                    onOpenReview = onOpenReview,
                    onOpenNextLesson = {
                        state.next?.lesson?.key?.let(onOpenLesson)
                    },
                )
            }

            item {
                BadgesCard(state = state)
            }

            item {
                Text(
                    text = stringResource(R.string.path_the_path),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            items(state.units, key = { it.unit.key }) { unit ->
                val isExpanded = expandedOverrides[unit.unit.key] ?: unit.isCurrent
                UnitCard(
                    unit = unit,
                    expanded = isExpanded,
                    onToggle = { key ->
                        expandedOverrides[key] = !isExpanded
                    },
                    onOpenLesson = onOpenLesson,
                    onLockedLesson = {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(lockedMessage)
                        }
                    },
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun NextLessonCard(
    state: PathUiState,
    onOpenLesson: (String) -> Unit,
) {
    val next = state.next
    Surface(
        shape = RoundedCornerShape(HanziDimens.CardCorner),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(HanziDimens.CardCorner))
            .clickable(enabled = next != null) {
                next?.let { onOpenLesson(it.lesson.key) }
            },
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            if (next == null) {
                Text(
                    text = stringResource(R.string.path_all_done),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.path_all_done_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = stringResource(R.string.path_next_lesson),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = next.lesson.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (next.lesson.isTeach) {
                        pluralStringResource(
                            R.plurals.path_cards_count,
                            next.lesson.cards.size,
                            next.lesson.cards.size,
                        )
                    } else {
                        pluralStringResource(
                            R.plurals.path_words_count,
                            next.wordCount,
                            next.wordCount,
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = { onOpenLesson(next.lesson.key) },
                    shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(HanziDimens.PrimaryButtonHeight),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.path_start_lesson),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgressCard(
    state: PathUiState,
    onClick: () -> Unit,
) {
    val semantic = HanziTheme.semanticColors
    Surface(
        shape = RoundedCornerShape(HanziDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(HanziDimens.CardCorner))
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(HanziDimens.CardPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.path_progress),
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${state.percent}%",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            LinearProgressIndicator(
                progress = { (state.percent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .height(HanziDimens.ProgressBarHeight)
                    .clip(RoundedCornerShape(999.dp)),
                strokeCap = StrokeCap.Round,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatTile(
                    value = state.wordsLearned.toString(),
                    label = stringResource(R.string.path_words),
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    value = state.streakDays.toString(),
                    label = pluralStringResource(R.plurals.path_streak_days, state.streakDays),
                    containerColor = semantic.warningContainer.copy(alpha = 0.65f),
                    valueColor = semantic.warning,
                    modifier = Modifier.weight(1f),
                )
                val goalMet = state.todayReviewed >= state.dailyGoal
                StatTile(
                    value = if (goalMet) {
                        "${state.dailyGoal}/${state.dailyGoal} ✓"
                    } else {
                        "${state.todayReviewed}/${state.dailyGoal}"
                    },
                    label = stringResource(R.string.path_today),
                    containerColor = if (goalMet) {
                        semantic.successContainer.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    valueColor = if (goalMet) semantic.success else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun StatTile(
    value: String,
    label: String,
    containerColor: androidx.compose.ui.graphics.Color,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = valueColor,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun TodayCard(
    state: PathUiState,
    onOpenReview: () -> Unit,
    onOpenNextLesson: () -> Unit,
) {
    val semantic = HanziTheme.semanticColors
    Surface(
        shape = RoundedCornerShape(HanziDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(HanziDimens.CardPadding)) {
            Text(
                text = stringResource(R.string.path_today_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Reviews row — entire row clickable to jump into Review.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = HanziDimens.MinTouchTarget)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenReview)
                    .testTag("today_review")
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.path_today_reviews),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (state.dueCount == 0 && state.tomorrowDueCount > 0) {
                        Text(
                            text = pluralStringResource(
                                R.plurals.path_today_tomorrow,
                                state.tomorrowDueCount,
                                state.tomorrowDueCount,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (state.dueCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = pluralStringResource(
                                R.plurals.path_due_reviews,
                                state.dueCount,
                                state.dueCount,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.path_today_no_reviews),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            HorizontalDivider(
                color = semantic.cardBorder,
                modifier = Modifier.padding(vertical = 4.dp),
            )

            // New words row — clickable to start the next lesson.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = HanziDimens.MinTouchTarget)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = state.next != null, onClick = onOpenNextLesson)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.path_today_new),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                if (state.nextWordCount > 0) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.path_today_new_count,
                            state.nextWordCount,
                            state.nextWordCount,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (state.next != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BadgesCard(state: PathUiState) {
    if (state.badges.isEmpty()) return
    val semantic = HanziTheme.semanticColors
    var expandedBadgeId by remember { mutableStateOf<String?>(null) }

    Surface(
        shape = RoundedCornerShape(HanziDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(HanziDimens.CardPadding)) {
            Text(
                text = stringResource(R.string.path_badges),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(10.dp))
            state.badges.forEach { badge ->
                val expanded = expandedBadgeId == badge.id
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            expandedBadgeId = if (expanded) null else badge.id
                        }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(semantic.warningContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = semantic.warning,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = badge.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = badge.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (expanded) Int.MAX_VALUE else 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnitCard(
    unit: UnitView,
    expanded: Boolean,
    onToggle: (String) -> Unit,
    onOpenLesson: (String) -> Unit,
    onLockedLesson: () -> Unit,
) {
    val semantic = HanziTheme.semanticColors
    Surface(
        shape = RoundedCornerShape(HanziDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (unit.isCurrent) 1.5.dp else 1.dp,
            color = if (unit.isCurrent) MaterialTheme.colorScheme.primary else semantic.cardBorder,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = HanziDimens.MinTouchTarget)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onToggle(unit.unit.key) }
                    .testTag("unit_${unit.unit.key}")
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = unit.unit.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (unit.isCurrent) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                    Text(
                        text = stringResource(
                            R.string.path_unit_progress,
                            unit.doneCount,
                            unit.lessons.size,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (unit.isDone) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(semantic.successContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = stringResource(R.string.path_done),
                            tint = semantic.success,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Icon(
                    imageVector = if (expanded) {
                        Icons.Filled.KeyboardArrowUp
                    } else {
                        Icons.Filled.KeyboardArrowDown
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    HorizontalDivider(color = semantic.cardBorder)
                    Spacer(modifier = Modifier.height(6.dp))
                    unit.lessons.forEach { lesson ->
                        LessonRow(
                            lesson = lesson,
                            onOpenLesson = onOpenLesson,
                            onLockedLesson = onLockedLesson,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonRow(
    lesson: LessonView,
    onOpenLesson: (String) -> Unit,
    onLockedLesson: () -> Unit,
) {
    val semantic = HanziTheme.semanticColors
    val enabled = lesson.state != PathRules.LessonState.LOCKED
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable {
                if (enabled) onOpenLesson(lesson.lesson.key) else onLockedLesson()
            }
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                    when (lesson.state) {
                        PathRules.LessonState.DONE -> semantic.successContainer
                        PathRules.LessonState.CURRENT -> MaterialTheme.colorScheme.primaryContainer
                        PathRules.LessonState.LOCKED -> MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            when (lesson.state) {
                PathRules.LessonState.DONE -> Icon(
                    Icons.Filled.Check,
                    contentDescription = stringResource(R.string.path_done),
                    tint = semantic.success,
                    modifier = Modifier.size(20.dp),
                )
                PathRules.LessonState.CURRENT -> Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                PathRules.LessonState.LOCKED -> Icon(
                    Icons.Filled.Lock,
                    contentDescription = stringResource(R.string.path_locked),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = lesson.lesson.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Text(
                text = when (lesson.state) {
                    PathRules.LessonState.DONE ->
                        stringResource(R.string.path_lesson_score, lesson.bestScore)
                    PathRules.LessonState.CURRENT ->
                        if (lesson.lesson.isTeach) {
                            pluralStringResource(
                                R.plurals.path_cards_count,
                                lesson.lesson.cards.size,
                                lesson.lesson.cards.size,
                            )
                        } else {
                            pluralStringResource(
                                R.plurals.path_lesson_words,
                                lesson.wordCount,
                                lesson.wordCount,
                            )
                        }
                    PathRules.LessonState.LOCKED ->
                        stringResource(R.string.path_lesson_locked)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (enabled) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (lesson.state == PathRules.LessonState.CURRENT) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenLesson(lesson.lesson.key) }
                    .testTag("lesson_${lesson.lesson.key}"),
            ) {
                Text(
                    text = if (lesson.state == PathRules.LessonState.DONE) {
                        stringResource(R.string.path_repeat)
                    } else {
                        stringResource(R.string.path_start)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (lesson.state == PathRules.LessonState.CURRENT) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}
