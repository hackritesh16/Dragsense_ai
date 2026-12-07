package com.dragsense.ai.core.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class Summary(
    val shots: Int,
    val headshotRate: Float,
    val hitRate: Float,
    val averageScore: Int,
    val averageReactionMs: Int,
    val averageDurationMs: Int,
    val averageOvershoot: Float,
    val averageErrorX: Float,
    val averageStraightness: Float,
    /** 0..100, how repeatable the crosshair travel is relative to its mean. */
    val consistency: Int,
)

data class Insight(val title: String, val detail: String, val positive: Boolean)

/** Rule-based, fully on-device drag coaching. */
object DragAnalyzer {
    const val MIN_SHOTS_FOR_INSIGHTS = 8

    fun summarize(shots: List<Shot>): Summary? {
        if (shots.isEmpty()) return null
        val n = shots.size.toFloat()
        fun mean(f: (Shot) -> Float) = shots.sumOf { f(it).toDouble() }.toFloat() / n
        return Summary(
            shots = shots.size,
            headshotRate = shots.count { it.outcome == Outcome.HEADSHOT } / n,
            hitRate = shots.count { it.outcome != Outcome.MISS } / n,
            averageScore = mean { it.score.toFloat() }.roundToInt(),
            averageReactionMs = mean { it.reactionMs.toFloat() }.roundToInt(),
            averageDurationMs = mean { it.durationMs.toFloat() }.roundToInt(),
            averageOvershoot = mean { it.overshoot },
            averageErrorX = mean { it.errorX },
            averageStraightness = mean { it.straightness },
            consistency = consistency(shots.map { it.fingerDistance * Sensitivity.gain(it.sensitivity) }),
        )
    }

    /** Based on the coefficient of variation: identical values give 100. */
    fun consistency(values: List<Float>): Int {
        if (values.size < 2) return 100
        val mean = values.average()
        if (mean <= 0.0) return 0
        val variance = values.sumOf { (it - mean) * (it - mean) } / values.size
        return (100 * max(0.0, 1.0 - sqrt(variance) / mean)).roundToInt()
    }

    /**
     * Consistency compares drag length, so it is only meaningful when the target distance is
     * fixed ([fixedDistance], i.e. Drag Headshot sessions).
     */
    fun insights(shots: List<Shot>, fixedDistance: Boolean): List<Insight> {
        if (shots.size < MIN_SHOTS_FOR_INSIGHTS) return emptyList()
        val s = summarize(shots) ?: return emptyList()
        val out = mutableListOf<Insight>()
        out += when {
            s.averageOvershoot > 0.6f -> Insight(
                "You drag past the head",
                "Stop the pull earlier, or lower General sensitivity by about 5 to 10.",
                false,
            )
            s.averageOvershoot < -0.6f -> Insight(
                "You stop short of the head",
                "Commit to a longer pull, or raise General sensitivity by about 5 to 10.",
                false,
            )
            else -> Insight("Drag length is on point", "Your average release is level with the head.", true)
        }
        if (abs(s.averageErrorX) > 0.5f) {
            val side = if (s.averageErrorX > 0) "right" else "left"
            out += Insight("Drifting $side", "Releases land $side of the head. Pull straighter from the thumb joint.", false)
        }
        if (s.averageStraightness < 0.9f) {
            out += Insight("Curved drag path", "Aim for one clean stroke without correcting midway.", false)
        }
        if (fixedDistance) {
            if (s.consistency >= 85) {
                out += Insight("Repeatable muscle memory", "Your drag length barely varies between reps.", true)
            } else if (s.consistency < 70) {
                out += Insight("Drag length varies a lot", "Slow down and repeat Drag Headshot until the pull feels identical.", false)
            }
        }
        if (s.averageReactionMs > 600) {
            out += Insight("Slow to start", "Try Quick Flick sets to cut the delay before your drag.", false)
        }
        return out
    }
}
