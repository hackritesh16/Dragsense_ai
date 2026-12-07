package com.dragsense.ai.feature.training

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.dragsense.ai.core.model.DragRecorder
import com.dragsense.ai.core.model.Outcome
import com.dragsense.ai.core.model.Shot
import com.dragsense.ai.core.model.Target
import com.dragsense.ai.core.model.TrainingMode
import com.dragsense.ai.core.model.UserSettings
import com.dragsense.ai.core.model.Vec2
import com.dragsense.ai.core.ui.Aurora
import com.dragsense.ai.core.ui.color
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private const val FEEDBACK_MS = 550L
private const val STRAFE_PERIOD_MS = 2600.0

const val ARENA_TAG = "drag_arena"

/**
 * One rep: the crosshair stays centred while a drag turns the view, as in a mobile shooter.
 * Lifting the finger fires. [onShot] is called after a short hit/miss flash; change [shotIndex]
 * to start the next rep.
 */
@Composable
fun DragArena(
    shotIndex: Int,
    mode: TrainingMode,
    sensitivity: Int,
    settings: UserSettings,
    onShot: (Shot) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize().background(Aurora.Night)) {
        val width = maxWidth.value
        val height = maxHeight.value
        key(shotIndex, width, height) {
            Rep(width, height, mode, sensitivity, settings, onShot)
        }
    }
}

