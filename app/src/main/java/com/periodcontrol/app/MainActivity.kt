package com.periodcontrol.app

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.periodcontrol.app.domain.ThemeMode
import com.periodcontrol.app.ui.AppRoot
import com.periodcontrol.app.ui.MainViewModel
import com.periodcontrol.app.ui.PeriodControlTheme
import com.periodcontrol.app.ui.UiState
import com.periodcontrol.app.ui.isDark

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Oculta o conteúdo na tela de apps recentes, sem impedir capturas de tela.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)

        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val dark = ((state as? UiState.Ready)?.data?.profile?.themeMode ?: ThemeMode.SYSTEM).isDark()
            DisposableEffect(dark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(bars, bars)
                onDispose {}
            }
            PeriodControlTheme(dark) { AppRoot(state, viewModel) }
        }
    }
}
