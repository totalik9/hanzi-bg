package bg.hanzi.learn.ui.screens.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import bg.hanzi.learn.data.content.CharacterEntry
import bg.hanzi.learn.ui.theme.HanziTheme

/**
 * The name the trace canvas is known by.
 *
 * The canvas draws a character and has no text of its own, so the
 * only way to point at it -- from a test, or from a tool that plays
 * the part of a learner -- is by name.
 */
const val TRACE_CANVAS_DESCRIPTION = "канавка за писане"

/**
 * Interactive Chinese calligraphy trace canvas with 田字格 / 米字格 guidelines,
 * proportional calligraphic brush strokes, and an active next-stroke guide dot.
 */
@Composable
fun StrokeTraceView(
    character: CharacterEntry,
    modifier: Modifier = Modifier,
    clearToken: Int = 0,
    onProgress: (drawn: Int, total: Int) -> Unit = { _, _ -> },
) {
    val medians = remember(character.medians) { parseMedians(character.medians) }
    val drawnPaths = remember(character.medians, clearToken) {
        mutableStateListOf<List<Offset>>()
    }
    var currentStroke by remember(clearToken) { mutableStateOf<List<Offset>>(emptyList()) }

    var traceScale by remember { mutableStateOf(1f) }
    val completed = remember(drawnPaths.toList(), traceScale) {
        countMatchingStrokes(
            medians = medians,
            drawn = drawnPaths.map { stroke -> stroke.map { TracePoint(it.x, it.y) } },
            scale = traceScale,
        )
    }
    val total = medians.size
    val allDone = total > 0 && completed == total

    val semantic = HanziTheme.semanticColors
    val nextStrokeIndex = drawnPaths.size

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = semantic.canvasPaper,
        border = BorderStroke(
            width = if (allDone) 2.5.dp else 1.5.dp,
            color = if (allDone) semantic.success else semantic.cardBorder,
        ),
        modifier = modifier.aspectRatio(1f),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .semantics { contentDescription = TRACE_CANVAS_DESCRIPTION }
                .pointerInput(character.medians, clearToken) {
                    detectDragGestures(
                        onDragStart = { start ->
                            currentStroke = listOf(start)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            currentStroke = currentStroke + change.position
                        },
                        onDragEnd = {
                            if (currentStroke.size > 1) {
                                drawnPaths.add(currentStroke)
                            }
                            currentStroke = emptyList()
                        },
                    )
                },
        ) {
            drawTianzigeGrid(semantic.canvasGrid)

            val scale = size.width / 1024f
            traceScale = scale
            fun project(p: List<Float>) = Offset(p[0] * scale, p[1] * scale)

            val guideWidth = (size.width * 0.036f).coerceIn(8f, 26f)
            val tracedWidth = (size.width * 0.052f).coerceIn(12f, 36f)

            // Expected strokes: highlight the next stroke with a gentle guide & start dot.
            medians.forEachIndexed { index, median ->
                if (median.size < 2) return@forEachIndexed
                val path = Path().apply {
                    moveTo(project(median[0]).x, project(median[0]).y)
                    median.drop(1).forEach { p -> lineTo(project(p).x, project(p).y) }
                }
                val isNext = index == nextStrokeIndex && !allDone
                drawPath(
                    path = path,
                    color = if (isNext) {
                        semantic.canvasNextGuide.copy(alpha = 0.42f)
                    } else {
                        semantic.canvasGuide.copy(alpha = 0.40f)
                    },
                    style = Stroke(
                        width = if (isNext) guideWidth * 1.15f else guideWidth,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
                if (isNext) {
                    val start = project(median[0])
                    drawCircle(
                        color = semantic.canvasNextGuide.copy(alpha = 0.85f),
                        radius = guideWidth * 0.65f,
                        center = start,
                    )
                }
            }

            // What the learner has drawn.
            val inkColor = if (allDone) semantic.success else semantic.canvasTraced
            (drawnPaths + listOf(currentStroke)).forEach { stroke ->
                if (stroke.size < 2) return@forEach
                val path = Path().apply {
                    moveTo(stroke[0].x, stroke[0].y)
                    stroke.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(
                    path = path,
                    color = inkColor,
                    style = Stroke(
                        width = tracedWidth,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }
    }

    SideEffect {
        onProgress(completed, total)
    }
}
