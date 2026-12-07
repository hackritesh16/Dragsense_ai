package com.dragsense.ai.feature.training

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dragsense.ai.core.data.DataContainer
import com.dragsense.ai.core.model.DragAnalyzer
import com.dragsense.ai.core.model.Outcome
import com.dragsense.ai.core.model.Shot
import com.dragsense.ai.core.model.TrainingMode
import com.dragsense.ai.core.ui.Aurora
import com.dragsense.ai.core.ui.AuroraBackground
import com.dragsense.ai.core.ui.DragPathPlot
import com.dragsense.ai.core.ui.GlassCard
import com.dragsense.ai.core.ui.ReleaseScatter
import com.dragsense.ai.core.ui.ScreenScaffold
import com.dragsense.ai.core.ui.StatRow
import kotlin.math.roundToInt

@Composable
fun TrainingSetupScreen(onStart: (TrainingMode) -> Unit, onBack: () -> Unit) {
    ScreenScaffold("Choose a drill", onBack) {
        TrainingMode.entries.filter { it != TrainingMode.CALIBRATION }.forEach { mode ->
            GlassCard(Modifier.fillMaxWidth(), onClick = { onStart(mode) }) {
                Text(mode.title, style = MaterialTheme.typography.titleLarge)
                Text(mode.subtitle, color = Aurora.Muted)
            }
        }
        Text("Drills run in landscape. Drag toward the head and lift to shoot.", color = Aurora.Muted)
    }
}

@Composable
fun TrainingScreen(data: DataContainer, mode: TrainingMode, onExit: () -> Unit) {
    val model = viewModel { TrainingViewModel(data, mode) }
    val state by model.state.collectAsStateWithLifecycle()
    val settings = state.settings

    if (settings == null) {
        AuroraBackground { Box(Modifier.fillMaxSize()) }
        return
    }
    if (state.finished) {
        ScreenScaffold("Session complete", onExit) {
            SessionReport(state.shots, fixedDistance = mode == TrainingMode.DRAG_HEADSHOT)
            Button(onClick = model::restart, modifier = Modifier.fillMaxWidth()) { Text("Train again") }
            OutlinedButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) { Text("Done") }
        }
        return
    }

    var confirmExit by rememberSaveable { mutableStateOf(false) }
    val requestExit: () -> Unit = {
        if (state.shots.isEmpty()) {
            onExit()
        } else {
            confirmExit = true
        }
    }
    BackHandler(onBack = requestExit)
    LandscapeImmersive()

    Box(Modifier.fillMaxSize()) {
        DragArena(
            shotIndex = state.shots.size,
            mode = mode,
            sensitivity = settings.generalSensitivity,
            settings = settings,
            onShot = model::onShot,
        )
        ArenaHud(
            done = state.shots.size,
            total = settings.shotsPerSession,
            status = "${mode.title} · Sens ${settings.generalSensitivity} · " +
                "Headshots ${state.shots.count { it.outcome == Outcome.HEADSHOT }}",
            onExit = requestExit,
        )
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("End this session?") },
            text = { Text("You have fired ${state.shots.size} shots.") },
            confirmButton = {
                TextButton(onClick = { confirmExit = false; model.finish() }) { Text("End and save") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = onExit) { Text("Discard") }
                    TextButton(onClick = { confirmExit = false }) { Text("Resume") }
                }
            },
        )
    }
}

/** Stats, coaching and plots for a set of shots. Used after a drill and in history. */
@Composable
fun SessionReport(shots: List<Shot>, fixedDistance: Boolean) {
    val summary = DragAnalyzer.summarize(shots) ?: return
    GlassCard(Modifier.fillMaxWidth()) {
        StatRow(
            "Score" to "${summary.averageScore}",
            "Headshots" to "${(summary.headshotRate * 100).roundToInt()}%",
            "Hits" to "${(summary.hitRate * 100).roundToInt()}%",
        )
        StatRow(
            "Reaction" to "${summary.averageReactionMs} ms",
            "Drag time" to "${summary.averageDurationMs} ms",
            "Consistency" to if (fixedDistance) "${summary.consistency}%" else "n/a",
        )
    }
    DragAnalyzer.insights(shots, fixedDistance).forEach { insight ->
        GlassCard(Modifier.fillMaxWidth(), accent = if (insight.positive) Aurora.Good else Aurora.Warn) {
            Text(insight.title, style = MaterialTheme.typography.titleMedium)
            Text(insight.detail, color = Aurora.Muted)
        }
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Where you released", style = MaterialTheme.typography.titleMedium)
        Text("The circle is the head.", color = Aurora.Muted)
        ReleaseScatter(shots, Modifier.fillMaxWidth().height(220.dp))
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Drag paths", style = MaterialTheme.typography.titleMedium)
        Text("Latest ${shots.size.coerceAtMost(30)}, all from the same start point.", color = Aurora.Muted)
        DragPathPlot(shots.takeLast(30), Modifier.fillMaxWidth().height(220.dp))
    }
}
