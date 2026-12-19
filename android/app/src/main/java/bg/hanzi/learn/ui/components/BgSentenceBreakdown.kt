package bg.hanzi.learn.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import bg.hanzi.learn.R
import bg.hanzi.learn.data.content.BgParsedToken
import bg.hanzi.learn.data.content.BgSentenceParse
import bg.hanzi.learn.data.content.BulgarianMorphology
import bg.hanzi.learn.ui.theme.HanziTheme

/**
 * Interactive Bulgarian grammatical breakdown powered by BulTreeBank /
 * CLASSLA-Stanza parses stored offline in `content.db`.
 *
 * Shows a compact toggle that expands into POS-colored word chips (tap any
 * Bulgarian word to inspect its lemma, part of speech, syntactic role, head
 * word, and morphology) plus automatic Bulgarian -> Chinese grammar cues
 * (SVO mapping, pro-drop subject reminder, tense/negation/question hints).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BgSentenceBreakdown(
    parse: BgSentenceParse,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false,
    toggleLabel: String = stringResource(R.string.bg_parse_toggle),
) {
    val contentTokens = remember(parse) {
        parse.tokens.filter { !it.isPunctuation }
    }
    if (contentTokens.isEmpty()) return

    var expanded by remember(parse.textBg) { mutableStateOf(initiallyExpanded) }
    var selectedTokenId by remember(parse.textBg) { mutableStateOf<Int?>(null) }
    val summary = remember(parse) { BulgarianMorphology.analyzeSyntaxForChinese(parse) }
    val semantic = HanziTheme.semanticColors

    Column(modifier = modifier.fillMaxWidth()) {
        TextButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.padding(top = 2.dp),
        ) {
            Text(
                text = if (expanded) {
                    stringResource(R.string.bg_parse_hide)
                } else {
                    toggleLabel
                },
                style = MaterialTheme.typography.labelLarge,
            )
        }

        AnimatedVisibility(visible = expanded) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.bg_parse_tap_word_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        contentTokens.forEach { token ->
                            val isSelected = selectedTokenId == token.id
                            val accent = posAccentColor(token.upos)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) {
                                    accent.copy(alpha = 0.18f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) accent else accent.copy(alpha = 0.45f),
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedTokenId = if (isSelected) null else token.id
                                    },
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = token.form,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (token.deprel == "root") FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                    val sub = roleOrPosBadge(token)
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val picked = contentTokens.firstOrNull { it.id == selectedTokenId }
                    if (picked != null) {
                        TokenDetailCard(
                            token = picked,
                            headToken = parse.tokens.firstOrNull { it.id == picked.head },
                        )
                    }

                    if (summary.chineseTips.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                summary.chineseTips.forEach { tip ->
                                    Text(
                                        text = "• $tip",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TokenDetailCard(
    token: BgParsedToken,
    headToken: BgParsedToken?,
) {
    val semantic = HanziTheme.semanticColors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = token.form,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (token.posBg.isNotBlank()) {
                    Text(
                        text = token.posBg,
                        style = MaterialTheme.typography.labelMedium,
                        color = posAccentColor(token.upos),
                    )
                }
            }
            if (token.lemma.isNotBlank()) {
                Text(
                    text = stringResource(R.string.bg_parse_lemma_label, token.lemma),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (token.deprelBg.isNotBlank()) {
                val headSuffix = if (headToken != null && token.head > 0) {
                    " → „${headToken.form}“"
                } else {
                    ""
                }
                Text(
                    text = stringResource(R.string.bg_parse_role_label, token.deprelBg + headSuffix),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (token.morphBg.isNotBlank()) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = token.morphBg,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private fun roleOrPosBadge(token: BgParsedToken): String = when (token.deprel) {
    "root" -> "сказуемо"
    "nsubj", "nsubj:pass", "csubj" -> "подлог"
    "obj" -> "допълнение"
    "iobj" -> "непр. доп."
    "obl", "obl:tmod" -> "обст."
    "amod", "nmod" -> "опред."
    else -> BulgarianMorphology.shortPosBg(token.upos)
}

@Composable
private fun posAccentColor(upos: String): Color = when (upos.uppercase()) {
    "VERB", "AUX" -> Color(0xFFD64550)
    "NOUN", "PROPN" -> MaterialTheme.colorScheme.primary
    "ADJ" -> Color(0xFF2E7D32)
    "ADV" -> Color(0xFFC77700)
    "PRON", "DET" -> Color(0xFF7B4EC2)
    "ADP", "CCONJ", "SCONJ" -> Color(0xFF007B8A)
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}
