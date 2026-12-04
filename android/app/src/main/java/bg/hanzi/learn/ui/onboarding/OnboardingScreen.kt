package bg.hanzi.learn.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import bg.hanzi.learn.R
import bg.hanzi.learn.ui.theme.HanziDimens
import bg.hanzi.learn.ui.theme.HanziTheme

/** What the learner wants Chinese for. */
enum class LearningGoal(val key: String, val titleRes: Int, val hintRes: Int) {
    HSK("hsk", R.string.onboarding_goal_hsk, R.string.onboarding_goal_hsk_hint),
    TRAVEL("travel", R.string.onboarding_goal_travel, R.string.onboarding_goal_travel_hint),
    WORK("work", R.string.onboarding_goal_work, R.string.onboarding_goal_work_hint),
    INTEREST("interest", R.string.onboarding_goal_interest, R.string.onboarding_goal_interest_hint),
}

/** How much time the learner has a day. */
enum class DailyTime(val minutes: Int, val titleRes: Int) {
    FIVE(5, R.string.onboarding_time_5),
    FIFTEEN(15, R.string.onboarding_time_15),
    THIRTY(30, R.string.onboarding_time_30),
    SIXTY(60, R.string.onboarding_time_60),
}

@Composable
fun OnboardingScreen(
    onDone: (goal: String, dailyMinutes: Int) -> Unit,
) {
    var goal by remember { mutableStateOf<LearningGoal?>(null) }
    var time by remember { mutableStateOf<DailyTime?>(null) }
    var step by remember { mutableStateOf(0) }

    BackHandler(enabled = step > 0) {
        step = 0
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LinearProgressIndicator(
                    progress = { if (step == 0) 0.5f else 1f },
                    modifier = Modifier
                        .weight(1f)
                        .height(HanziDimens.ProgressBarHeight)
                        .clip(RoundedCornerShape(999.dp)),
                    strokeCap = StrokeCap.Round,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                )
                Text(
                    text = "${step + 1} / 2",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.onboarding_welcome),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.onboarding_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )

            Spacer(modifier = Modifier.height(20.dp))

            if (step == 0) {
                IntroFactsCard()
                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = stringResource(R.string.onboarding_goal_question),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(16.dp))
                LearningGoal.entries.forEach { option ->
                    ChoiceCard(
                        title = stringResource(option.titleRes),
                        hint = stringResource(option.hintRes),
                        selected = goal == option,
                        onClick = { goal = option },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = { step = 1 },
                    enabled = goal != null,
                    shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(HanziDimens.PrimaryButtonHeight),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_next),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.onboarding_time_question),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(16.dp))
                DailyTime.entries.forEach { option ->
                    ChoiceCard(
                        title = stringResource(option.titleRes),
                        hint = null,
                        selected = time == option,
                        onClick = { time = option },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = { step = 0 },
                        shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                        modifier = Modifier
                            .weight(1f)
                            .height(HanziDimens.PrimaryButtonHeight),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_back),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Button(
                        onClick = { onDone(goal!!.key, time!!.minutes) },
                        enabled = time != null,
                        shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                        modifier = Modifier
                            .weight(1f)
                            .height(HanziDimens.PrimaryButtonHeight),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_start),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.onboarding_skip_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun IntroFactsCard() {
    val facts = listOf(
        R.string.onboarding_fact_grammar,
        R.string.onboarding_fact_words,
        R.string.onboarding_fact_sound,
    )
    Surface(
        shape = RoundedCornerShape(HanziDimens.CardCorner),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, HanziTheme.semanticColors.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_facts_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            facts.forEach { factRes ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(factRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChoiceCard(
    title: String,
    hint: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(HanziDimens.ButtonCorner),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                HanziTheme.semanticColors.cardBorder
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(HanziDimens.ButtonCorner))
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = selected,
                onClick = null,
                colors = RadioButtonDefaults.colors(
                    selectedColor = MaterialTheme.colorScheme.primary,
                ),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                if (!hint.isNullOrBlank()) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}
