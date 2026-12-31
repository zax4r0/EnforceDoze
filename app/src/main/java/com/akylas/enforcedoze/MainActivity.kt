package com.akylas.enforcedoze

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akylas.enforcedoze.ui.EnforceDozeApp
import com.akylas.enforcedoze.ui.EnforceDozeViewModel
import com.akylas.enforcedoze.ui.MainTab
import com.akylas.enforcedoze.ui.theme.EnforceDozeTheme

class MainActivity : ComponentActivity() {
    private val viewModel: EnforceDozeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleShortcutIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            EnforceDozeTheme(
                darkThemeMode = uiState.settings.darkThemeMode,
                dynamicColor = uiState.settings.dynamicColor,
                amoledBlack = uiState.settings.amoledBlack,
            ) {
                EnforceDozeApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShortcutIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResumeRefresh()
    }

    private fun handleShortcutIntent(intent: Intent?) {
        when (intent?.action) {
            "com.akylas.enforcedoze.OPEN_SETTINGS" -> viewModel.selectTab(MainTab.SETTINGS)
            "com.akylas.enforcedoze.OPEN_STATS" -> viewModel.selectTab(MainTab.STATS)
        }
    }
}
