package com.example.browser

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.bookmarks.BookmarksOverlay
import com.example.common.ExternalIntentHandler
import com.example.common.ThemeMode
import com.example.downloads.DownloadConfirmDialog
import com.example.downloads.DownloadsOverlay
import com.example.history.HistoryOverlay
import com.example.search.SearchResultsOverlay
import com.example.settings.SettingsOverlay
import com.example.tabs.TabSwitcherOverlay
import com.example.tabs.WebViewSessionStore

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    sessionStore: WebViewSessionStore,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activeTab = uiState.activeTab
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val isDarkTheme = when (uiState.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    // Intercept system back button for overlays, dialogs, find-in-page, and WebView history
    BackHandler(
        enabled = uiState.pendingDownload != null ||
            uiState.findInPage.isVisible ||
            uiState.isSecuritySheetVisible ||
            uiState.activeOverlay != BrowserOverlay.NONE ||
            !activeTab.isHome
    ) {
        viewModel.navigateBack()
    }

    // Execute one-shot WebView & platform effects emitted by ViewModel
    LaunchedEffect(viewModel, sessionStore) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is BrowserUiEffect.LoadUrl -> {
                    if (sessionStore.getExisting(effect.tabId) != null) {
                        sessionStore.loadUrl(effect.tabId, effect.url)
                        viewModel.consumePendingLoad(effect.tabId, effect.url)
                    }
                }
                is BrowserUiEffect.Reload -> sessionStore.reload(effect.tabId)
                is BrowserUiEffect.StopLoading -> sessionStore.stopLoading(effect.tabId)
                is BrowserUiEffect.GoBack -> sessionStore.goBack(effect.tabId)
                is BrowserUiEffect.GoForward -> sessionStore.goForward(effect.tabId)
                is BrowserUiEffect.SetDesktopMode -> {
                    sessionStore.setDesktopMode(effect.tabId, effect.enabled)
                }
                is BrowserUiEffect.FindInPage -> sessionStore.findInPage(effect.tabId, effect.query)
                is BrowserUiEffect.FindNext -> sessionStore.findNext(effect.tabId, effect.forward)
                is BrowserUiEffect.ClearFind -> sessionStore.clearFindMatches(effect.tabId)
                is BrowserUiEffect.DestroyTab -> sessionStore.destroyTab(effect.tabId)
                BrowserUiEffect.DestroyPrivateTabs -> sessionStore.destroyPrivateTabs()
                BrowserUiEffect.DestroyAllTabs -> sessionStore.destroyAll()
                is BrowserUiEffect.OpenExternalUri -> {
                    val opened = ExternalIntentHandler.openExternalUri(
                        context = context,
                        uri = Uri.parse(effect.rawUri)
                    )
                    if (!opened) {
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.snackbar_external_app_unavailable)
                        )
                    }
                }
                is BrowserUiEffect.ShareUrl -> {
                    ExternalIntentHandler.shareUrl(context, effect.url, effect.title)
                }
                is BrowserUiEffect.CopyUrl -> {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("URL", effect.url))
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.snackbar_url_copied)
                    )
                }
                is BrowserUiEffect.CopyText -> {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText(effect.label, effect.text))
                    snackbarHostState.showSnackbar(effect.confirmationMessage)
                }
                is BrowserUiEffect.ShowMessage -> {
                    snackbarHostState.showSnackbar(effect.message)
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column {
                    AddressBarHeader(
                        activeTab = activeTab,
                        displayHost = viewModel.extractDisplayHost(activeTab.url),
                        isBookmarked = uiState.isCurrentPageBookmarked,
                        suggestions = uiState.suggestions,
                        onInputChanged = viewModel::onSearchInputChanged,
                        onSelectSuggestion = viewModel::selectSuggestion,
                        onClearSuggestions = viewModel::clearSuggestions,
                        onSubmitUrl = viewModel::submitAddressOrQuery,
                        onReloadOrStop = viewModel::reloadOrStop,
                        onToggleBookmark = viewModel::toggleCurrentPageBookmark,
                        onSecurityIconClick = viewModel::showSecuritySheet
                    )
                    AnimatedVisibility(
                        visible = uiState.findInPage.isVisible && !activeTab.isHome,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        FindInPageBar(
                            state = uiState.findInPage,
                            onQueryChange = viewModel::updateFindQuery,
                            onFindNext = viewModel::findNextMatch,
                            onClose = viewModel::closeFindInPage
                        )
                    }
                }
            },
            bottomBar = {
                BrowserBottomBar(
                    activeTab = activeTab,
                    tabCount = uiState.tabs.size,
                    isBookmarked = uiState.isCurrentPageBookmarked,
                    themeMode = uiState.themeMode,
                    onBack = { viewModel.navigateBack() },
                    onForward = viewModel::navigateForward,
                    onHome = viewModel::navigateActiveTabHome,
                    onOpenTabSwitcher = viewModel::showTabSwitcher,
                    onNewTab = { viewModel.openNewTab() },
                    onNewPrivateTab = { viewModel.openNewPrivateTab() },
                    onOpenBookmarks = viewModel::showBookmarks,
                    onOpenHistory = viewModel::showHistory,
                    onOpenDownloads = viewModel::showDownloads,
                    onOpenSettings = viewModel::showSettings,
                    onToggleBookmark = viewModel::toggleCurrentPageBookmark,
                    onToggleDesktopSite = viewModel::toggleDesktopMode,
                    onOpenFindInPage = viewModel::openFindInPage,
                    onShareUrl = viewModel::shareCurrentUrl,
                    onCopyUrl = viewModel::copyCurrentUrl,
                    onSelectThemeMode = viewModel::setThemeMode
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
            ) {
                if (activeTab.isHome) {
                    BrowserHomeView(
                        isPrivate = activeTab.isPrivate,
                        selectedCategory = uiState.selectedSearchCategory,
                        suggestions = uiState.suggestions,
                        quickShortcuts = uiState.quickShortcuts,
                        recentSearches = uiState.recentSearches,
                        bookmarks = uiState.bookmarks,
                        themeMode = uiState.themeMode,
                        extractDisplayHost = viewModel::extractDisplayHost,
                        onSelectCategory = viewModel::selectSearchCategory,
                        onSearchInputChange = viewModel::onSearchInputChanged,
                        onSelectSuggestion = viewModel::selectSuggestion,
                        onSubmitQuery = viewModel::submitAddressOrQuery,
                        onOpenShortcut = viewModel::openQuickShortcut,
                        onOpenUrl = viewModel::openUrlInActiveTab,
                        onOpenAllBookmarks = viewModel::showBookmarks,
                        onClearRecentSearches = viewModel::clearSearchHistory,
                        onCycleThemeMode = {
                            val next = when (uiState.themeMode) {
                                ThemeMode.SYSTEM -> ThemeMode.LIGHT
                                ThemeMode.LIGHT -> ThemeMode.DARK
                                ThemeMode.DARK -> ThemeMode.SYSTEM
                            }
                            viewModel.setThemeMode(next)
                        },
                        onOpenSecurityInfo = viewModel::showSecuritySheet
                    )
                } else {
                    BrowserWebViewHost(
                        activeTab = activeTab,
                        pendingLoadUrl = uiState.pendingLoads[activeTab.id],
                        isDarkTheme = isDarkTheme,
                        sessionStore = sessionStore,
                        callbacks = viewModel,
                        onPendingLoadConsumed = viewModel::consumePendingLoad,
                        modifier = Modifier.fillMaxSize()
                    )

                    val pageError = activeTab.pageError
                    if (pageError != null) {
                        PageErrorOverlay(
                            error = pageError,
                            onRetry = viewModel::retryActiveTab,
                            onGoHome = viewModel::navigateActiveTabHome
                        )
                    }
                }
            }
        }

        // Narayan Search Results Overlay (Phase 3)
        AnimatedVisibility(
            visible = uiState.activeOverlay == BrowserOverlay.SEARCH_RESULTS,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            SearchResultsOverlay(
                query = uiState.searchQuery,
                selectedCategory = uiState.selectedSearchCategory,
                searchResult = uiState.searchResult,
                suggestions = uiState.suggestions,
                bookmarkedUrls = uiState.bookmarkedUrls,
                fallbackProvider = uiState.browserSettings.fallbackProvider,
                onQueryInputChange = viewModel::onSearchInputChanged,
                onSubmitSearch = { q -> viewModel.executeNarayanSearch(q) },
                onSelectSuggestion = viewModel::selectSuggestion,
                onSelectCategory = viewModel::selectSearchCategory,
                onOpenResult = viewModel::openSearchResultInActiveTab,
                onOpenResultInNewTab = viewModel::openSearchResultInNewTab,
                onOpenVerifiedUrl = viewModel::openVerifiedSearchUrl,
                onDownloadResult = viewModel::requestSearchResultDownload,
                onToggleBookmark = viewModel::toggleSearchResultBookmark,
                onCopyAiAnswer = viewModel::copyAiAnswer,
                onAskAiFollowUp = viewModel::askAiFollowUp,
                onLoadMore = viewModel::loadMoreSearchResults,
                onOpenFallbackSearch = { viewModel.openFallbackWebSearch() },
                onOpenSettings = viewModel::showSettings,
                onRetry = { viewModel.executeNarayanSearch(uiState.searchQuery) },
                onDismiss = viewModel::closeOverlay
            )
        }

        // Settings Overlay (Phase 3)
        AnimatedVisibility(
            visible = uiState.activeOverlay == BrowserOverlay.SETTINGS,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            SettingsOverlay(
                settings = uiState.browserSettings,
                healthStatus = uiState.serverHealthStatus,
                onSaveServerUrl = viewModel::saveSearchServerUrl,
                onTestServerConnection = viewModel::testSearchServerConnection,
                onSelectFallbackProvider = viewModel::setFallbackProvider,
                onSelectThemeMode = viewModel::setThemeMode,
                onDismiss = viewModel::closeOverlay
            )
        }

        // Multi-Tab Switcher Overlay
        AnimatedVisibility(
            visible = uiState.activeOverlay == BrowserOverlay.TAB_SWITCHER,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            TabSwitcherOverlay(
                tabs = uiState.tabs,
                activeTabId = uiState.activeTabId,
                extractDisplayHost = viewModel::extractDisplayHost,
                onSelectTab = viewModel::selectTab,
                onCloseTab = viewModel::closeTab,
                onNewTab = { viewModel.openNewTab() },
                onNewPrivateTab = { viewModel.openNewPrivateTab() },
                onCloseAllTabs = viewModel::closeAllTabs,
                onCloseAllPrivateTabs = viewModel::closeAllPrivateTabs,
                onDismiss = viewModel::closeOverlay
            )
        }

        // Bookmarks Manager Overlay
        AnimatedVisibility(
            visible = uiState.activeOverlay == BrowserOverlay.BOOKMARKS,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            BookmarksOverlay(
                bookmarks = uiState.bookmarks,
                extractDisplayHost = viewModel::extractDisplayHost,
                onOpenUrl = viewModel::openUrlInActiveTab,
                onOpenInNewTab = { url -> viewModel.openNewTab(url, isPrivate = activeTab.isPrivate) },
                onUpdateBookmark = viewModel::updateBookmark,
                onDeleteBookmark = viewModel::deleteBookmark,
                onDismiss = viewModel::closeOverlay
            )
        }

        // Browsing History Overlay
        AnimatedVisibility(
            visible = uiState.activeOverlay == BrowserOverlay.HISTORY,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            HistoryOverlay(
                history = uiState.history,
                extractDisplayHost = viewModel::extractDisplayHost,
                onOpenUrl = viewModel::openUrlInActiveTab,
                onOpenInNewTab = { url -> viewModel.openNewTab(url, isPrivate = activeTab.isPrivate) },
                onDeleteItem = viewModel::deleteHistoryItem,
                onClearAll = viewModel::clearBrowsingHistory,
                onDismiss = viewModel::closeOverlay
            )
        }

        // Downloads Manager Overlay
        AnimatedVisibility(
            visible = uiState.activeOverlay == BrowserOverlay.DOWNLOADS,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            DownloadsOverlay(
                downloads = uiState.downloads,
                extractDisplayHost = viewModel::extractDisplayHost,
                onRefreshStatus = viewModel::refreshActiveDownloads,
                onOpenDownload = viewModel::openDownload,
                onRetryDownload = viewModel::retryDownload,
                onDeleteDownload = viewModel::deleteDownloadRecord,
                onClearAll = viewModel::clearDownloadRecords,
                onDismiss = viewModel::closeOverlay
            )
        }

        // Connection Security Sheet
        if (uiState.isSecuritySheetVisible) {
            SecurityInfoBottomSheet(
                activeTab = activeTab,
                onDismiss = viewModel::dismissSecuritySheet
            )
        }

        // Strict TLS / SSL Certificate Failure Dialog
        val sslError = activeTab.sslError
        if (sslError != null) {
            SslErrorAlertDialog(
                error = sslError,
                onReturnSafe = viewModel::dismissSslErrorAndReturnSafe
            )
        }

        // Explicit Download Confirmation Dialog
        val pendingDownload = uiState.pendingDownload
        if (pendingDownload != null) {
            DownloadConfirmDialog(
                request = pendingDownload,
                host = viewModel.extractDisplayHost(pendingDownload.url).ifBlank { pendingDownload.url },
                onConfirm = viewModel::confirmPendingDownload,
                onDismiss = viewModel::dismissPendingDownload
            )
        }
    }
}
