package com.dragsense.ai

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.dragsense.ai.core.data.DataContainer
import com.dragsense.ai.core.ui.DragSenseTheme

class DragSenseApp : Application() {
    val data by lazy { DataContainer(this) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        val data = (application as DragSenseApp).data
        setContent {
            DragSenseTheme { DragSenseNavHost(data) }
        }
    }
}
