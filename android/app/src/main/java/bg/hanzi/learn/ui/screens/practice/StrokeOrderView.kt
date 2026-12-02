package bg.hanzi.learn.ui.screens.practice

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import bg.hanzi.learn.R
import bg.hanzi.learn.data.content.CharacterEntry
import bg.hanzi.learn.ui.theme.HanziTheme
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/**
 * Draws a character stroke by stroke inside an authentic Tianzige (田字格)
 * calligraphy grid. Tapping the preview replays the stroke order animation.
 */
@Composable
fun StrokeOrderView(
    character: CharacterEntry,
    strokes: Int,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    showReplayBadge: Boolean = true,
) {
    val medians = remember(character.medians) { parseMedians(character.medians) }
    val target = if (animate) strokes.coerceAtMost(medians.size) else medians.size
    var replayKey by remember(character.medians) { mutableIntStateOf(0) }

    val progress = remember(character.medians) { Animatable(if (animate) 0f else target.toFloat()) }
    LaunchedEffect(character.medians, target, animate, replayKey) {
        if (!animate || target <= 0) {
            progress.snapTo(target.toFloat())
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = target.toFloat(),
                animationSpec = tween(
                    durationMillis = (420 * target).coerceAtLeast(500),
                    easing = LinearEasing,
                ),
            )
        }
    }

    val drawn = progress.value
    val semantic = HanziTheme.semanticColors
    val activeColor = MaterialTheme.colorScheme.primary
    val completedColor = semantic.canvasInk
    val pendingColor = semantic.canvasGuide
    val gridColor = semantic.canvasGrid

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = semantic.canvasPaper,
        border = BorderStroke(1.5.dp, semantic.cardBorder),
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = animate && medians.isNotEmpty()) { replayKey++ },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                drawTianzigeGrid(gridColor)

                val scale = size.width / 1024f
                fun point(p: List<Float>) = Offset(p[0] * scale, p[1] * scale)

                val completedWidth = (size.width * 0.044f).coerceIn(5f, 24f)
                val currentWidth = (size.width * 0.056f).coerceIn(6f, 28f)
                val pendingWidth = (size.width * 0.032f).coerceIn(4f, 18f)

                medians.forEachIndexed { index, median ->
                    if (median.size < 2) return@forEachIndexed
                    val path = Path().apply {
                        moveTo(point(median[0]).x, point(median[0]).y)
                        median.drop(1).forEach { p ->
                            lineTo(point(p).x, point(p).y)
                        }
                    }
                    val isDrawn = index < drawn
                    val isCurrent = isDrawn && index >= drawn - 1f
                    drawPath(
                        path = path,
                        color = when {
                            isCurrent -> activeColor
                            isDrawn -> completedColor
                            else -> pendingColor
                        },
                        style = Stroke(
                            width = when {
                                isCurrent -> currentWidth
                                isDrawn -> completedWidth
                                else -> pendingWidth
                            },
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                        alpha = if (isDrawn) 1f else 0.35f,
                    )
                    if (isCurrent) {
                        val start = point(median[0])
                        drawCircle(
                            color = activeColor,
                            radius = currentWidth * 0.65f,
                            center = start,
                        )
                    }
                }
            }

            if (animate && showReplayBadge && medians.isNotEmpty()) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(28.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.stroke_replay),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Draws the traditional Chinese 田字格 / 米字格 calligraphy guidelines
 * (center crosshairs + subtle diagonals) inside a square canvas.
 */
internal fun DrawScope.drawTianzigeGrid(gridColor: Color) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
    val softDash = PathEffect.dashPathEffect(floatArrayOf(6f, 12f), 0f)
    val midX = size.width / 2f
    val midY = size.height / 2f

    // Center horizontal & vertical crosshairs.
    drawLine(
        color = gridColor.copy(alpha = 0.75f),
        start = Offset(0f, midY),
        end = Offset(size.width, midY),
        strokeWidth = 2f,
        pathEffect = dash,
    )
    drawLine(
        color = gridColor.copy(alpha = 0.75f),
        start = Offset(midX, 0f),
        end = Offset(midX, size.height),
        strokeWidth = 2f,
        pathEffect = dash,
    )
    // Subtle diagonals (Mizige).
    drawLine(
        color = gridColor.copy(alpha = 0.40f),
        start = Offset(0f, 0f),
        end = Offset(size.width, size.height),
        strokeWidth = 1.5f,
        pathEffect = softDash,
    )
    drawLine(
        color = gridColor.copy(alpha = 0.40f),
        start = Offset(size.width, 0f),
        end = Offset(0f, size.height),
        strokeWidth = 1.5f,
        pathEffect = softDash,
    )
}

/**
 * Parse the JSON median data into lists of [x, y] pairs, IN SCREEN
 * SPACE: x grows to the right and y grows DOWNWARD.
 */
internal fun parseMedians(json: String): List<List<List<Float>>> {
    if (json.isBlank()) return emptyList()
    return runCatching {
        val root = kotlinx.serialization.json.Json.parseToJsonElement(json)
        root.jsonArray.mapNotNull { stroke ->
            stroke.jsonArray.mapNotNull { point ->
                val pair = point.jsonArray
                if (pair.size >= 2) {
                    listOf(
                        pair[0].jsonPrimitive.float,
                        MEDIAN_CANVAS_SIZE - pair[1].jsonPrimitive.float,
                    )
                } else {
                    null
                }
            }.takeIf { it.size >= 2 }
        }
    }.getOrElse { emptyList() }
}
