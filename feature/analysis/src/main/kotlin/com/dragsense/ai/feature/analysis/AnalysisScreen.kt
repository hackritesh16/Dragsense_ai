package com.dragsense.ai.feature.analysis

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dragsense.ai.core.data.DataContainer
import com.dragsense.ai.core.model.DragAnalyzer
import com.dragsense.ai.core.model.TrainingMode
import com.dragsense.ai.core.ui.Aurora
import com.dragsense.ai.core.ui.DragPathPlot
import com.dragsense.ai.core.ui.GlassCard
import com.dragsense.ai.core.ui.ReleaseScatter
import com.dragsense.ai.core.ui.ScreenScaffold
import com.dragsense.ai.core.ui.StatRow
import kotlin.math.abs
import kotlin.math.roundToInt

private const val WINDOW = 100

@Composable
fun AnalysisScreen(data: DataContainer, onTrain: () -> Unit, onBack: () -> Unit) {
    val loaded by data.sessions.sessions.collectAsStateWithLifecycle(null)
    // One drill at a time: distances differ between drills, and calibration mixes sensitivities.
    var mode by rememberSaveable { mutableStateOf(TrainingMode.DRAG_HEADSHOT) }

    ScreenScaffold("Drag Analysis", onBack) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TrainingMode.entries.filter { it != TrainingMode.CALIBRATION }.forEach {
                FilterChip(selected = it == mode, onClick = { mode = it }, label = { Text(it.title) })
            }
        }
        val sessions = loaded ?: return@ScreenScaffold
        // Sessions arrive newest first; restore chronological order inside the window.
        val shots = sessions.filter { it.mode == mode }.flatMap { it.shots.asReversed() }.take(WINDOW).asReversed()
        val summary = DragAnalyzer.summarize(shots)
        if (summary == null) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("No ${mode.title} shots yet", style = MaterialTheme.typography.titleMedium)
                Text("Finish a session and your drag analysis appears here.", color = Aurora.Muted)
            }
            Button(onClick = onTrain, modifier = Modifier.fillMaxWidth()) { Text("Go to drills") }
            return@ScreenScaffold
        }

        Text("Last ${summary.shots} shots", color = Aurora.Muted)
        GlassCard(Modifier.fillMaxWidth()) {
            StatRow(
                "Score" to "${summary.averageScore}",
                "Headshots" to "${(summary.headshotRate * 100).roundToInt()}%",
                "Straightness" to "${(summary.averageStraightness * 100).roundToInt()}%",
            )
            StatRow(
                (if (summary.averageOvershoot >= 0) "Past head" else "Short") to
                    "%.1f r".format(abs(summary.averageOvershoot)),
                "Reaction" to "${summary.averageReactionMs} ms",
                "Consistency" to if (mode == TrainingMode.DRAG_HEADSHOT) "${summary.consistency}%" else "n/a",
            )
            Text("r = head radii", color = Aurora.Muted, style = MaterialTheme.typography.bodySmall)
        }

        val insights = DragAnalyzer.insights(shots, fixedDistance = mode == TrainingMode.DRAG_HEADSHOT)
        if (insights.isEmpty()) {
            Text("Fire at least ${DragAnalyzer.MIN_SHOTS_FOR_INSIGHTS} shots to unlock coaching.", color = Aurora.Muted)
        }
        insights.forEach {
            GlassCard(Modifier.fillMaxWidth(), accent = if (it.positive) Aurora.Good else Aurora.Warn) {
                Text(it.title, style = MaterialTheme.typography.titleMedium)
                Text(it.detail, color = Aurora.Muted)
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Release map", style = MaterialTheme.typography.titleMedium)
            ReleaseScatter(shots, Modifier.fillMaxWidth().height(240.dp))
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Recent drag paths", style = MaterialTheme.typography.titleMedium)
            DragPathPlot(shots.takeLast(30), Modifier.fillMaxWidth().height(240.dp))
        }
    }
}
