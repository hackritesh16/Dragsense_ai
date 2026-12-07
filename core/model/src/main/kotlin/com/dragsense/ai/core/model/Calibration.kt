package com.dragsense.ai.core.model

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

enum class Confidence { LOW, MEDIUM, HIGH }

data class CandidateResult(val sensitivity: Int, val averageScore: Float, val headshots: Int, val shots: Int)

data class CalibrationResult(
    val recommended: Int,
    val confidence: Confidence,
    val candidates: List<CandidateResult>,
)

/** One shot of the calibration plan. Warm-up shots let the thumb adapt and are not scored. */
data class CalibrationStep(val sensitivity: Int, val block: Int, val warmUp: Boolean)

/**
 * Blind test of several sensitivities around the current value. Candidates run in blocks, in
 * random order, so you can adapt to each one before it is scored.
 */
object Calibrator {
    const val WARM_UP_SHOTS = 2
    const val SCORED_SHOTS = 6
    private val MULTIPLIERS = listOf(0.7f, 0.85f, 1f, 1.15f, 1.3f)

    fun candidates(current: Int): List<Int> {
        // Keep the whole spread inside the legal range so candidates stay distinct.
        val centre = current.coerceIn(20, (Sensitivity.MAX / MULTIPLIERS.last()).toInt())
        return MULTIPLIERS.map { (centre * it).roundToInt().coerceIn(Sensitivity.MIN, Sensitivity.MAX) }
    }

    fun plan(current: Int, random: Random = Random.Default): List<CalibrationStep> =
        candidates(current).shuffled(random).flatMapIndexed { block, sensitivity ->
            List(WARM_UP_SHOTS + SCORED_SHOTS) { CalibrationStep(sensitivity, block, it < WARM_UP_SHOTS) }
        }

    fun evaluate(shots: List<Shot>): CalibrationResult? {
        val results = shots.groupBy { it.sensitivity }
            .map { (sens, group) ->
                CandidateResult(
                    sensitivity = sens,
                    averageScore = group.map { it.score }.average().toFloat(),
                    headshots = group.count { it.outcome == Outcome.HEADSHOT },
                    shots = group.size,
                )
            }
            .sortedBy { it.sensitivity }
        if (results.isEmpty()) return null

        val best = results.maxBy { it.averageScore }
        val peak = fitPeak(results)
        // Blend the fitted peak with the best observed candidate to damp noise.
        val recommended = if (peak != null) ((peak + best.sensitivity) / 2f).roundToInt() else best.sensitivity

        val spread = best.averageScore - results.minOf { it.averageScore }
        val confidence = when {
            peak != null && spread >= 15f && abs(peak - best.sensitivity) <= best.sensitivity * 0.1f -> Confidence.HIGH
            peak != null && spread >= 8f -> Confidence.MEDIUM
            else -> Confidence.LOW
        }
        return CalibrationResult(recommended.coerceIn(Sensitivity.MIN, Sensitivity.MAX), confidence, results)
    }

    /**
     * Least-squares fit of score = a*x^2 + b*x + c. Returns the vertex only if the curve has a
     * maximum inside the tested range.
     */
    fun fitPeak(results: List<CandidateResult>): Float? {
        if (results.size < 3) return null
        val mean = results.map { it.sensitivity }.average()
        val xs = results.map { (it.sensitivity - mean) / 100.0 }
        val ys = results.map { it.averageScore.toDouble() }
        val s1 = xs.sum()
        val s2 = xs.sumOf { it * it }
        val s3 = xs.sumOf { it * it * it }
        val s4 = xs.sumOf { it * it * it * it }
        val t0 = ys.sum()
        val t1 = xs.indices.sumOf { xs[it] * ys[it] }
        val t2 = xs.indices.sumOf { xs[it] * xs[it] * ys[it] }
        val n = results.size.toDouble()

        fun det(m: Array<DoubleArray>) =
            m[0][0] * (m[1][1] * m[2][2] - m[1][2] * m[2][1]) -
                m[0][1] * (m[1][0] * m[2][2] - m[1][2] * m[2][0]) +
                m[0][2] * (m[1][0] * m[2][1] - m[1][1] * m[2][0])

        val d = det(arrayOf(doubleArrayOf(s4, s3, s2), doubleArrayOf(s3, s2, s1), doubleArrayOf(s2, s1, n)))
        if (abs(d) < 1e-9) return null
        val a = det(arrayOf(doubleArrayOf(t2, s3, s2), doubleArrayOf(t1, s2, s1), doubleArrayOf(t0, s1, n))) / d
        val b = det(arrayOf(doubleArrayOf(s4, t2, s2), doubleArrayOf(s3, t1, s1), doubleArrayOf(s2, t0, n))) / d
        if (a >= -1e-6) return null
        val vertex = (-b / (2 * a)) * 100 + mean
        val range = results.minOf { it.sensitivity }.toDouble()..results.maxOf { it.sensitivity }.toDouble()
        return if (vertex in range) vertex.toFloat() else null
    }
}
