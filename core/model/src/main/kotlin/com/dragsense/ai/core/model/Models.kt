package com.dragsense.ai.core.model

import kotlin.math.hypot

/** A point or offset in dp. +x is right, +y is down. */
data class Vec2(val x: Float = 0f, val y: Float = 0f) {
    operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
    operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
    operator fun times(k: Float) = Vec2(x * k, y * k)
    val length: Float get() = hypot(x, y)
}

enum class TrainingMode(val title: String, val subtitle: String) {
    DRAG_HEADSHOT("Drag Headshot", "Same distance every rep. Builds muscle memory."),
    STRAFE("Strafing Target", "Track a moving enemy and drag to the head."),
    FLICK("Quick Flick", "Random positions. React, flick, release."),
    CALIBRATION("Calibration", "Blind sensitivity test."),
}

enum class Outcome { HEADSHOT, BODY, MISS }

/** Finger position relative to touch-down, [timeMs] after touch-down. */
data class DragSample(val timeMs: Int, val x: Float, val y: Float)

data class Shot(
    val outcome: Outcome,
    /** 0..100 */
    val score: Int,
    /** Crosshair minus head centre at release, in head radii. */
    val errorX: Float,
    val errorY: Float,
    /** Signed error along the intended drag direction, in head radii. Positive = past the head. */
    val overshoot: Float,
    val reactionMs: Int,
    val durationMs: Int,
    /** Finger travel from touch-down to release, dp. */
    val fingerDistance: Float,
    /** 0..1, direct distance divided by path length. */
    val straightness: Float,
    val sensitivity: Int,
    val path: List<DragSample> = emptyList(),
)

data class Session(
    val id: Long = 0,
    val mode: TrainingMode,
    val startedAtEpochMs: Long,
    val shots: List<Shot>,
)

enum class TargetSize(val label: String, val headRadius: Float) {
    SMALL("Small", 11f),
    MEDIUM("Medium", 15f),
    LARGE("Large", 20f),
}

enum class CrosshairColor(val label: String, val argb: Long) {
    CYAN("Cyan", 0xFF22E4FF),
    GREEN("Green", 0xFF4DFF88),
    RED("Red", 0xFFFF4D6D),
    WHITE("White", 0xFFFFFFFF),
}

data class UserSettings(
    val generalSensitivity: Int = Sensitivity.DEFAULT,
    val shotsPerSession: Int = 20,
    val targetSize: TargetSize = TargetSize.MEDIUM,
    val crosshairColor: CrosshairColor = CrosshairColor.CYAN,
    val haptics: Boolean = true,
    val showDragTrail: Boolean = true,
    val fireButtonOnLeft: Boolean = false,
)

object Sensitivity {
    const val MIN = 1
    const val MAX = 200
    const val DEFAULT = 100

    /**
     * Crosshair travel per unit of finger travel inside this trainer. This is DragSense's own
     * linear model, not the game's internal curve.
     */
    fun gain(value: Int): Float = value.coerceIn(MIN, MAX) / 100f
}