@Composable
private fun Rep(
    width: Float,
    height: Float,
    mode: TrainingMode,
    sensitivity: Int,
    settings: UserSettings,
    onShot: (Shot) -> Unit,
) {
    val radius = settings.targetSize.headRadius
    val spawnedAt = remember { SystemClock.uptimeMillis() }
    val base = remember { spawnHead(mode, radius, width, height) }
    val phase = remember { Random.nextFloat() * 2 * PI.toFloat() }

    fun targetAt(timeMs: Long): Target {
        if (mode != TrainingMode.STRAFE) return Target(base, radius)
        val angle = (timeMs - spawnedAt) / STRAFE_PERIOD_MS * 2 * PI + phase
        return Target(Vec2(base.x + radius * 6f * sin(angle).toFloat(), base.y), radius)
    }

    var now by remember { mutableLongStateOf(spawnedAt) }
    var aim by remember { mutableStateOf(Vec2()) }
    var result by remember { mutableStateOf<Shot?>(null) }
    var releasedAt by remember { mutableLongStateOf(0L) }
    val trail = remember { mutableStateListOf<Offset>() }
    val appear = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    val currentOnShot by rememberUpdatedState(onShot)

    LaunchedEffect(Unit) {
        appear.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }
    if (mode == TrainingMode.STRAFE) {
        LaunchedEffect(Unit) {
            while (true) withInfiniteAnimationFrameMillis { now = SystemClock.uptimeMillis() }
        }
    }
    LaunchedEffect(result) {
        val shot = result ?: return@LaunchedEffect
        delay(FEEDBACK_MS)
        currentOnShot(shot)
    }

    val crosshair = Color(settings.crosshairColor.argb)

    Canvas(
        Modifier
            .fillMaxSize()
            .testTag(ARENA_TAG)
            .pointerInput(sensitivity) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (result != null) return@awaitEachGesture
                    val recorder = DragRecorder(
                        sensitivity = sensitivity,
                        reactionMs = (down.uptimeMillis - spawnedAt).toInt().coerceAtLeast(0),
                        downTimeMs = down.uptimeMillis,
                        headAtDown = targetAt(down.uptimeMillis).head,
                    )
                    trail.clear()
                    trail.add(down.position)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        val delta = change.positionChange()
                        if (delta != Offset.Zero) {
                            recorder.move(Vec2(delta.x / density, delta.y / density), change.uptimeMillis)
                            aim = recorder.aim
                            trail.add(change.position)
                        }
                        change.consume()
                        if (!change.pressed) {
                            if (recorder.fingerDistance >= DragRecorder.MIN_DRAG_DP) {
                                releasedAt = change.uptimeMillis
                                val shot = recorder.finish(targetAt(releasedAt), releasedAt)
                                result = shot
                                if (settings.haptics) {
                                    haptics.performHapticFeedback(
                                        if (shot.outcome == Outcome.HEADSHOT) {
                                            HapticFeedbackType.LongPress
                                        } else {
                                            HapticFeedbackType.TextHandleMove
                                        },
                                    )
                                }
                            } else {
                                aim = Vec2()
                                trail.clear()
                            }
                            break
                        }
                    }
                    // A cancelled gesture (no release seen) resets the crosshair.
                    if (result == null) {
                        aim = Vec2()
                        trail.clear()
                    }
                }
            },
    ) {
        val centre = Offset(size.width / 2, size.height / 2)
        val view = Offset(aim.x, aim.y) * density
        val target = targetAt(if (result != null) releasedAt else now)
        val head = centre + Offset(target.head.x, target.head.y) * density - view
        val r = target.headRadius * density

        // Floor grid moves with the view so the drag reads as camera motion.
        val step = 64.dp.toPx()
        var x = (-view.x).mod(step)
        while (x < size.width) {
            drawLine(Aurora.Cyan.copy(alpha = 0.07f), Offset(x, 0f), Offset(x, size.height))
            x += step
        }
        var y = (-view.y).mod(step)
        while (y < size.height) {
            drawLine(Aurora.Cyan.copy(alpha = 0.07f), Offset(0f, y), Offset(size.width, y))
            y += step
        }

        // Enemy.
        val halfWidth = target.bodyHalfWidth * density
        val bodyTop = head.y + (target.bodyTop - target.head.y) * density
        val bodyBottom = head.y + (target.bodyBottom - target.head.y) * density
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Aurora.Violet.copy(alpha = 0.75f), Aurora.Violet.copy(alpha = 0.2f)),
                startY = bodyTop,
                endY = bodyBottom,
            ),
            topLeft = Offset(head.x - halfWidth, bodyTop),
            size = Size(halfWidth * 2, bodyBottom - bodyTop),
            cornerRadius = CornerRadius(r * 0.8f),
            alpha = appear.value.coerceIn(0f, 1f),
        )
        drawCircle(Aurora.Bad.copy(alpha = 0.25f), r * 1.5f * appear.value, head)
        drawCircle(Aurora.Bad, r * appear.value, head)

        // Fire button guide.
        val buttonX = if (settings.fireButtonOnLeft) 0.14f else 0.86f
        val button = Offset(size.width * buttonX, size.height * 0.72f)
        drawCircle(Aurora.Cyan.copy(alpha = 0.12f), 40.dp.toPx(), button)
        drawCircle(Aurora.Cyan.copy(alpha = 0.7f), 40.dp.toPx(), button, style = Stroke(2.dp.toPx()))
        drawCircle(Aurora.Cyan.copy(alpha = 0.7f), 8.dp.toPx(), button)

        if (settings.showDragTrail) {
            for (i in 1 until trail.size) {
                drawLine(
                    Aurora.Cyan.copy(alpha = 0.15f + 0.65f * i / trail.size),
                    trail[i - 1],
                    trail[i],
                    4.dp.toPx(),
                    StrokeCap.Round,
                )
            }
        }

        // Crosshair.
        val gap = 6.dp.toPx()
        val arm = 12.dp.toPx()
        listOf(Offset(1f, 0f), Offset(-1f, 0f), Offset(0f, 1f), Offset(0f, -1f)).forEach {
            drawLine(crosshair, centre + it * gap, centre + it * (gap + arm), 2.dp.toPx(), StrokeCap.Round)
        }
        drawCircle(result?.outcome?.color() ?: crosshair, 2.5.dp.toPx(), centre)
    }

    result?.let { shot ->
        Box(Modifier.fillMaxSize().padding(top = 56.dp), contentAlignment = Alignment.TopCenter) {
            val label = when (shot.outcome) {
                Outcome.HEADSHOT -> "HEADSHOT"
                Outcome.BODY -> "BODY"
                Outcome.MISS -> "MISS"
            }
            Text(
                "$label  +${shot.score}",
                style = MaterialTheme.typography.headlineLarge,
                color = shot.outcome.color(),
                modifier = Modifier.graphicsLayer {
                    scaleX = 0.8f + 0.2f * appear.value
                    scaleY = 0.8f + 0.2f * appear.value
                },
            )
        }
    }
}

private fun spawnHead(mode: TrainingMode, radius: Float, width: Float, height: Float): Vec2 {
    fun between(low: Float, high: Float) = low + Random.nextFloat() * (high - low)
    return when (mode) {
        TrainingMode.DRAG_HEADSHOT, TrainingMode.CALIBRATION -> Vec2(0f, -radius * 4.5f)
        TrainingMode.STRAFE -> Vec2(0f, -radius * 4f)
        TrainingMode.FLICK -> Vec2(
            between(-width * 0.25f, width * 0.25f),
            between(-maxOf(height * 0.32f, radius * 3f), -radius * 2f),
        )
    }
}
