package bg.hanzi.learn.ui.screens.levels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.hanzi.learn.R
import bg.hanzi.learn.ui.theme.HanziDimens
import bg.hanzi.learn.ui.theme.HanziTheme

/**
 * The level picker.
 *
 * Uses a LazyColumn so all 7 HSK levels (HSK 1 through HSK 7–9) are
 * cleanly scrollable and clickable on every phone screen size.
 */
@Composable
fun LevelPickerScreen(
    onOpenReview: (String) -> Unit,
    onOpenPractice: (String) -> Unit,
    viewModel: LevelPickerViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = HanziTheme.semanticColors

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(bottom = 4.dp)) {
                Text(
                    text = stringResource(R.string.levels_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items(state.levels, key = { it.id }) { level ->
            Surface(
                shape = RoundedCornerShape(HanziDimens.CardCorner),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(HanziDimens.CardPadding)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.levels_level, level.label),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = pluralStringResource(
                                    R.plurals.levels_word_count,
                                    level.wordCount,
                                    level.wordCount,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }
                    if (!level.hasAudio) {
                        Text(
                            text = stringResource(R.string.levels_no_audio),
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.warning,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onOpenPractice(level.id) },
                            shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                            modifier = Modifier
                                .weight(1f)
                                .height(HanziDimens.SecondaryButtonHeight),
                        ) {
                            Text(stringResource(R.string.levels_practice))
                        }
                        OutlinedButton(
                            onClick = { onOpenReview(level.id) },
                            shape = RoundedCornerShape(HanziDimens.ButtonCorner),
                            modifier = Modifier
                                .weight(1f)
                                .height(HanziDimens.SecondaryButtonHeight),
                        ) {
                            Text(stringResource(R.string.levels_review))
                        }
                    }
                }
            }
        }
    }
}
