package com.dragsense.ai.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.dragsense.ai.core.model.Outcome
import com.dragsense.ai.core.model.Shot
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

fun Outcome.color() = when (this) {
    Outcome.HEADSHOT -> Aurora.Good
    Outcome.BODY -> Aurora.Warn
    Outcome.MISS -> Aurora.Bad
}

/** Finger paths overlaid from a common start point, drawn in with an animation. */
@Composable
fun DragPathPlot(shots: List<Shot>, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(shots) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(900))
    }
    Canvas(modifier) {
        val points = shots.flatMap { it.path }
        if (points.isEmpty()) return@Canvas
        val minX = min(0f, points.minOf { it.x })
        val maxX = max(0f, points.maxOf { it.x })
        val minY = min(0f, points.minOf { it.y })
        val maxY = max(0f, points.maxOf { it.y })
        val pad = 12.dp.toPx()
        // One scale for both axes so angles stay truthful.
        val scale = min(
            (size.width - 2 * pad) / max(1f, maxX - minX),
            (size.height - 2 * pad) / max(1f, maxY - minY),
        )
        val origin = Offset(
            size.width / 2 - (minX + maxX) / 2 * scale,
            size.height / 2 - (minY + maxY) / 2 * scale,
        )
        shots.forEach { shot ->
            if (shot.path.isEmpty()) return@forEach
            val count = max(1, (shot.path.size * progress.value).toInt())
            val path = Path()
            shot.path.take(count).forEachIndexed { i, s ->
                val p = origin + Offset(s.x, s.y) * scale
                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            val color = shot.outcome.color().copy(alpha = 0.65f)
            drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            val last = shot.path[count - 1]
            drawCircle(color, 3.dp.toPx(), origin + Offset(last.x, last.y) * scale)
        }
        drawCircle(Aurora.Cyan, 5.dp.toPx(), origin)
    }
}

/** Release points relative to the head circle. */
@Composable
fun ReleaseScatter(shots: List<Shot>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val center = Offset(size.width / 2, size.height / 2)
        val extent = max(3f, shots.maxOfOrNull { max(abs(it.errorX), abs(it.errorY)) } ?: 3f).coerceAtMost(8f)
        val unit = size.minDimension / 2 / (extent + 0.3f)
        drawCircle(Aurora.Cyan.copy(alpha = 0.18f), unit, center)
        drawCircle(Aurora.Cyan, unit, center, style = Stroke(1.5.dp.toPx()))
        drawLine(Aurora.Muted.copy(alpha = 0.3f), Offset(center.x, 0f), Offset(center.x, size.height))
        drawLine(Aurora.Muted.copy(alpha = 0.3f), Offset(0f, center.y), Offset(size.width, center.y))
        shots.forEach {
            val p = center + Offset(it.errorX.coerceIn(-extent, extent), it.errorY.coerceIn(-extent, extent)) * unit
            drawCircle(it.outcome.color().copy(alpha = 0.8f), 4.dp.toPx(), p)
        }
    }
}

/** Line of values on a fixed 0..100 scale, oldest first. */
@Composable
fun TrendLine(values: List<Int>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (values.isEmpty()) return@Canvas
        val pad = 6.dp.toPx()
        fun point(i: Int) = Offset(
            if (values.size == 1) size.width / 2 else pad + (size.width - 2 * pad) * i / (values.size - 1),
            pad + (size.height - 2 * pad) * (1f - values[i].coerceIn(0, 100) / 100f),
        )
        listOf(0f, 0.5f, 1f).forEach {
            val y = pad + (size.height - 2 * pad) * it
            drawLine(Aurora.Muted.copy(alpha = 0.2f), Offset(0f, y), Offset(size.width, y))
        }
        for (i in 1 until values.size) {
            drawLine(Aurora.Cyan, point(i - 1), point(i), 2.5.dp.toPx(), StrokeCap.Round)
        }
        values.indices.forEach { drawCircle(Aurora.Cyan, 3.5.dp.toPx(), point(it)) }
    }
}
