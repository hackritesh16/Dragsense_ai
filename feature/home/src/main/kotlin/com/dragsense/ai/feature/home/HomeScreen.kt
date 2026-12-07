package com.dragsense.ai.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dragsense.ai.core.data.DataContainer
import com.dragsense.ai.core.model.Session
import com.dragsense.ai.core.model.UserSettings
import com.dragsense.ai.core.ui.Aurora
import com.dragsense.ai.core.ui.GlassCard
import com.dragsense.ai.core.ui.ScreenScaffold
import com.dragsense.ai.core.ui.StatRow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun HomeScreen(
    data: DataContainer,
    onTrain: () -> Unit,
    onCalibrate: () -> Unit,
    onAnalysis: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
) {
    val sessions by data.sessions.sessions.collectAsStateWithLifecycle(emptyList())
    val settings by data.settings.settings.collectAsStateWithLifecycle(UserSettings())
    val today = LocalDate.now()
    val repsToday = sessions.filter { it.day() == today }.sumOf { it.shots.size }
    val streak = dayStreak(sessions.map { it.day() }.toSet(), today)

    ScreenScaffold("DragSense AI", onBack = null) {
        Text("Aim training and muscle memory, fully offline.", color = Aurora.Muted)
        GlassCard(Modifier.fillMaxWidth()) {
            StatRow(
                "General sens" to "${settings.generalSensitivity}",
                "Reps today" to "$repsToday",
                "Day streak" to "$streak",
            )
        }
        Entrance(0) {
            MenuCard("Start Training", "Drag headshot, strafing and flick drills", Aurora.Cyan, onTrain)
        }
        Entrance(1) {
            MenuCard("Sensitivity Calibration", "Find your General sensitivity with a blind test", Aurora.Teal, onCalibrate)
        }
        Entrance(2) {
            MenuCard("Drag Analysis", "Overshoot, drift and path coaching", Aurora.Violet, onAnalysis)
        }
        Entrance(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                MenuCard("History", "Past sessions", Aurora.Cyan, onHistory, Modifier.weight(1f))
                MenuCard("Settings", "Tune drills", Aurora.Cyan, onSettings, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MenuCard(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    GlassCard(modifier, onClick = onClick, accent = accent) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = accent)
        Text(subtitle, color = Aurora.Muted)
    }
}

@Composable
private fun Entrance(order: Int, content: @Composable () -> Unit) {
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = visible,
        enter = fadeIn(tween(350, delayMillis = order * 70)) +
            slideInVertically(tween(350, delayMillis = order * 70)) { it / 4 },
    ) {
        content()
    }
}

private fun Session.day(): LocalDate =
    Instant.ofEpochMilli(startedAtEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()

/** Consecutive training days ending today, or yesterday if today has none yet. */
internal fun dayStreak(days: Set<LocalDate>, today: LocalDate): Int {
    var day = if (today in days) today else today.minusDays(1)
    var count = 0
    while (day in days) {
        count++
        day = day.minusDays(1)
    }
    return count
}
