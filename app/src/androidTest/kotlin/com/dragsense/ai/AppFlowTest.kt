package com.dragsense.ai

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.dragsense.ai.feature.training.ARENA_TAG
import org.junit.Rule
import org.junit.Test

class AppFlowTest {
    @get:Rule
    val app = createAndroidComposeRule<MainActivity>()

    private fun waitForText(text: String) = app.waitUntil(10_000) {
        app.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun tap(text: String) {
        waitForText(text)
        app.onNodeWithText(text).performScrollTo().performClick()
    }

    @Test
    fun everyHomeEntryOpensAScreenAndReturns() {
        val destinations = mapOf(
            "Start Training" to "Choose a drill",
            "Sensitivity Calibration" to "Start calibration",
            "Drag Analysis" to "Strafing Target",
            "History" to "‹ Back",
            "Settings" to "Shots per session",
        )
        destinations.forEach { (entry, expected) ->
            tap(entry)
            waitForText(expected)
            tap("‹ Back")
            waitForText("Aim training and muscle memory")
        }
    }

    @Test
    fun finishedDrillIsSavedToHistory() {
        tap("Settings")
        tap("10 shots")
        tap("‹ Back")

        tap("Start Training")
        tap("Drag Headshot")
        for (shot in 1..10) {
            waitForText("Shot $shot/10")
            app.waitUntil(10_000) { app.onAllNodesWithTag(ARENA_TAG).fetchSemanticsNodes().size == 1 }
            app.onNodeWithTag(ARENA_TAG).performTouchInput {
                swipe(center, center - Offset(0f, 70f * density), 200)
            }
        }
        waitForText("Session complete")
        tap("Done")
        waitForText("Choose a drill")
        tap("‹ Back")

        tap("History")
        waitForText("10 shots · score")
    }
}
