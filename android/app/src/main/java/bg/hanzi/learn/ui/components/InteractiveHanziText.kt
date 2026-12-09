package bg.hanzi.learn.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import bg.hanzi.learn.R
import bg.hanzi.learn.data.content.HanziLookup
import bg.hanzi.learn.data.content.HanziLookupResult

private val CircleRed = Color(0xFFDC2626)
private val CircleRedHalo = Color(0x1ADC2626)
private val CompoundUnderlineRed = Color(0x88DC2626)
private val BalloonBackground = Color(0xFF182320)
private val BalloonPinyin = Color(0xFF4DD4AC)
private val BalloonMutedText = Color(0xFFC7D6D1)

/**
 * Renders Chinese text where every CJK character can be tapped to surround it
 * with a crisp red circular outline and display a floating speech-balloon
 * tooltip with its Bulgarian meaning, pinyin, and pronunciation clip.
 *
 * When a tapped character belongs to a multi-character word in the sentence
 * (e.g. `苹` inside `我要三个苹果。`), the balloon shows the full word meaning
 * (`苹果 · píngguǒ · ябълка`), underlines the companion character(s), and also
 * displays the single character's meaning underneath when available.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveHanziText(
    text: String,
    style: TextStyle,
    onLookup: (text: String, index: Int) -> HanziLookupResult?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Center,
    enabled: Boolean = true,
    onPlayAudio: ((String) -> Unit)? = null,
) {
    var selected by remember(text, enabled) { mutableStateOf<HanziLookupResult?>(null) }

    FlowRow(
        modifier = modifier,
        horizontalArrangement = horizontalArrangement,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        text.forEachIndexed { index, ch ->
            val isCjk = HanziLookup.isCjkCharacter(ch)
            val isSelected = enabled && selected?.clickedIndex == index
            val isPartOfCompound = enabled &&
                selected != null &&
                selected!!.isCompoundMatch &&
                index in selected!!.startIndex..selected!!.endIndex &&
                index != selected!!.clickedIndex

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(horizontal = if (isCjk) 2.dp else 0.dp, vertical = 2.dp)
                    .drawBehind {
                        if (isSelected) {
                            val strokePx = 2.8.dp.toPx()
                            val radius = (maxOf(size.width, size.height) * 0.52f)
                            drawCircle(
                                color = CircleRedHalo,
                                radius = radius,
                                center = center,
                            )
                            drawCircle(
                                color = CircleRed,
                                radius = radius,
                                center = center,
                                style = Stroke(width = strokePx),
                            )
                        } else if (isPartOfCompound) {
                            val strokePx = 2.5.dp.toPx()
                            val y = size.height - strokePx
                            drawLine(
                                color = CompoundUnderlineRed,
                                start = Offset(2.dp.toPx(), y),
                                end = Offset(size.width - 2.dp.toPx(), y),
                                strokeWidth = strokePx,
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                    .then(
                        if (enabled && isCjk) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                if (selected?.clickedIndex == index) {
                                    selected = null
                                } else {
                                    val found = onLookup(text, index)
                                    selected = found ?: HanziLookupResult(
                                        clickedChar = ch.toString(),
                                        clickedIndex = index,
                                        matchedHanzi = ch.toString(),
                                        startIndex = index,
                                        endIndex = index,
                                        pinyin = "",
                                        meaning = "",
                                        audio = null,
                                    )
                                }
                            }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Text(
                    text = ch.toString(),
                    style = style,
                    color = color,
                )

                val active = selected
                if (isSelected && active != null && active.meaning.isNotBlank()) {
                    CharacterBalloonPopup(
                        result = active,
                        onPlayAudio = onPlayAudio,
                        onDismiss = { selected = null },
                    )
                }
            }
        }
    }
}

@Composable
private fun CharacterBalloonPopup(
    result: HanziLookupResult,
    onPlayAudio: ((String) -> Unit)?,
    onDismiss: () -> Unit,
) {
    val density = LocalDensity.current
    val marginPx = with(density) { 12.dp.roundToPx() }
    val gapPx = with(density) { 10.dp.roundToPx() }
    var placedAbove by remember(result) { mutableStateOf(true) }
    var pointerFraction by remember(result) { mutableStateOf(0.5f) }

    val positionProvider = remember(result, marginPx, gapPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val anchorCenterX = anchorBounds.left + anchorBounds.width / 2
                val rawX = anchorCenterX - popupContentSize.width / 2
                val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
                val x = rawX.coerceIn(marginPx, maxX)

                val aboveY = anchorBounds.top - popupContentSize.height - gapPx
                val fitsAbove = aboveY >= marginPx
                val y = if (fitsAbove) {
                    aboveY
                } else {
                    (anchorBounds.bottom + gapPx)
                        .coerceAtMost((windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx))
                }

                placedAbove = fitsAbove
                if (popupContentSize.width > 0) {
                    val rel = (anchorCenterX - x).toFloat() / popupContentSize.width.toFloat()
                    pointerFraction = rel.coerceIn(0.14f, 0.86f)
                }
                return IntOffset(x, y)
            }
        }
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = Modifier.widthIn(min = 170.dp, max = 270.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            if (!placedAbove) {
                BalloonPointer(
                    pointingUp = true,
                    xFraction = pointerFraction,
                    modifier = Modifier
                        .offset(y = 2.dp)
                        .zIndex(1f),
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = BalloonBackground,
                border = BorderStroke(2.dp, CircleRed),
                shadowElevation = 10.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = result.matchedHanzi,
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (result.pinyin.isNotBlank()) {
                            Text(
                                text = result.pinyin,
                                color = BalloonPinyin,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (!result.audio.isNullOrBlank() && onPlayAudio != null) {
                            Spacer(modifier = Modifier.weight(1f, fill = false))
                            Surface(
                                shape = CircleShape,
                                color = BalloonPinyin.copy(alpha = 0.2f),
                                modifier = Modifier
                                    .size(30.dp)
                                    .clickable { onPlayAudio(result.audio) },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = stringResource(R.string.lesson_listen),
                                        tint = BalloonPinyin,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = result.meaning,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )

                    if (result.isCompoundMatch && !result.charMeaning.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                        Spacer(modifier = Modifier.height(5.dp))
                        val charLabel = if (!result.charPinyin.isNullOrBlank()) {
                            "${result.clickedChar} (${result.charPinyin})"
                        } else {
                            result.clickedChar
                        }
                        Text(
                            text = stringResource(
                                R.string.lesson_char_note,
                                charLabel,
                                result.charMeaning,
                            ),
                            color = BalloonMutedText,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            if (placedAbove) {
                BalloonPointer(
                    pointingUp = false,
                    xFraction = pointerFraction,
                    modifier = Modifier
                        .offset(y = (-2).dp)
                        .zIndex(1f),
                )
            }
        }
    }
}

@Composable
private fun BalloonPointer(
    pointingUp: Boolean,
    xFraction: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(9.dp),
    ) {
        val tipX = (size.width * xFraction).coerceIn(18.dp.toPx(), size.width - 18.dp.toPx())
        val halfW = 8.dp.toPx()
        val h = size.height
        val path = Path().apply {
            if (pointingUp) {
                moveTo(tipX - halfW, h)
                lineTo(tipX, 0f)
                lineTo(tipX + halfW, h)
                close()
            } else {
                moveTo(tipX - halfW, 0f)
                lineTo(tipX, h)
                lineTo(tipX + halfW, 0f)
                close()
            }
        }
        drawPath(path = path, color = BalloonBackground)
        val stroke = 2.dp.toPx()
        if (pointingUp) {
            drawLine(CircleRed, Offset(tipX - halfW, h), Offset(tipX, 0f), stroke)
            drawLine(CircleRed, Offset(tipX, 0f), Offset(tipX + halfW, h), stroke)
        } else {
            drawLine(CircleRed, Offset(tipX - halfW, 0f), Offset(tipX, h), stroke)
            drawLine(CircleRed, Offset(tipX, h), Offset(tipX + halfW, 0f), stroke)
        }
    }
}
