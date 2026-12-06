package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.browser.BrowserScreen
import com.example.browser.BrowserViewModel
import com.example.common.AppContainer
import com.example.common.ThemeMode
import com.example.design.NarayanBrowserTheme

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: AppContainer

    private val browserViewModel: BrowserViewModel by viewModels {
        BrowserViewModel.Factory(
            navigationPolicy = appContainer.urlNavigationPolicy,
            themePreferences = appContainer.themePreferences,
            bookmarkRepository = appContainer.bookmarkRepository,
            historyRepository = appContainer.historyRepository,
            downloadRepository = appContainer.downloadRepository,
            tabPersistenceRepository = appContainer.tabPersistenceRepository,
            downloadExecutor = appContainer.downloadExecutor,
            narayanSearchRepository = appContainer.narayanSearchRepository,
            settingsRepository = appContainer.settingsRepository
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appContainer = AppContainer(applicationContext)
        enableEdgeToEdge()

        setContent {
            val uiState by browserViewModel.uiState.collectAsStateWithLifecycle()
            val useDarkTheme = when (uiState.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val darkSystemBars = useDarkTheme || uiState.activeTab.isPrivate

            LaunchedEffect(darkSystemBars) {
                val barStyle = if (darkSystemBars) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            NarayanBrowserTheme(themeMode = uiState.themeMode) {
                BrowserScreen(
                    viewModel = browserViewModel,
                    sessionStore = appContainer.webViewSessionStore
                )
            }
        }
    }

    override fun onDestroy() {
        if (::appContainer.isInitialized) {
            appContainer.webViewSessionStore.destroyAll()
        }
        super.onDestroy()
    }
}
