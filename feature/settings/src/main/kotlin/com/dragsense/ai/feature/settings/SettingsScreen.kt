package com.dragsense.ai.feature.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dragsense.ai.core.data.DataContainer
import com.dragsense.ai.core.model.CrosshairColor
import com.dragsense.ai.core.model.Sensitivity
import com.dragsense.ai.core.model.TargetSize
import com.dragsense.ai.core.model.UserSettings
import com.dragsense.ai.core.ui.Aurora
import com.dragsense.ai.core.ui.GlassCard
import com.dragsense.ai.core.ui.ScreenScaffold
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(data: DataContainer, onBack: () -> Unit) {
    val loaded by data.settings.settings.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    var confirmClear by remember { mutableStateOf(false) }
    fun update(change: (UserSettings) -> UserSettings) {
        scope.launch { data.settings.update(change) }
    }

    ScreenScaffold("Settings", onBack) {
        val s = loaded ?: return@ScreenScaffold
        GlassCard(Modifier.fillMaxWidth()) {
            var slider by remember(s.generalSensitivity) { mutableFloatStateOf(s.generalSensitivity.toFloat()) }
            Text("General sensitivity: ${slider.roundToInt()}", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = slider,
                onValueChange = { slider = it },
                onValueChangeFinished = { update { it.copy(generalSensitivity = slider.roundToInt()) } },
                valueRange = Sensitivity.MIN.toFloat()..Sensitivity.MAX.toFloat(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(-5, -1, 1, 5).forEach { step ->
                    OutlinedButton(onClick = { update { it.copy(generalSensitivity = it.generalSensitivity + step) } }) {
                        Text(if (step > 0) "+$step" else "$step")
                    }
                }
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Choice("Shots per session", listOf(10, 20, 30), s.shotsPerSession, { "$it shots" }) { v ->
                update { it.copy(shotsPerSession = v) }
            }
            Choice("Target size", TargetSize.entries, s.targetSize, { it.label }) { v ->
                update { it.copy(targetSize = v) }
            }
            Choice("Crosshair", CrosshairColor.entries, s.crosshairColor, { it.label }) { v ->
                update { it.copy(crosshairColor = v) }
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Toggle("Haptic feedback", s.haptics) { v -> update { it.copy(haptics = v) } }
            Toggle("Show drag trail", s.showDragTrail) { v -> update { it.copy(showDragTrail = v) } }
            Toggle("Fire button on left", s.fireButtonOnLeft) { v -> update { it.copy(fireButtonOnLeft = v) } }
        }
        OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Clear training history", color = Aurora.Bad)
        }
        Text(
            "DragSense AI is an independent practice tool, not affiliated with Garena or Free Fire. " +
                "All data stays on this device. Coaching is calculated on the phone from your drag measurements.",
            color = Aurora.Muted,
            style = MaterialTheme.typography.bodySmall,
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all history?") },
            text = { Text("This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        scope.launch { data.sessions.clear() }
                    },
                ) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun <T> Choice(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach {
            FilterChip(selected = it == selected, onClick = { onSelect(it) }, label = { Text(label(it)) })
        }
    }
}

@Composable
private fun Toggle(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
