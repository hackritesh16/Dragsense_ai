package com.dragsense.ai.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class ModelTest {
    private val target = Target(head = Vec2(0f, -80f), headRadius = 15f)

    private fun drag(dy: Float, sensitivity: Int = 100, steps: Int = 10): Shot {
        val recorder = DragRecorder(sensitivity, reactionMs = 200, downTimeMs = 1000, headAtDown = target.head)
        repeat(steps) { recorder.move(Vec2(0f, dy / steps), 1000L + (it + 1) * 10) }
        return recorder.finish(target, 1000L + steps * 10)
    }

    @Test fun releaseOnHeadIsHeadshot() {
        val shot = drag(-80f)
        assertEquals(Outcome.HEADSHOT, shot.outcome)
        assertTrue(shot.score >= 99)
        assertEquals(100, shot.durationMs)
    }

    @Test fun sensitivityScalesCrosshairTravel() {
        assertEquals(Outcome.HEADSHOT, drag(-40f, sensitivity = 200).outcome)
        assertEquals(Outcome.BODY, drag(-40f, sensitivity = 100).outcome)
    }

    @Test fun overshootIsSignedAlongDragDirection() {
        assertTrue(drag(-120f).overshoot > 0f)
        assertTrue(drag(-50f).overshoot < 0f)
    }

    @Test fun pathIsDownsampledButKeepsEndpoints() {
        val shot = drag(-80f, steps = 500)
        assertEquals(DragRecorder.MAX_SAMPLES, shot.path.size)
        assertEquals(-80f, shot.path.last().y, 0.01f)
        assertEquals(shot.path, PathCodec.decode(PathCodec.encode(shot.path)))
        assertTrue(PathCodec.decode("").isEmpty())
    }

    @Test fun summaryAndInsightsDetectOvershoot() {
        assertNull(DragAnalyzer.summarize(emptyList()))
        val shots = List(10) { drag(-120f) }
        assertEquals(100, DragAnalyzer.summarize(shots)!!.consistency)
        val insights = DragAnalyzer.insights(shots, fixedDistance = true)
        assertTrue(insights.any { it.title == "You drag past the head" })
        assertTrue(DragAnalyzer.insights(shots.take(3), fixedDistance = true).isEmpty())
    }

    @Test fun candidatesStayDistinctAtRangeEdges() {
        for (current in listOf(Sensitivity.MIN, 100, Sensitivity.MAX)) {
            val c = Calibrator.candidates(current)
            assertEquals(c.size, c.toSet().size)
            assertTrue(c.all { it in Sensitivity.MIN..Sensitivity.MAX })
        }
        val plan = Calibrator.plan(100, Random(1))
        assertEquals(40, plan.size)
        assertEquals(30, plan.count { !it.warmUp })
    }

    @Test fun calibrationFindsThePeak() {
        val base = drag(-80f)
        val shots = Calibrator.candidates(100).flatMap { s ->
            List(6) { base.copy(sensitivity = s, score = 90 - abs(s - 115)) }
        }
        val result = Calibrator.evaluate(shots)!!
        assertTrue(result.recommended in 105..125)
    }

    @Test fun flatScoresGiveLowConfidence() {
        val base = drag(-80f)
        val shots = Calibrator.candidates(100).map { base.copy(sensitivity = it, score = 50) }
        assertEquals(Confidence.LOW, Calibrator.evaluate(shots)!!.confidence)
    }
}
