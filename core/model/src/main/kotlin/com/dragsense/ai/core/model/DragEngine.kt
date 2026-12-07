package com.dragsense.ai.core.model

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Humanoid target. [head] is the head centre in world dp; the body hangs below it. */
data class Target(val head: Vec2, val headRadius: Float) {
    val bodyHalfWidth: Float get() = headRadius * 1.7f
    val bodyTop: Float get() = head.y + headRadius * 1.15f
    val bodyBottom: Float get() = head.y + headRadius * 6.5f

    fun outcomeAt(p: Vec2): Outcome = when {
        (p - head).length <= headRadius -> Outcome.HEADSHOT
        p.x in (head.x - bodyHalfWidth)..(head.x + bodyHalfWidth) && p.y in bodyTop..bodyBottom -> Outcome.BODY
        else -> Outcome.MISS
    }
}

/**
 * Records one drag. The crosshair starts at the world origin and moves by finger delta times the
 * sensitivity gain. [finish] evaluates the release against the target position at that instant.
 */
class DragRecorder(
    private val sensitivity: Int,
    private val reactionMs: Int,
    private val downTimeMs: Long,
    private val headAtDown: Vec2,
) {
    private val gain = Sensitivity.gain(sensitivity)
    private val samples = mutableListOf(DragSample(0, 0f, 0f))
    private var finger = Vec2()
    private var pathLength = 0f

    var aim = Vec2()
        private set

    val fingerDistance: Float get() = finger.length

    fun move(delta: Vec2, timeMs: Long) {
        finger += delta
        pathLength += delta.length
        aim = finger * gain
        samples += DragSample((timeMs - downTimeMs).toInt(), finger.x, finger.y)
    }

    fun finish(target: Target, timeMs: Long): Shot {
        val r = target.headRadius
        val error = aim - target.head
        val intended = headAtDown
        val overshoot = if (intended.length > 0f) {
            (error.x * intended.x + error.y * intended.y) / intended.length / r
        } else {
            0f
        }
        val straightness = if (pathLength > 0f) min(1f, finger.length / pathLength) else 0f
        val outcome = target.outcomeAt(aim)
        return Shot(
            outcome = outcome,
            score = score(outcome, error.length / r, straightness),
            errorX = error.x / r,
            errorY = error.y / r,
            overshoot = overshoot,
            reactionMs = reactionMs,
            durationMs = (timeMs - downTimeMs).toInt(),
            fingerDistance = finger.length,
            straightness = straightness,
            sensitivity = sensitivity,
            path = downsample(samples, MAX_SAMPLES),
        )
    }

    companion object {
        const val MAX_SAMPLES = 48

        /** Drags shorter than this are treated as accidental taps and not counted. */
        const val MIN_DRAG_DP = 6f

        fun score(outcome: Outcome, errorRadii: Float, straightness: Float): Int {
            val base = when (outcome) {
                Outcome.HEADSHOT -> 70f + 20f * (1f - min(1f, errorRadii))
                Outcome.BODY -> 25f + 25f * max(0f, 1f - errorRadii / 6f)
                Outcome.MISS -> 20f * max(0f, 1f - errorRadii / 6f)
            }
            return (base + 10f * straightness).roundToInt().coerceIn(0, 100)
        }

        fun downsample(samples: List<DragSample>, limit: Int): List<DragSample> {
            if (samples.size <= limit) return samples.toList()
            val step = (samples.size - 1).toFloat() / (limit - 1)
            return List(limit) { samples[(it * step).roundToInt()] }
        }
    }
}
