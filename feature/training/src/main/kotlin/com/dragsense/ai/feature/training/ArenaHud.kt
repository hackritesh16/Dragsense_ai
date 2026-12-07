package com.dragsense.ai.feature.training

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dragsense.ai.core.ui.Aurora

/** Thin overlay with exit, progress and a status line. Only the exit button takes touches. */
@Composable
fun ArenaHud(done: Int, total: Int, status: String, onExit: () -> Unit) {
    val progress by animateFloatAsState(done / total.coerceAtLeast(1).toFloat(), label = "progress")
    Column(Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 16.dp)) {
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onExit) { Text("✕ Exit") }
            Text("Shot ${(done + 1).coerceAtMost(total)}/$total", color = Aurora.Text)
            Text(status, color = Aurora.Muted, modifier = Modifier.padding(start = 16.dp))
        }
    }
}
