package com.dragsense.ai.feature.history

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dragsense.ai.core.data.DataContainer
import com.dragsense.ai.core.model.DragAnalyzer
import com.dragsense.ai.core.model.Session
import com.dragsense.ai.core.model.TrainingMode
import com.dragsense.ai.core.ui.Aurora
import com.dragsense.ai.core.ui.GlassCard
import com.dragsense.ai.core.ui.ScreenScaffold
import com.dragsense.ai.core.ui.TrendLine
import com.dragsense.ai.feature.training.SessionReport
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

private const val PAGE = 30

private fun Session.dateText(): String = DateTimeFormatter
    .ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    .format(Instant.ofEpochMilli(startedAtEpochMs).atZone(ZoneId.systemDefault()))

@Composable
fun HistoryScreen(data: DataContainer, onOpen: (Long) -> Unit, onBack: () -> Unit) {
    val loaded by data.sessions.sessions.collectAsStateWithLifecycle(null)
    var visible by rememberSaveable { mutableIntStateOf(PAGE) }

    ScreenScaffold("History", onBack) {
        val sessions = loaded ?: return@ScreenScaffold
        if (sessions.isEmpty()) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("No sessions yet", style = MaterialTheme.typography.titleMedium)
                Text("Finished drills and calibrations are saved here, on this device only.", color = Aurora.Muted)
            }
            return@ScreenScaffold
        }

        val trend = remember(sessions) {
            sessions.filter { it.mode != TrainingMode.CALIBRATION }
                .take(20)
                .reversed()
                .mapNotNull { DragAnalyzer.summarize(it.shots)?.averageScore }
        }
        if (trend.size >= 2) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Score trend", style = MaterialTheme.typography.titleMedium)
                Text("Last ${trend.size} drills, 0 to 100", color = Aurora.Muted)
                TrendLine(trend, Modifier.fillMaxWidth().height(120.dp))
            }
        }
        sessions.take(visible).forEach { session ->
            val summary = DragAnalyzer.summarize(session.shots) ?: return@forEach
            GlassCard(Modifier.fillMaxWidth(), onClick = { onOpen(session.id) }) {
                Text(session.mode.title, style = MaterialTheme.typography.titleMedium)
                Text(session.dateText(), color = Aurora.Muted)
                Text(
                    "${summary.shots} shots · score ${summary.averageScore} · " +
                        "${(summary.headshotRate * 100).roundToInt()}% headshots",
                )
            }
        }
        if (sessions.size > visible) {
            OutlinedButton(onClick = { visible += PAGE }, modifier = Modifier.fillMaxWidth()) { Text("Show older") }
        }
    }
}

@Composable
fun SessionDetailScreen(data: DataContainer, sessionId: Long, onBack: () -> Unit) {
    val loaded by data.sessions.sessions.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }
    val session = loaded?.firstOrNull { it.id == sessionId }

    ScreenScaffold(session?.mode?.title ?: "Session", onBack) {
        if (session == null) return@ScreenScaffold
        Row { Text(session.dateText(), color = Aurora.Muted) }
        SessionReport(session.shots, fixedDistance = session.mode == TrainingMode.DRAG_HEADSHOT)
        OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Delete session", color = Aurora.Bad)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this session?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        scope.launch {
                            data.sessions.delete(sessionId)
                            onBack()
                        }
                    },
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
